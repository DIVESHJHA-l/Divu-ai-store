package com.example

import com.example.model.AppStatus
import com.example.model.ApplicationListing
import com.example.model.MarketplaceConstants
import com.example.model.ParsedApkMetadata
import com.example.model.UpdateApprovalStatus
import com.example.util.ApkParser
import com.example.util.ApkUpdateValidator
import com.example.viewmodel.UpdateApkDraft
import com.example.viewmodel.UploadDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ExampleUnitTest {

  private fun baseApprovedApp(
    uploaderId: String = "uploader_1",
    packageName: String = "com.demo.utility",
    versionCode: Long = 10L,
    versionName: String = "1.0.0",
    signingCertSha256: String = "deadbeef".repeat(8),
    status: String = AppStatus.APPROVED.raw
  ) = ApplicationListing(
    id = "app_123",
    uploaderId = uploaderId,
    uploaderName = "Indie Dev",
    uploaderUsername = "indie_dev",
    name = "Demo Utility",
    packageName = packageName,
    shortDescription = "Fast utility tool",
    fullDescription = "A complete utility tool built for Android.",
    category = "Tools & Utilities",
    versionName = versionName,
    versionCode = versionCode,
    developerName = "Indie Studio",
    iconUrl = "https://example.com/icon.png",
    screenshotUrls = listOf("s1", "s2", "s3"),
    apkUrl = "https://example.com/v1.apk",
    apkSha256 = "f".repeat(64),
    signingCertSha256 = signingCertSha256,
    status = status
  )

  private fun sampleParsedApk(
    packageName: String = "com.demo.utility",
    versionName: String = "2.0.0",
    versionCode: Long = 11L,
    hasSigningCerts: Boolean = true,
    signingCertSha256: String = "deadbeef".repeat(8)
  ) = ParsedApkMetadata(
    packageName = packageName,
    versionName = versionName,
    versionCode = versionCode,
    minSdk = 26,
    minAndroidVersion = "8.0",
    appLabel = "Demo Utility",
    fileSizeBytes = 2048L,
    sha256 = "a".repeat(64),
    hasValidArchive = true,
    hasManifest = true,
    hasDexCode = true,
    hasSigningCerts = hasSigningCerts,
    signingCertSha256 = signingCertSha256,
    requestedPermissions = emptyList(),
    securitySummary = "Valid APK"
  )

  @Test
  fun defaultCategories_containsAll17RequiredMarketplaceCategories() {
    val names = MarketplaceConstants.DEFAULT_CATEGORIES.map { it.name }
    assertEquals(17, names.size)
    assertTrue("Games" in names)
    assertTrue("AI & Artificial Intelligence" in names)
    assertTrue("Tools & Utilities" in names)
    assertTrue("Health & Fitness" in names)
    assertTrue("Other" in names)
  }

  @Test
  fun apkParser_formatsBytesAndSdkLevelsCorrectly() {
    assertEquals("512 B", ApkParser.formatBytes(512L))
    assertEquals("2.0 KB", ApkParser.formatBytes(2048L))
    assertEquals("8.0", ApkParser.sdkToAndroidVersion(26))
    assertEquals("14", ApkParser.sdkToAndroidVersion(34))
    assertEquals("15", ApkParser.sdkToAndroidVersion(35))
  }

  @Test
  fun uploadDraft_requiresValidApkAndThreeToFourScreenshots() {
    val parsed = sampleParsedApk(versionName = "1.2.0", versionCode = 12L)
    val incomplete = UploadDraft(
      appName = "Demo Utility",
      shortDescription = "Fast utility tool",
      fullDescription = "A complete utility tool built for Android.",
      developerName = "Indie Studio",
      versionName = "1.2.0",
      apkFile = File("dummy.apk"),
      parsedApk = parsed
    )
    assertFalse(incomplete.isReadyForPreview)
  }

  @Test
  fun appStatus_parsesMarketplaceReviewStates() {
    assertEquals(AppStatus.PENDING, AppStatus.fromRaw("pending"))
    assertEquals(AppStatus.APPROVED, AppStatus.fromRaw("approved"))
    assertEquals(AppStatus.REJECTED, AppStatus.fromRaw("rejected"))
    assertEquals(AppStatus.BLOCKED, AppStatus.fromRaw("blocked"))
    assertEquals(AppStatus.REMOVED, AppStatus.fromRaw("removed"))
    assertEquals(AppStatus.PENDING, ApplicationListing().appStatus)
  }

  @Test
  fun apkUpdateValidator_rejectsNonOwnerUploaders() {
    val result = ApkUpdateValidator.validateNewApkForApp(
      originalApp = baseApprovedApp(uploaderId = "uploader_1"),
      uploaderId = "intruder_2",
      parsedApk = sampleParsedApk()
    )
    assertTrue(result is ApkUpdateValidator.ValidationResult.Invalid)
    assertTrue((result as ApkUpdateValidator.ValidationResult.Invalid).reason.contains("original uploader"))
  }

  @Test
  fun apkUpdateValidator_rejectsMismatchedPackageName() {
    val result = ApkUpdateValidator.validateNewApkForApp(
      originalApp = baseApprovedApp(packageName = "com.demo.utility"),
      uploaderId = "uploader_1",
      parsedApk = sampleParsedApk(packageName = "com.other.evil")
    )
    assertTrue(result is ApkUpdateValidator.ValidationResult.Invalid)
    assertTrue((result as ApkUpdateValidator.ValidationResult.Invalid).reason.contains("package name"))
  }

  @Test
  fun apkUpdateValidator_rejectsMissingOrMismatchedSigningCertificate() {
    val missingCert = ApkUpdateValidator.validateNewApkForApp(
      originalApp = baseApprovedApp(),
      uploaderId = "uploader_1",
      parsedApk = sampleParsedApk(hasSigningCerts = false, signingCertSha256 = "")
    )
    assertTrue(missingCert is ApkUpdateValidator.ValidationResult.Invalid)

    val mismatchedCert = ApkUpdateValidator.validateNewApkForApp(
      originalApp = baseApprovedApp(signingCertSha256 = "deadbeef".repeat(8)),
      uploaderId = "uploader_1",
      parsedApk = sampleParsedApk(signingCertSha256 = "cafebabe".repeat(8))
    )
    assertTrue(mismatchedCert is ApkUpdateValidator.ValidationResult.Invalid)
    assertTrue((mismatchedCert as ApkUpdateValidator.ValidationResult.Invalid).reason.contains("signing certificate"))
  }

  @Test
  fun apkUpdateValidator_allowsLegacyListingWithBlankCertIfNewApkIsSigned() {
    val result = ApkUpdateValidator.validateNewApkForApp(
      originalApp = baseApprovedApp(signingCertSha256 = ""),
      uploaderId = "uploader_1",
      parsedApk = sampleParsedApk(hasSigningCerts = true, signingCertSha256 = "cafebabe".repeat(8))
    )
    assertEquals(ApkUpdateValidator.ValidationResult.Valid, result)
  }

  @Test
  fun apkUpdateValidator_rejectsEqualOrLowerVersionCode() {
    val equalParsed = ApkUpdateValidator.validateNewApkForApp(
      originalApp = baseApprovedApp(versionCode = 10L),
      uploaderId = "uploader_1",
      parsedApk = sampleParsedApk(versionCode = 10L),
      submittedVersionCode = 10L
    )
    assertTrue(equalParsed is ApkUpdateValidator.ValidationResult.Invalid)

    val lowerSubmitted = ApkUpdateValidator.validateNewApkForApp(
      originalApp = baseApprovedApp(versionCode = 10L),
      uploaderId = "uploader_1",
      parsedApk = sampleParsedApk(versionCode = 12L),
      submittedVersionCode = 9L
    )
    assertTrue(lowerSubmitted is ApkUpdateValidator.ValidationResult.Invalid)
  }

  @Test
  fun apkUpdateValidator_rejectsDuplicatePendingAndNonApprovedParentApps() {
    val pendingUpdate = ApkUpdateValidator.validateNewApkForApp(
      originalApp = baseApprovedApp(),
      uploaderId = "uploader_1",
      parsedApk = sampleParsedApk(),
      hasPendingUpdate = true
    )
    assertTrue(pendingUpdate is ApkUpdateValidator.ValidationResult.Invalid)
    assertTrue((pendingUpdate as ApkUpdateValidator.ValidationResult.Invalid).reason.contains("already pending"))

    listOf(AppStatus.PENDING, AppStatus.REJECTED, AppStatus.BLOCKED, AppStatus.REMOVED).forEach { badStatus ->
      val res = ApkUpdateValidator.validateNewApkForApp(
        originalApp = baseApprovedApp(status = badStatus.raw),
        uploaderId = "uploader_1",
        parsedApk = sampleParsedApk()
      )
      assertTrue("Expected failure for status $badStatus", res is ApkUpdateValidator.ValidationResult.Invalid)
    }
  }

  @Test
  fun apkUpdateValidator_rejectsBlankVersionNameAndShortNotes() {
    val blankName = ApkUpdateValidator.validateNewApkForApp(
      originalApp = baseApprovedApp(),
      uploaderId = "uploader_1",
      parsedApk = sampleParsedApk(),
      submittedVersionName = "   ",
      updateNotes = "Fixed crash"
    )
    assertTrue(blankName is ApkUpdateValidator.ValidationResult.Invalid)

    val shortNotes = ApkUpdateValidator.validateNewApkForApp(
      originalApp = baseApprovedApp(),
      uploaderId = "uploader_1",
      parsedApk = sampleParsedApk(),
      submittedVersionName = "2.0.0",
      updateNotes = "ok"
    )
    assertTrue(shortNotes is ApkUpdateValidator.ValidationResult.Invalid)
  }

  @Test
  fun updateApkDraft_andUpdateApprovalStatus_validateHappyPathAndStates() {
    val app = baseApprovedApp(versionCode = 10L)
    val parsed = sampleParsedApk(versionName = "2.0.0", versionCode = 11L)

    val draftIncomplete = UpdateApkDraft(
      targetApp = app,
      apkFile = File("v2.apk"),
      parsedApk = parsed,
      newVersionName = "2.0.0",
      newVersionCode = "11",
      updateNotes = "hi"
    )
    assertFalse(draftIncomplete.isReadyToSubmit)

    val draftReady = draftIncomplete.copy(updateNotes = "Improved performance and fixed login issue.")
    assertNull(draftReady.formValidationError)
    assertTrue(draftReady.isReadyToSubmit)

    assertEquals(UpdateApprovalStatus.PENDING, UpdateApprovalStatus.fromRaw("pending"))
    assertEquals(UpdateApprovalStatus.APPROVED, UpdateApprovalStatus.fromRaw("approved"))
    assertEquals(UpdateApprovalStatus.REJECTED, UpdateApprovalStatus.fromRaw("rejected"))
    assertEquals(UpdateApprovalStatus.PENDING, UpdateApprovalStatus.fromRaw(null))
  }
}
