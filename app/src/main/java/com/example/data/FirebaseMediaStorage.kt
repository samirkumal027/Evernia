package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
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
    private const val MAX_INLINE_DATA_URI_CHARS = 420_000
    private const val DATA_URI_PREFIX = "data:image/jpeg;base64,"

    /**
     * Converts a stored mediaUrl into a Coil-compatible model:
     * - Decodes `data:image/jpeg;base64,...` inline images to ByteArray
     * - Leaves standard `https://` URLs as String
     */
    fun decodeMediaModel(mediaUrl: String): Any {
        if (mediaUrl.startsWith(DATA_URI_PREFIX)) {
            return runCatching {
                Base64.decode(mediaUrl.removePrefix(DATA_URI_PREFIX), Base64.DEFAULT)
            }.getOrElse { mediaUrl }
        }
        return mediaUrl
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
            val dataUri = "$DATA_URI_PREFIX$b64"
            if (dataUri.length <= MAX_INLINE_DATA_URI_CHARS) {
                if (scaled != rawBitmap) scaled.recycle() else rawBitmap.recycle()
                return dataUri
            }
        }
        // Final smaller resize fallback for very complex photos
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
        val finalUri = "$DATA_URI_PREFIX$b64"
        if (tiny != scaled) tiny.recycle()
        scaled.recycle()
        return finalUri.takeIf { it.length <= MAX_INLINE_DATA_URI_CHARS }
    }

    suspend fun uploadMedia(context: Context, uri: Uri): Result<UploadedMedia> = withContext(Dispatchers.IO) {
        val uid = Firebase.auth.currentUser?.uid
            ?: return@withContext Result.failure(Exception("Sign in with Google to upload photos."))

        val mime = context.contentResolver.getType(uri).orEmpty().ifBlank { "image/jpeg" }
        val isVideo = mime.startsWith("video/")
        if (isVideo) {
            return@withContext Result.failure(Exception("Video uploads are disabled. Please attach a photo instead."))
        }
        val mediaType = "image"

        val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
            ?.takeIf { it.isNotBlank() }
            ?: "jpg"

        val bytesSize = runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
        }.getOrDefault(-1L)

        if (bytesSize > MAX_IMAGE_BYTES) {
            return@withContext Result.failure(Exception("Photo is too large. Max 15 MB."))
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
            Log.w(TAG, "Storage upload failed code=${e.errorCode}; checking free image fallback", e)
            val bucketUnavailable = e.errorCode == StorageException.ERROR_OBJECT_NOT_FOUND ||
                e.errorCode == StorageException.ERROR_BUCKET_NOT_FOUND ||
                e.errorCode == StorageException.ERROR_PROJECT_NOT_FOUND

            if (!isVideo && bucketUnavailable) {
                val inlineUri = compressImageToInlineDataUri(context, uri)
                if (inlineUri != null) {
                    return@withContext Result.success(
                        UploadedMedia(downloadUrl = inlineUri, mediaType = "image")
                    )
                }
            }

            val msg = when (e.errorCode) {
                StorageException.ERROR_OBJECT_NOT_FOUND,
                StorageException.ERROR_BUCKET_NOT_FOUND,
                StorageException.ERROR_PROJECT_NOT_FOUND ->
                    if (isVideo) {
                        "Video uploads need Firebase Storage enabled in Firebase Console. Photos work right now automatically!"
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
            }
            Result.failure(Exception(e.localizedMessage ?: "Could not upload media. Check your connection."))
        }
    }
}
