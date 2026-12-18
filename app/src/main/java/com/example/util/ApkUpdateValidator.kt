package com.example.util

import com.example.model.AppStatus
import com.example.model.ApplicationListing
import com.example.model.ParsedApkMetadata

object ApkUpdateValidator {

    sealed interface ValidationResult {
        data object Valid : ValidationResult
        data class Invalid(val reason: String) : ValidationResult
    }

    fun validateNewApkForApp(
        originalApp: ApplicationListing,
        uploaderId: String,
        parsedApk: ParsedApkMetadata,
        submittedVersionName: String = parsedApk.versionName,
        submittedVersionCode: Long = parsedApk.versionCode,
        updateNotes: String = "Updated release",
        hasPendingUpdate: Boolean = false
    ): ValidationResult {
        if (uploaderId.isBlank() || originalApp.uploaderId != uploaderId) {
            return ValidationResult.Invalid(
                "Unauthorized: Only the original uploader can update this application."
            )
        }
        if (originalApp.appStatus == AppStatus.BLOCKED || originalApp.appStatus == AppStatus.REMOVED) {
            return ValidationResult.Invalid(
                "This application has been ${originalApp.appStatus.label.lowercase()} and cannot be updated."
            )
        }
        if (originalApp.appStatus != AppStatus.APPROVED) {
            return ValidationResult.Invalid(
                "Only approved applications can receive version updates. Current status: ${originalApp.appStatus.label}."
            )
        }
        if (hasPendingUpdate) {
            return ValidationResult.Invalid(
                "An update is already pending admin review for ${originalApp.name}. Please wait until it is reviewed."
            )
        }
        if (!parsedApk.packageName.equals(originalApp.packageName, ignoreCase = false)) {
            return ValidationResult.Invalid(
                "Incompatible APK package name: expected '${originalApp.packageName}', found '${parsedApk.packageName}'."
            )
        }
        if (!parsedApk.hasSigningCerts || parsedApk.signingCertSha256.isBlank()) {
            return ValidationResult.Invalid(
                "Incompatible APK: The update APK must be signed with a valid Android signing certificate."
            )
        }
        if (originalApp.signingCertSha256.isNotBlank()) {
            val expectedCerts = originalApp.signingCertSha256.split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
            val actualCerts = parsedApk.signingCertSha256.split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
            if (expectedCerts.intersect(actualCerts).isEmpty()) {
                return ValidationResult.Invalid(
                    "Incompatible signing certificate: The new APK signature does not match the currently approved APK."
                )
            }
        }
        if (parsedApk.versionCode <= originalApp.versionCode) {
            return ValidationResult.Invalid(
                "Incompatible Version Code: APK versionCode (${parsedApk.versionCode}) must be higher than current approved versionCode (${originalApp.versionCode})."
            )
        }
        if (submittedVersionCode <= originalApp.versionCode) {
            return ValidationResult.Invalid(
                "New Version Code ($submittedVersionCode) must be higher than current approved Version Code (${originalApp.versionCode})."
            )
        }
        if (submittedVersionName.trim().isEmpty()) {
            return ValidationResult.Invalid("New Version Name cannot be empty.")
        }
        if (updateNotes.trim().length < 3) {
            return ValidationResult.Invalid("Please provide What's New / Update Notes (at least 3 characters).")
        }
        return ValidationResult.Valid
    }
}
