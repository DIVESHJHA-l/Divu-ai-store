package com.example

import com.example.model.AppStatus
import com.example.model.ApplicationListing
import com.example.model.MarketplaceConstants
import com.example.model.ParsedApkMetadata
import com.example.util.ApkParser
import com.example.viewmodel.UploadDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ExampleUnitTest {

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
    val parsed = ParsedApkMetadata(
      packageName = "com.demo.utility",
      versionName = "1.2.0",
      versionCode = 12L,
      minSdk = 26,
      minAndroidVersion = "8.0",
      appLabel = "Demo Utility",
      fileSizeBytes = 1024L,
      sha256 = "a".repeat(64),
      hasValidArchive = true,
      hasManifest = true,
      hasDexCode = true,
      hasSigningCerts = true,
      requestedPermissions = emptyList(),
      securitySummary = "Valid APK"
    )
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
}
