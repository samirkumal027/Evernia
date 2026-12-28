package com.example.data

import android.content.Context
import android.net.Uri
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
import java.util.UUID

data class UploadedMedia(
    val downloadUrl: String,
    val mediaType: String, // "image" or "video"
)

object FirebaseMediaStorage {
    private const val TAG = "FirebaseMediaStorage"
    private const val MAX_IMAGE_BYTES = 15L * 1024L * 1024L
    private const val MAX_VIDEO_BYTES = 50L * 1024L * 1024L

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

        val maxAllowed = if (isVideo) MAX_VIDEO_BYTES else MAX_IMAGE_BYTES
        if (bytesSize > maxAllowed) {
            val maxMb = if (isVideo) 50 else 15
            return@withContext Result.failure(Exception("File is too large. Max ${maxMb} MB for $mediaType."))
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
            Log.e(TAG, "Storage upload failed code=${e.errorCode}", e)
            val msg = when (e.errorCode) {
                StorageException.ERROR_BUCKET_NOT_FOUND,
                StorageException.ERROR_PROJECT_NOT_FOUND ->
                    "Firebase Storage is not activated yet. Enable Storage in Firebase Console (gen-lang-client-0072671236) to upload media."
                StorageException.ERROR_NOT_AUTHORIZED,
                StorageException.ERROR_NOT_AUTHENTICATED ->
                    "Storage permission denied. Deploy storage.rules in Firebase Console and ensure you are signed in."
                else -> e.localizedMessage ?: "Media upload failed."
            }
            Result.failure(Exception(msg))
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected media upload error", e)
            Result.failure(Exception(e.localizedMessage ?: "Could not upload media. Check your connection."))
        }
    }
}
