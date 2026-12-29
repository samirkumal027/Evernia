package com.example.data

import android.app.DownloadManager
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.util.Log
import android.webkit.MimeTypeMap
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.storage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

data class UploadedMedia(
    val downloadUrl: String,
    val mediaType: String, // "image" or "video"
)

object FirebaseMediaStorage {
    private const val TAG = "FirebaseMediaStorage"
    private const val MAX_IMAGE_BYTES = 15L * 1024L * 1024L
    private const val MAX_VIDEO_BYTES = 50L * 1024L * 1024L
    private const val MAX_INLINE_VIDEO_RAW_BYTES = 315_000 // ~420 KB base64 -> fits safely inside Firestore 1MB doc
    private const val MAX_INLINE_DATA_URI_CHARS = 420_000
    private const val IMAGE_DATA_URI_PREFIX = "data:image/jpeg;base64,"

    /**
     * Converts a stored mediaUrl into a Coil-compatible model:
     * - Decodes `data:image/jpeg;base64,...` inline images to ByteArray
     * - Leaves standard `https://` URLs as String
     */
    fun decodeMediaModel(mediaUrl: String): Any {
        if (mediaUrl.startsWith(IMAGE_DATA_URI_PREFIX)) {
            return runCatching {
                Base64.decode(mediaUrl.removePrefix(IMAGE_DATA_URI_PREFIX), Base64.DEFAULT)
            }.getOrElse { mediaUrl }
        }
        return mediaUrl
    }

    fun isInlineVideo(mediaUrl: String): Boolean =
        mediaUrl.startsWith("data:video/") && mediaUrl.contains(";base64,")

    /**
     * Writes an inline `data:video/...;base64,...` string to a local cache file so Android's
     * VideoView/MediaPlayer can play it smoothly with full audio and scrubbing.
     */
    fun resolvePlayableVideoUri(context: Context, mediaUrl: String): Uri {
        if (!isInlineVideo(mediaUrl)) return Uri.parse(mediaUrl)
        return runCatching {
            val commaIdx = mediaUrl.indexOf(',')
            val header = mediaUrl.substring(0, commaIdx)
            val ext = when {
                "webm" in header -> "webm"
                "3gpp" in header -> "3gp"
                else -> "mp4"
            }
            val file = File(context.cacheDir, "evernia_vid_${mediaUrl.hashCode()}.$ext")
            if (!file.exists() || file.length() == 0L) {
                val bytes = Base64.decode(mediaUrl.substring(commaIdx + 1), Base64.DEFAULT)
                file.writeBytes(bytes)
            }
            Uri.fromFile(file)
        }.getOrElse { Uri.parse(mediaUrl) }
    }

    /**
     * Checks whether a URL looks like a direct playable video file vs an external page (YouTube/Drive).
     */
    fun isDirectVideoStream(url: String): Boolean {
        if (isInlineVideo(url)) return true
        val lower = url.lowercase().substringBefore('?')
        return lower.endsWith(".mp4") || lower.endsWith(".webm") || lower.endsWith(".mkv") ||
            lower.endsWith(".3gp") || lower.endsWith(".mov") || lower.endsWith(".m3u8") ||
            url.contains("firebasestorage.googleapis.com", ignoreCase = true)
    }

    /**
     * Saves a Community photo or video directly to the user's device gallery/Downloads.
     */
    suspend fun downloadMediaToDevice(
        context: Context,
        mediaUrl: String,
        title: String,
        isVideo: Boolean,
    ): Result<String> = withContext(Dispatchers.IO) {
        val safeName = title.lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(32)
            .ifBlank { "evernia_media" }

        runCatching {
            if (mediaUrl.startsWith("data:")) {
                val commaIdx = mediaUrl.indexOf(',')
                require(commaIdx > 0) { "Invalid media data." }
                val header = mediaUrl.substring(0, commaIdx)
                val mime = header.removePrefix("data:").substringBefore(';')
                val ext = when {
                    mime.contains("webm") -> "webm"
                    mime.contains("3gpp") -> "3gp"
                    mime.contains("video") -> "mp4"
                    else -> "jpg"
                }
                val bytes = Base64.decode(mediaUrl.substring(commaIdx + 1), Base64.DEFAULT)
                val fileName = "${safeName}_${System.currentTimeMillis()}.$ext"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val collection = if (isVideo) {
                        MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                    } else {
                        MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                    }
                    val folder = if (isVideo) "${Environment.DIRECTORY_MOVIES}/EverniaWorld" else "${Environment.DIRECTORY_PICTURES}/EverniaWorld"
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                        put(MediaStore.MediaColumns.MIME_TYPE, mime)
                        put(MediaStore.MediaColumns.RELATIVE_PATH, folder)
                    }
                    val outUri = context.contentResolver.insert(collection, values)
                        ?: error("Could not create media file.")
                    context.contentResolver.openOutputStream(outUri)?.use { it.write(bytes) }
                        ?: error("Could not write file.")
                } else {
                    val dir = Environment.getExternalStoragePublicDirectory(
                        if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
                    )
                    val targetDir = File(dir, "EverniaWorld").apply { mkdirs() }
                    File(targetDir, fileName).writeBytes(bytes)
                }
                "Saved $fileName to ${if (isVideo) "Movies" else "Pictures"}/EverniaWorld"
            } else {
                val lower = mediaUrl.lowercase().substringBefore('?')
                val ext = when {
                    isVideo && lower.endsWith(".webm") -> "webm"
                    isVideo -> "mp4"
                    lower.endsWith(".png") -> "png"
                    lower.endsWith(".webp") -> "webp"
                    else -> "jpg"
                }
                val fileName = "${safeName}_${System.currentTimeMillis()}.$ext"
                val request = DownloadManager.Request(Uri.parse(mediaUrl))
                    .setTitle(title.ifBlank { "EVERNIA WORLD Media" })
                    .setDescription("Downloading from EVERNIA WORLD Community")
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalPublicDir(
                        if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES,
                        "EverniaWorld/$fileName",
                    )
                    .setAllowedOverMetered(true)
                    .setAllowedOverRoaming(true)
                val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                dm.enqueue(request)
                "Downloading $fileName…"
            }
        }
    }

    private fun compressImageToInlineDataUri(context: Context, uri: Uri): String? {
        val rawBitmap = runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            var sampleSize = 1
            val maxDim = max(bounds.outWidth, bounds.outHeight)
            while (maxDim / sampleSize > 1440) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
        }.getOrNull() ?: return null

        val targetMaxSide = 720
        val curMax = max(rawBitmap.width, rawBitmap.height)
        val scaled = if (curMax > targetMaxSide) {
            val scale = targetMaxSide.toFloat() / curMax.toFloat()
            val w = (rawBitmap.width * scale).roundToInt().coerceAtLeast(1)
            val h = (rawBitmap.height * scale).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(rawBitmap, w, h, true).also {
                if (it != rawBitmap) rawBitmap.recycle()
            }
        } else {
            rawBitmap
        }

        val qualities = listOf(78, 64, 50, 38, 28)
        for (q in qualities) {
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, q, out)
            val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            val dataUri = "$IMAGE_DATA_URI_PREFIX$b64"
            if (dataUri.length <= MAX_INLINE_DATA_URI_CHARS) {
                if (scaled != rawBitmap) scaled.recycle() else rawBitmap.recycle()
                return dataUri
            }
        }
        val tinyScale = 480f / max(scaled.width, scaled.height).coerceAtLeast(1).toFloat()
        val tiny = if (tinyScale < 1f) {
            Bitmap.createScaledBitmap(
                scaled,
                (scaled.width * tinyScale).roundToInt().coerceAtLeast(1),
                (scaled.height * tinyScale).roundToInt().coerceAtLeast(1),
                true,
            )
        } else scaled
        val out = ByteArrayOutputStream()
        tiny.compress(Bitmap.CompressFormat.JPEG, 55, out)
        val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        val finalUri = "$IMAGE_DATA_URI_PREFIX$b64"
        if (tiny != scaled) tiny.recycle()
        scaled.recycle()
        return finalUri.takeIf { it.length <= MAX_INLINE_DATA_URI_CHARS }
    }

    private fun readInlineVideoDataUri(context: Context, uri: Uri, mime: String): String? {
        val safeMime = when {
            mime.contains("webm") -> "video/webm"
            mime.contains("3gpp") -> "video/3gpp"
            else -> "video/mp4"
        }
        return runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = stream.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_INLINE_VIDEO_RAW_BYTES) return@use null
                    out.write(buf, 0, read)
                }
                out.toByteArray()
            } ?: return@runCatching null
            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val dataUri = "data:$safeMime;base64,$b64"
            dataUri.takeIf { it.length <= 450_000 }
        }.getOrNull()
    }

    suspend fun uploadMedia(context: Context, uri: Uri): Result<UploadedMedia> = withContext(Dispatchers.IO) {
        val uid = Firebase.auth.currentUser?.uid
            ?: return@withContext Result.failure(Exception("Sign in with Google to upload photos or videos."))

        val mime = context.contentResolver.getType(uri).orEmpty().ifBlank { "image/jpeg" }
        val isVideo = mime.startsWith("video/")
        val mediaType = if (isVideo) "video" else "image"

        val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
            ?.takeIf { it.isNotBlank() }
            ?: if (isVideo) "mp4" else "jpg"

        val bytesSize = runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
        }.getOrDefault(-1L)

        if (!isVideo && bytesSize > MAX_IMAGE_BYTES) {
            return@withContext Result.failure(Exception("Photo is too large. Max 15 MB."))
        }
        if (isVideo && bytesSize > MAX_VIDEO_BYTES) {
            return@withContext Result.failure(Exception("Video is too large. Max 50 MB (or paste a free video link)."))
        }

        try {
            val ref = Firebase.storage.reference
                .child("uploads")
                .child(uid)
                .child("${UUID.randomUUID()}.$ext")

            val metadata = StorageMetadata.Builder()
                .setContentType(mime)
                .build()

            ref.putFile(uri, metadata).await()
            val url = ref.downloadUrl.await().toString()
            Result.success(UploadedMedia(downloadUrl = url, mediaType = mediaType))
        } catch (e: StorageException) {
            Log.w(TAG, "Storage upload failed code=${e.errorCode}; trying free inline fallback", e)
            val bucketUnavailable = e.errorCode == StorageException.ERROR_OBJECT_NOT_FOUND ||
                e.errorCode == StorageException.ERROR_BUCKET_NOT_FOUND ||
                e.errorCode == StorageException.ERROR_PROJECT_NOT_FOUND

            if (bucketUnavailable) {
                if (!isVideo) {
                    val inlineUri = compressImageToInlineDataUri(context, uri)
                    if (inlineUri != null) {
                        return@withContext Result.success(
                            UploadedMedia(downloadUrl = inlineUri, mediaType = "image")
                        )
                    }
                } else {
                    val inlineVideo = readInlineVideoDataUri(context, uri, mime)
                    if (inlineVideo != null) {
                        return@withContext Result.success(
                            UploadedMedia(downloadUrl = inlineVideo, mediaType = "video")
                        )
                    }
                }
            }

            val msg = when (e.errorCode) {
                StorageException.ERROR_OBJECT_NOT_FOUND,
                StorageException.ERROR_BUCKET_NOT_FOUND,
                StorageException.ERROR_PROJECT_NOT_FOUND ->
                    if (isVideo) {
                        "Short videos under 300 KB upload for free automatically! For larger videos, use the 'Paste Video Link' option (YouTube / Google Drive / MP4 URL) or activate Firebase Storage in Console."
                    } else {
                        "Could not compress this photo for free Firestore upload. Try a smaller image."
                    }
                StorageException.ERROR_NOT_AUTHORIZED,
                StorageException.ERROR_NOT_AUTHENTICATED ->
                    "Storage permission denied. Make sure you are signed in with Google."
                else -> e.localizedMessage ?: "Media upload failed."
            }
            Result.failure(Exception(msg))
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected media upload error", e)
            if (!isVideo) {
                val inlineUri = compressImageToInlineDataUri(context, uri)
                if (inlineUri != null) {
                    return@withContext Result.success(
                        UploadedMedia(downloadUrl = inlineUri, mediaType = "image")
                    )
                }
            } else {
                val inlineVideo = readInlineVideoDataUri(context, uri, mime)
                if (inlineVideo != null) {
                    return@withContext Result.success(
                        UploadedMedia(downloadUrl = inlineVideo, mediaType = "video")
                    )
                }
            }
            Result.failure(Exception(e.localizedMessage ?: "Could not upload media. Check your connection."))
        }
    }
}
