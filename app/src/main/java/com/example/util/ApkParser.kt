package com.example.util

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import com.example.model.MarketplaceConstants
import com.example.model.ParsedApkMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.util.zip.ZipFile

object ApkParser {

    private val PACKAGE_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+$")

    suspend fun inspectApkUri(context: Context, uri: Uri): Result<Pair<File, ParsedApkMetadata>> =
        withContext(Dispatchers.IO) {
            try {
                val cacheDir = File(context.cacheDir, "apk_inspect").apply { mkdirs() }
                val tempFile = File(cacheDir, "upload_${System.currentTimeMillis()}.apk")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    tempFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                } ?: return@withContext Result.failure(IllegalArgumentException("Unable to read selected APK file."))

                val metadata = parseApkFile(context, tempFile)
                metadata.fold(
                    onSuccess = { parsed -> Result.success(tempFile to parsed) },
                    onFailure = { err ->
                        tempFile.delete()
                        Result.failure(err)
                    }
                )
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun parseApkFile(context: Context, apkFile: File): Result<ParsedApkMetadata> =
        withContext(Dispatchers.IO) {
            try {
                if (!apkFile.exists() || apkFile.length() <= 0L) {
                    return@withContext Result.failure(IllegalArgumentException("APK file does not exist or is empty."))
                }
                if (apkFile.length() > MarketplaceConstants.MAX_APK_BYTES) {
                    return@withContext Result.failure(IllegalArgumentException("APK exceeds maximum 150 MB upload limit."))
                }

                // 1. Validate ZIP magic bytes (PK\x03\x04)
                val header = ByteArray(4)
                FileInputStream(apkFile).use { fis ->
                    if (fis.read(header) < 4 ||
                        header[0] != 0x50.toByte() ||
                        header[1] != 0x4B.toByte() ||
                        header[2] != 0x03.toByte() ||
                        header[3] != 0x04.toByte()
                    ) {
                        return@withContext Result.failure(IllegalArgumentException("Selected file is not a valid ZIP/APK archive."))
                    }
                }

                // 2. Inspect archive entries
                var hasManifest = false
                var hasDex = false
                ZipFile(apkFile).use { zip ->
                    hasManifest = zip.getEntry("AndroidManifest.xml") != null
                    hasDex = zip.entries().asSequence().any { it.name.endsWith(".dex") }
                }
                if (!hasManifest) {
                    return@withContext Result.failure(IllegalArgumentException("Invalid APK: missing AndroidManifest.xml."))
                }

                // 3. Compute SHA-256 checksum
                val sha256 = computeSha256(apkFile)

                // 4. Read PackageInfo via Android PackageManager
                val pm = context.packageManager
                val flags = PackageManager.GET_PERMISSIONS or PackageManager.GET_SIGNING_CERTIFICATES
                val pkgInfo: PackageInfo? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
                }

                if (pkgInfo == null || pkgInfo.packageName.isNullOrBlank()) {
                    return@withContext Result.failure(IllegalArgumentException("Unable to parse Android package metadata from APK."))
                }
                if (!PACKAGE_REGEX.matches(pkgInfo.packageName)) {
                    return@withContext Result.failure(IllegalArgumentException("Invalid package name format: ${pkgInfo.packageName}"))
                }

                val appInfo = pkgInfo.applicationInfo
                appInfo?.sourceDir = apkFile.absolutePath
                appInfo?.publicSourceDir = apkFile.absolutePath

                val appLabel = appInfo?.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() }
                    ?: pkgInfo.packageName.substringAfterLast('.')
                val versionName = pkgInfo.versionName?.takeIf { it.isNotBlank() } ?: "1.0.0"
                val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    pkgInfo.longVersionCode
                } else {
                    @Suppress("DEPRECATION")
                    pkgInfo.versionCode.toLong()
                }.coerceAtLeast(1L)

                val minSdk = appInfo?.minSdkVersion?.coerceAtLeast(21) ?: 26
                val minAndroidVersion = sdkToAndroidVersion(minSdk)
                val requestedPermissions = pkgInfo.requestedPermissions?.toList() ?: emptyList()

                val signingCertSha256 = extractSigningCertSha256(pkgInfo)
                val hasSigningCerts = signingCertSha256.isNotBlank()

                val iconBytes = appInfo?.loadIcon(pm)?.toPngBytes()

                val summary = buildString {
                    append("Archive & AndroidManifest.xml verified")
                    if (hasDex) append(" • DEX bytecode present")
                    if (hasSigningCerts) append(" • Signing certificate detected") else append(" • Unsigned/test archive")
                    append(" • ${requestedPermissions.size} declared permissions")
                    append(" (On-device integrity check only; awaiting admin review)")
                }

                Result.success(
                    ParsedApkMetadata(
                        packageName = pkgInfo.packageName,
                        versionName = versionName,
                        versionCode = versionCode,
                        minSdk = minSdk,
                        minAndroidVersion = minAndroidVersion,
                        appLabel = appLabel,
                        fileSizeBytes = apkFile.length(),
                        sha256 = sha256,
                        hasValidArchive = true,
                        hasManifest = hasManifest,
                        hasDexCode = hasDex,
                        hasSigningCerts = hasSigningCerts,
                        signingCertSha256 = signingCertSha256,
                        requestedPermissions = requestedPermissions,
                        securitySummary = summary,
                        extractedIconBytes = iconBytes
                    )
                )
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun extractSigningCertSha256(pkgInfo: PackageInfo): String {
        val rawCerts: Array<android.content.pm.Signature>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pkgInfo.signingInfo
            val active = info?.apkContentsSigners
            if (!active.isNullOrEmpty()) active else info?.signingCertificateHistory
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.signatures
        }
        if (rawCerts.isNullOrEmpty()) return ""
        val digest = MessageDigest.getInstance("SHA-256")
        return rawCerts.mapNotNull { sig ->
            val bytes = sig.toByteArray()
            if (bytes.isEmpty()) null
            else digest.digest(bytes).joinToString("") { "%02x".format(it) }
        }.sorted().joinToString(",").take(256)
    }

    fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { fis ->
            val buffer = ByteArray(8192)
            var bytesRead: Int
            while (fis.read(buffer).also { bytesRead = it } != -1) {
                digest.update(buffer, 0, bytesRead)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun sdkToAndroidVersion(sdk: Int): String = when (sdk) {
        21 -> "5.0"
        22 -> "5.1"
        23 -> "6.0"
        24 -> "7.0"
        25 -> "7.1"
        26 -> "8.0"
        27 -> "8.1"
        28 -> "9.0"
        29 -> "10"
        30 -> "11"
        31 -> "12"
        32 -> "12L"
        33 -> "13"
        34 -> "14"
        35 -> "15"
        36 -> "16"
        else -> "8.0+"
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format("%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format("%.1f MB", mb)
        return String.format("%.2f GB", mb / 1024.0)
    }

    private fun Drawable.toPngBytes(): ByteArray? {
        return try {
            val bitmap = if (this is BitmapDrawable && this.bitmap != null) {
                this.bitmap
            } else {
                val width = intrinsicWidth.takeIf { it > 0 } ?: 192
                val height = intrinsicHeight.takeIf { it > 0 } ?: 192
                Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bmp ->
                    val canvas = Canvas(bmp)
                    setBounds(0, 0, canvas.width, canvas.height)
                    draw(canvas)
                }
            }
            ByteArrayOutputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
                out.toByteArray()
            }
        } catch (_: Exception) {
            null
        }
    }
}
