package com.example.ui.screens.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.UserProfile
import com.example.ui.components.ApkWorldLogo
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.VioletGlow
import com.example.ui.theme.VioletPrimary
import com.example.viewmodel.AuthUiState

// 3. GOOGLE SIGN-IN & CLOUD PROFILE @USERNAME SETUP SCREEN
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    isSignedIn: Boolean,
    userProfile: UserProfile?,
    profileSyncError: String? = null,
    uiState: AuthUiState,
    onFullNameChange: (String) -> Unit,
    onUsernameChange: (String) -> Unit,
    onGoogleSignInClick: () -> Unit,
    onRetryProfileSync: () -> Unit = {},
    onSaveProfileSetup: () -> Unit,
    onContinueBrowsing: () -> Unit,
    onBack: () -> Unit
) {
    LaunchedEffect(userProfile?.userId, userProfile?.profileCompleted) {
        if (userProfile != null && !userProfile.profileCompleted) {
            if (uiState.fullNameInput.isBlank() && userProfile.displayName.isNotBlank()) {
                onFullNameChange(userProfile.displayName)
            }
            if (uiState.usernameInput.isBlank() && userProfile.username.isNotBlank()) {
                onUsernameChange(userProfile.username)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when {
                            isSignedIn && userProfile != null && !userProfile.profileCompleted -> "Complete Cloud Profile"
                            isSignedIn -> "Cloud Account"
                            else -> "Sign In to divu स्टोर्स"
                        }
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                ApkWorldLogo()

                when {
                    isSignedIn && userProfile != null && userProfile.profileCompleted -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = EmeraldContainer),
                            border = BorderStroke(1.dp, EmeraldVerified.copy(alpha = 0.6f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CloudDone,
                                    contentDescription = "Cloud Account Synced",
                                    tint = EmeraldVerified,
                                    modifier = Modifier.size(34.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Cloud Account Synced",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = EmeraldVerified,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${userProfile.effectiveName} • @${userProfile.username}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    if (userProfile.email.isNotBlank()) {
                                        Text(
                                            text = userProfile.email,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                        Button(
                            onClick = onContinueBrowsing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("auth_continue_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = VioletPrimary)
                        ) {
                            Text("Continue to divu स्टोर्स")
                        }
                    }

                    isSignedIn && userProfile != null -> {
                        Text(
                            text = "Choose Your Unique @username",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Your Google account (${userProfile.email}) is connected to the Cloud Database. Set your Name and Unique @username so anyone can search and find your uploaded APKs — even if you reinstall the app.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedTextField(
                                    value = uiState.fullNameInput,
                                    onValueChange = onFullNameChange,
                                    label = { Text("Full Name *") },
                                    placeholder = { Text("Divu Creator") },
                                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_name_input")
                                )

                                OutlinedTextField(
                                    value = uiState.usernameInput,
                                    onValueChange = onUsernameChange,
                                    label = { Text("Unique Username *") },
                                    placeholder = { Text("divu_creator") },
                                    prefix = { Text("@", color = VioletGlow) },
                                    leadingIcon = { Icon(Icons.Default.AlternateEmail, contentDescription = null) },
                                    trailingIcon = {
                                        when {
                                            uiState.usernameChecking -> {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(18.dp),
                                                    strokeWidth = 2.dp
                                                )
                                            }
                                            uiState.usernameAvailable == true -> {
                                                Icon(
                                                    Icons.Default.CheckCircle,
                                                    contentDescription = "Available",
                                                    tint = EmeraldVerified
                                                )
                                            }
                                            uiState.usernameAvailable == false -> {
                                                Icon(
                                                    Icons.Default.ErrorOutline,
                                                    contentDescription = "Taken",
                                                    tint = CrimsonAlert
                                                )
                                            }
                                        }
                                    },
                                    supportingText = {
                                        val msg = when {
                                            uiState.usernameInput.isBlank() ->
                                                "Letters, numbers, or _ (min 3 chars). Anyone can search @username to find all your APKs."
                                            uiState.usernameAvailable == true ->
                                                "@${uiState.usernameInput} is unique and available!"
                                            uiState.usernameAvailable == false ->
                                                "@${uiState.usernameInput} is already taken. Pick another."
                                            else ->
                                                "3–30 chars: letters, numbers, underscores only."
                                        }
                                        Text(
                                            text = msg,
                                            color = when (uiState.usernameAvailable) {
                                                true -> EmeraldVerified
                                                false -> CrimsonAlert
                                                null -> MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_username_input")
                                )

                                if (uiState.errorMessage != null) {
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = CrimsonContainer,
                                        border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.5f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = uiState.errorMessage,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CrimsonAlert,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }

                                Button(
                                    onClick = onSaveProfileSetup,
                                    enabled = !uiState.isSubmitting,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("auth_save_profile_button"),
                                    colors = ButtonDefaults.buttonColors(containerColor = VioletPrimary)
                                ) {
                                    if (uiState.isSubmitting) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = Color.White,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text("Saving to Cloud Database...")
                                    } else {
                                        Text("Save Profile & Continue")
                                    }
                                }
                            }
                        }
                    }

                    isSignedIn && userProfile == null -> {
                        val syncErr = profileSyncError ?: uiState.errorMessage
                        if (syncErr != null) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = CrimsonContainer),
                                border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.5f))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "Cloud Sync Issue",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = CrimsonAlert,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = syncErr,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Button(
                                        onClick = onRetryProfileSync,
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = ButtonDefaults.buttonColors(containerColor = VioletPrimary)
                                    ) {
                                        Text("Retry Cloud Sync")
                                    }
                                }
                            }
                        } else {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CircularProgressIndicator(color = VioletPrimary, modifier = Modifier.size(24.dp))
                                    Text(
                                        text = "Syncing your Cloud Firestore account...",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        Text(
                            text = "Sign In with Cloud Sync",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Sign in with Google so your account, unique @username, uploaded APKs, saved bookmarks, and download history stay permanently in Cloud Firestore across reinstalls and devices.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, VioletPrimary.copy(alpha = 0.45f))
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Cloud Database Benefits",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text("• Never lose your account or uploads when deleting/reinstalling the app", style = MaterialTheme.typography.bodySmall)
                                Text("• Publicly searchable @username profile visible to all divu स्टोर्स users", style = MaterialTheme.typography.bodySmall)
                                Text("• Publish APKs, post verified reviews, and sync saved apps across devices", style = MaterialTheme.typography.bodySmall)

                                if (uiState.statusMessage != null) {
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = EmeraldContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = uiState.statusMessage,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = EmeraldVerified,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }

                                if (uiState.errorMessage != null) {
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = CrimsonContainer,
                                        border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.5f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = uiState.errorMessage,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CrimsonAlert,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }

                                Button(
                                    onClick = onGoogleSignInClick,
                                    enabled = !uiState.isSubmitting,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("google_sign_in_button"),
                                    colors = ButtonDefaults.buttonColors(containerColor = VioletPrimary)
                                ) {
                                    if (uiState.isSubmitting) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = Color.White,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text("Connecting with Google...")
                                    } else {
                                        Icon(Icons.Default.AccountCircle, contentDescription = null)
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text("Continue with Google")
                                    }
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = onContinueBrowsing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Text("Continue Browsing Without Account")
                        }
                    }
                }
            }
        }
    }
}
