package com.example.data.firebase

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Environment
import com.example.R
import com.example.util.ApkParser
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.Blob
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.UploadTask
import com.google.firebase.storage.storage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class StorageRepository(
    private val context: Context,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.applicationContext.getString(R.string.firestore_database_id)
    ),
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val storage: FirebaseStorage? by lazy {
        runCatching {
            Firebase.storage.apply {
                maxUploadRetryTimeMillis = 8_000L
                maxOperationRetryTimeMillis = 8_000L
            }
        }.getOrNull()
    }

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    suspend fun uploadImageBytes(
        storagePath: String,
        bytes: ByteArray,
        contentType: String,
        maxDim: Int = 1080,
        onProgress: (Float) -> Unit = {}
    ): Result<String> {
        return uploadImageToFirestore(bytes, contentType, maxDim, onProgress)
    }

    suspend fun uploadImageUri(
        storagePath: String,
        uri: Uri,
        contentType: String,
        maxDim: Int = 1080,
        onProgress: (Float) -> Unit = {}
    ): Result<String> {
        val bytes = withContext(Dispatchers.IO) {
            if (uri.scheme == "file") {
                val f = File(uri.path.orEmpty())
                if (f.exists()) f.readBytes() else null
            } else {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }
        } ?: return Result.failure(IllegalStateException("Unable to read selected image file. Please pick the image again."))
        return uploadImageToFirestore(bytes, contentType, maxDim, onProgress)
    }

    suspend fun uploadApkPackage(
        appId: String,
        storagePath: String,
        apkFile: File,
        sha256: String,
        onTaskCreated: (UploadTask) -> Unit = {},
        onProgress: (transferred: Long, total: Long) -> Unit
    ): Result<String> {
        if (apkFile.length() <= MAX_FIRESTORE_APK_BYTES) {
            return uploadApkToFirestoreChunks(appId, apkFile, sha256, onProgress)
        }
        val remote = uploadApkFileToStorage(storagePath, apkFile, onTaskCreated, onProgress)
        if (remote.isSuccess) return remote
        return Result.failure(
            IllegalStateException(
                "APK size (${ApkParser.formatBytes(apkFile.length())}) exceeds the 100 MB Cloud Database direct-upload limit and Firebase Storage is not initialized. Please paste a Direct APK URL (https://...) or upload a build under 100 MB."
            )
        )
    }

    private suspend fun uploadBytesToStorage(
        storagePath: String,
        bytes: ByteArray,
        contentType: String,
        onProgress: (Float) -> Unit = {}
    ): Result<String> {
        val activeStorage = storage
            ?: return Result.failure(IllegalStateException("Firebase Storage is not initialized for this project."))
        return try {
            val ref = activeStorage.reference.child(storagePath)
            val metadata = com.google.firebase.storage.StorageMetadata.Builder()
                .setContentType(contentType)
                .build()
            val task = ref.putBytes(bytes, metadata)
            awaitUploadTask(task, onProgress)
            val url = ref.downloadUrl.await().toString()
            Result.success(url)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun uploadUriToStorage(
        storagePath: String,
        uri: Uri,
        contentType: String,
        onProgress: (Float) -> Unit = {}
    ): Result<String> {
        val activeStorage = storage
            ?: return Result.failure(IllegalStateException("Firebase Storage is not initialized for this project."))
        return try {
            val ref = activeStorage.reference.child(storagePath)
            val metadata = com.google.firebase.storage.StorageMetadata.Builder()
                .setContentType(contentType)
                .build()
            val task = ref.putFile(uri, metadata)
            awaitUploadTask(task, onProgress)
            val url = ref.downloadUrl.await().toString()
            Result.success(url)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun uploadApkFileToStorage(
        storagePath: String,
        apkFile: File,
        onTaskCreated: (UploadTask) -> Unit = {},
        onProgress: (transferred: Long, total: Long) -> Unit
    ): Result<String> {
        val activeStorage = storage
            ?: return Result.failure(IllegalStateException("Firebase Storage is not initialized for this project."))
        return try {
            val ref = activeStorage.reference.child(storagePath)
            val metadata = com.google.firebase.storage.StorageMetadata.Builder()
                .setContentType("application/vnd.android.package-archive")
                .build()
            val task = ref.putFile(Uri.fromFile(apkFile), metadata)
            onTaskCreated(task)
            suspendCancellableCoroutine { cont ->
                task.addOnProgressListener { snap ->
                    onProgress(snap.bytesTransferred, snap.totalByteCount.coerceAtLeast(apkFile.length()))
                }
                task.addOnSuccessListener {
                    if (cont.isActive) cont.resume(Unit)
                }
                task.addOnFailureListener { err ->
                    if (cont.isActive) cont.resumeWithException(err)
                }
                task.addOnCanceledListener {
                    if (cont.isActive) cont.cancel(CancellationException("Upload cancelled by user"))
                }
                cont.invokeOnCancellation {
                    if (task.isInProgress) {
                        task.cancel()
                    }
                }
            }
            val downloadUrl = ref.downloadUrl.await().toString()
            Result.success(downloadUrl)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun uploadImageToFirestore(
        rawBytes: ByteArray,
        preferredContentType: String,
        maxDim: Int,
        onProgress: (Float) -> Unit
    ): Result<String> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Please sign in with Google before uploading media."))
        return try {
            val (preparedBytes, resolvedContentType) = withContext(Dispatchers.Default) {
                compressImageForFirestore(rawBytes, preferredContentType, maxDim, MAX_FIRESTORE_MEDIA_BYTES)
            }
            val mediaId = "med_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            onProgress(0.5f)
            db.collection("app_media").document(mediaId).set(
                mapOf(
                    "ownerId" to uid,
                    "contentType" to resolvedContentType,
                    "data" to Blob.fromBytes(preparedBytes),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            onProgress(1f)
            Result.success("firestore-media://$mediaId")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "app_media")
            Result.failure(e)
        }
    }

    private suspend fun uploadApkToFirestoreChunks(
        appId: String,
        apkFile: File,
        sha256: String,
        onProgress: (transferred: Long, total: Long) -> Unit
    ): Result<String> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Please sign in with Google before uploading an APK."))
        val totalBytes = apkFile.length()
        if (totalBytes <= 0L) {
            return Result.failure(IllegalArgumentException("Selected APK file is empty."))
        }
        if (totalBytes > MAX_FIRESTORE_APK_BYTES) {
            return Result.failure(
                IllegalStateException(
                    "APK size (${ApkParser.formatBytes(totalBytes)}) exceeds the 100 MB Cloud Database direct-upload limit when Firebase Storage is disabled. Paste a Direct APK URL (https://...) or enable Firebase Storage in Firebase Console."
                )
            )
        }

        val totalChunks = ((totalBytes + APK_CHUNK_SIZE_BYTES - 1L) / APK_CHUNK_SIZE_BYTES).toInt()
        val pkgRef = db.collection("apk_packages").document(appId)
        return try {
            onProgress(0L, totalBytes)
            var transferred = 0L
            withContext(Dispatchers.IO) {
                apkFile.inputStream().use { input ->
                    val buffer = ByteArray(APK_CHUNK_SIZE_BYTES)
                    var chunkIndex = 0
                    while (true) {
                        coroutineContext.ensureActive()
                        var offset = 0
                        while (offset < buffer.size) {
                            val read = input.read(buffer, offset, buffer.size - offset)
                            if (read == -1) break
                            offset += read
                        }
                        if (offset <= 0) break

                        val chunkBytes = if (offset == buffer.size) buffer else buffer.copyOf(offset)
                        pkgRef.collection("chunks").document("chunk_$chunkIndex").set(
                            mapOf(
                                "uploaderId" to uid,
                                "chunkIndex" to chunkIndex,
                                "data" to Blob.fromBytes(chunkBytes),
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()

                        transferred += offset
                        chunkIndex++
                        onProgress(transferred, totalBytes)
                    }
                }
            }

            pkgRef.set(
                mapOf(
                    "uploaderId" to uid,
                    "totalChunks" to totalChunks,
                    "totalBytes" to totalBytes,
                    "sha256" to sha256,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success("firestore-apk://$appId")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "apk_packages/$appId")
            Result.failure(e)
        }
    }

    private fun compressImageForFirestore(
        rawBytes: ByteArray,
        preferredContentType: String,
        maxDim: Int,
        maxBytes: Int
    ): Pair<ByteArray, String> {
        val safeType = when (preferredContentType.lowercase()) {
            "image/png", "image/webp" -> preferredContentType.lowercase()
            else -> "image/jpeg"
        }
        if (rawBytes.size <= maxBytes && safeType == "image/png" && maxDim <= 512) {
            // Keep small lossless PNG icons as-is if already compact
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
            if (bounds.outWidth in 1..maxDim && bounds.outHeight in 1..maxDim) {
                return rawBytes to "image/png"
            }
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        var sampleSize = 1
        while (bounds.outWidth / sampleSize > maxDim * 2 || bounds.outHeight / sampleSize > maxDim * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
            ?: return (if (rawBytes.size <= maxBytes) rawBytes else rawBytes.copyOf(maxBytes)) to safeType

        val width = decoded.width.coerceAtLeast(1)
        val height = decoded.height.coerceAtLeast(1)
        val scale = minOf(maxDim.toFloat() / width.toFloat(), maxDim.toFloat() / height.toFloat(), 1f)
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                decoded,
                (width * scale).toInt().coerceAtLeast(1),
                (height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else {
            decoded
        }
        if (scaled !== decoded) {
            decoded.recycle()
        }

        val out = ByteArrayOutputStream()
        if (safeType == "image/png" && scaled.hasAlpha()) {
            scaled.compress(Bitmap.CompressFormat.PNG, 100, out)
            if (out.size() <= maxBytes) {
                scaled.recycle()
                return out.toByteArray() to "image/png"
            }
        }

        var quality = 82
        while (quality >= 40) {
            out.reset()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            if (out.size() <= maxBytes) {
                val result = out.toByteArray()
                scaled.recycle()
                return result to "image/jpeg"
            }
            quality -= 12
        }

        // If still larger than maxBytes, progressively downscale dimensions until safely under limit
        var currentBitmap = scaled
        var attempts = 0
        while (out.size() > maxBytes && attempts < 4 && currentBitmap.width > 128 && currentBitmap.height > 128) {
            attempts++
            val nextBitmap = Bitmap.createScaledBitmap(
                currentBitmap,
                (currentBitmap.width * 0.7f).toInt().coerceAtLeast(1),
                (currentBitmap.height * 0.7f).toInt().coerceAtLeast(1),
                true
            )
            if (nextBitmap !== currentBitmap) {
                currentBitmap.recycle()
                currentBitmap = nextBitmap
            }
            out.reset()
            currentBitmap.compress(Bitmap.CompressFormat.JPEG, 60, out)
        }
        val finalBytes = out.toByteArray()
        currentBitmap.recycle()
        return finalBytes to "image/jpeg"
    }

    suspend fun downloadApkToDisk(
        appId: String,
        fileName: String,
        downloadUrl: String,
        expectedSha256: String,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        isCancelled: () -> Boolean
    ): Result<DownloadedApkVerification> = withContext(Dispatchers.IO) {
        val targetDir = File(
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir,
            "apk_world"
        ).apply { mkdirs() }
        val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val destFile = File(targetDir, "${appId}_$safeName.apk")
        val tempFile = File(targetDir, "${appId}_$safeName.apk.part")

        try {
            if (downloadUrl.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("No APK download URL available for this listing."))
            }

            when {
                downloadUrl.startsWith("firestore-apk://") -> {
                    val packageAppId = downloadUrl.removePrefix("firestore-apk://").trim()
                    val pkgRef = db.collection("apk_packages").document(packageAppId)
                    val pkgSnap = pkgRef.get().await()
                    if (!pkgSnap.exists()) {
                        return@withContext Result.failure(
                            IllegalStateException("APK package metadata is missing from Cloud Firestore.")
                        )
                    }
                    val totalChunks = (pkgSnap.getLong("totalChunks") ?: 0L).toInt()
                    val totalBytes = (pkgSnap.getLong("totalBytes") ?: 0L).coerceAtLeast(1L)
                    if (totalChunks <= 0) {
                        return@withContext Result.failure(
                            IllegalStateException("APK package contains no downloadable chunks.")
                        )
                    }
                    var downloaded = 0L
                    FileOutputStream(tempFile).use { output ->
                        for (idx in 0 until totalChunks) {
                            if (isCancelled()) {
                                tempFile.delete()
                                throw CancellationException("Download cancelled")
                            }
                            val chunkSnap = pkgRef.collection("chunks").document("chunk_$idx").get().await()
                            val chunkBytes = chunkSnap.getBlob("data")?.toBytes()
                                ?: return@withContext Result.failure(
                                    IllegalStateException("APK chunk #$idx is missing in Cloud Firestore.")
                                )
                            output.write(chunkBytes)
                            downloaded += chunkBytes.size
                            onProgress(downloaded, totalBytes)
                        }
                        output.flush()
                    }
                }

                downloadUrl.startsWith("file://") || downloadUrl.startsWith("/") -> {
                    val sourcePath = if (downloadUrl.startsWith("file://")) {
                        Uri.parse(downloadUrl).path ?: ""
                    } else {
                        downloadUrl
                    }
                    val sourceFile = File(sourcePath)
                    if (!sourceFile.exists()) {
                        return@withContext Result.failure(IllegalStateException("Local APK file no longer exists on device."))
                    }
                    val total = sourceFile.length().coerceAtLeast(1L)
                    var copied = 0L
                    sourceFile.inputStream().use { input ->
                        FileOutputStream(tempFile).use { output ->
                            val buffer = ByteArray(32 * 1024)
                            var read: Int
                            while (input.read(buffer).also { read = it } != -1) {
                                if (isCancelled()) {
                                    tempFile.delete()
                                    throw CancellationException("Download cancelled")
                                }
                                output.write(buffer, 0, read)
                                copied += read
                                onProgress(copied, total)
                            }
                            output.flush()
                        }
                    }
                }

                else -> {
                    val resolvedUrl = if (downloadUrl.startsWith("gs://")) {
                        val activeStorage = storage
                            ?: return@withContext Result.failure(IllegalStateException("Firebase Storage is not initialized for this project."))
                        activeStorage.getReferenceFromUrl(downloadUrl).downloadUrl.await().toString()
                    } else {
                        downloadUrl
                    }

                    val request = Request.Builder().url(resolvedUrl).build()
                    httpClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            return@withContext Result.failure(
                                IllegalStateException("Download failed with HTTP ${response.code}: ${response.message}")
                            )
                        }
                        val body = response.body
                            ?: return@withContext Result.failure(IllegalStateException("Empty download response body."))
                        val total = body.contentLength()
                        var downloaded = 0L

                        body.byteStream().use { input ->
                            FileOutputStream(tempFile).use { output ->
                                val buffer = ByteArray(16 * 1024)
                                var read: Int
                                while (input.read(buffer).also { read = it } != -1) {
                                    if (isCancelled()) {
                                        tempFile.delete()
                                        throw CancellationException("Download cancelled")
                                    }
                                    output.write(buffer, 0, read)
                                    downloaded += read
                                    onProgress(downloaded, total)
                                }
                                output.flush()
                            }
                        }
                    }
                }
            }

            if (destFile.exists()) destFile.delete()
            if (!tempFile.renameTo(destFile)) {
                tempFile.copyTo(destFile, overwrite = true)
                tempFile.delete()
            }

            val actualSha = ApkParser.computeSha256(destFile)
            val shaMatch = expectedSha256.isBlank() || actualSha.equals(expectedSha256, ignoreCase = true)
            val parsedMeta = ApkParser.parseApkFile(context, destFile).getOrNull()

            if (!shaMatch) {
                return@withContext Result.failure(
                    SecurityException("SHA-256 verification failed! Expected $expectedSha256 but got $actualSha.")
                )
            }
            if (parsedMeta == null) {
                return@withContext Result.failure(
                    IllegalStateException("Downloaded file failed Android APK package verification.")
                )
            }

            Result.success(
                DownloadedApkVerification(
                    file = destFile,
                    actualSha256 = actualSha,
                    sha256Verified = shaMatch,
                    metadataVerified = true,
                    totalBytes = destFile.length()
                )
            )
        } catch (e: CancellationException) {
            tempFile.delete()
            throw e
        } catch (e: Exception) {
            tempFile.delete()
            Result.failure(e)
        }
    }

    private suspend fun awaitUploadTask(task: UploadTask, onProgress: (Float) -> Unit) {
        suspendCancellableCoroutine { cont ->
            task.addOnProgressListener { snap ->
                if (snap.totalByteCount > 0) {
                    onProgress((snap.bytesTransferred.toFloat() / snap.totalByteCount.toFloat()).coerceIn(0f, 1f))
                }
            }
            task.addOnSuccessListener { if (cont.isActive) cont.resume(Unit) }
            task.addOnFailureListener { e -> if (cont.isActive) cont.resumeWithException(e) }
            cont.invokeOnCancellation {
                if (task.isInProgress) task.cancel()
            }
        }
    }

    private fun isStorageUnavailableError(e: Throwable): Boolean {
        val storageEx = generateSequence(e) { it.cause }
            .filterIsInstance<StorageException>()
            .firstOrNull()
        if (storageEx != null) {
            when (storageEx.errorCode) {
                StorageException.ERROR_BUCKET_NOT_FOUND,
                StorageException.ERROR_PROJECT_NOT_FOUND,
                StorageException.ERROR_OBJECT_NOT_FOUND -> return true
            }
        }
        val msg = e.localizedMessage.orEmpty()
        return msg.contains("Object does not exist", ignoreCase = true) ||
            msg.contains("404", ignoreCase = true) ||
            msg.contains("bucket", ignoreCase = true) ||
            msg.contains("Not Found", ignoreCase = true)
    }

    data class DownloadedApkVerification(
        val file: File,
        val actualSha256: String,
        val sha256Verified: Boolean,
        val metadataVerified: Boolean,
        val totalBytes: Long
    )

    companion object {
        private const val MAX_FIRESTORE_MEDIA_BYTES = 650_000
        private const val APK_CHUNK_SIZE_BYTES = 700_000
        const val MAX_FIRESTORE_APK_BYTES = 104_857_600L // 100 MB (<= 150 chunks of 700 KB)
    }
}
