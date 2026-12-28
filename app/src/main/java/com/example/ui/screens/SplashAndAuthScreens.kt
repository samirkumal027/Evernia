package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.app.EverniaStrings
import com.example.app.GoogleSignInButton
import com.example.ui.components.EverniaAvatar
import com.example.ui.components.EverniaLogoMark
import com.example.ui.theme.everniaCardBorder
import kotlinx.coroutines.delay

@Composable
fun EverniaSplashScreen(
    strings: EverniaStrings,
    onFinished: () -> Unit,
) {
    var phase by remember { mutableStateOf(0) }
    val scale by animateFloatAsState(
        targetValue = if (phase >= 1) 1f else 0.72f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "splash_scale",
    )
    val textAlpha by animateFloatAsState(
        targetValue = if (phase >= 2) 1f else 0f,
        animationSpec = tween(durationMillis = 480),
        label = "splash_text",
    )

    LaunchedEffect(Unit) {
        phase = 1
        delay(320)
        phase = 2
        delay(1050)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surface,
                        MaterialTheme.colorScheme.background,
                    )
                )
            )
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.padding(32.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(144.dp)
                        .scale(scale * 1.15f)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f),
                                    MaterialTheme.colorScheme.background.copy(alpha = 0f),
                                )
                            )
                        )
                )
                EverniaLogoMark(size = 104.dp, modifier = Modifier.scale(scale))
            }
            Text(
                text = strings.brandName,
                style = MaterialTheme.typography.displayMedium.copy(letterSpacing = 2.sp),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.alpha(textAlpha),
            )
            Text(
                text = strings.brandMeaning,
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp),
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier.alpha(textAlpha),
            )
            Text(
                text = strings.tagline,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.alpha(textAlpha),
            )
        }
    }
}

@Composable
fun EverniaWelcomeAuthScreen(
    strings: EverniaStrings,
    claimedUsernames: Set<String> = emptySet(),
    onGoogleSuccess: () -> Unit,
    onGuestContinue: (displayName: String, photoUri: String) -> Unit,
) {
    var showGuestForm by remember { mutableStateOf(false) }
    var guestName by remember { mutableStateOf("") }
    var guestNameError by remember { mutableStateOf<String?>(null) }
    var nameSuggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var guestPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var authError by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) guestPhotoUri = uri }

    val previewHero = if (LocalInspectionMode.current) painterResource(R.drawable.img_evernia_hero) else null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        AsyncImage(
            model = R.drawable.img_evernia_hero,
            contentDescription = "EVERNIA WORLD aurora backdrop",
            placeholder = previewHero,
            error = previewHero,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .alpha(0.65f),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.background.copy(alpha = 0.1f),
                            MaterialTheme.colorScheme.background,
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(36.dp))
            EverniaLogoMark(size = 84.dp)
            Spacer(Modifier.height(20.dp))
            Text(
                text = strings.welcomeTitle,
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = strings.welcomeSubtitle,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = strings.tagline,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(28.dp))

            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = everniaCardBorder(1.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (!showGuestForm) {
                        GoogleSignInButton(
                            label = strings.continueWithGoogle,
                            onAuthSuccess = onGoogleSuccess,
                            onAuthError = { authError = it },
                        )

                        OutlinedButton(
                            onClick = { showGuestForm = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("continue_guest_button"),
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Icon(Icons.Filled.PersonOutline, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(strings.continueAsGuest, style = MaterialTheme.typography.labelLarge)
                        }

                        if (!authError.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = authError!!,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    Icons.Filled.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Google Sign-In unlocks cloud sync, unique global usernames, saved Kumal Chat history, Market listings & Community. Guest mode runs offline tools, Clock, Alarms, Local Music & cached news.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Set Up Guest Profile",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        EverniaAvatar(
                            photoUrl = guestPhotoUri?.toString(),
                            displayName = guestName,
                            size = 76.dp,
                        )
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.testTag("guest_pick_photo_button"),
                        ) {
                            Icon(Icons.Filled.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Choose Photo (Optional)")
                        }
                        OutlinedTextField(
                            value = guestName,
                            onValueChange = {
                                guestName = it.take(36)
                                guestNameError = null
                                nameSuggestions = emptyList()
                            },
                            label = { Text("Display Name / Username *") },
                            placeholder = { Text("e.g., Samir, Alex, Priya") },
                            isError = guestNameError != null,
                            supportingText = {
                                Text(
                                    guestNameError ?: "Required • Unique (case-insensitive, e.g. SAMIR = samir)",
                                    color = if (guestNameError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("guest_name_input"),
                        )
                        if (nameSuggestions.isNotEmpty()) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    "Try one of these available usernames:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                androidx.compose.foundation.layout.FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    nameSuggestions.forEach { suggestion ->
                                        androidx.compose.material3.AssistChip(
                                            onClick = {
                                                guestName = suggestion
                                                guestNameError = null
                                                nameSuggestions = emptyList()
                                            },
                                            label = { Text(suggestion) },
                                        )
                                    }
                                }
                            }
                        }
                        Button(
                            onClick = {
                                val validationErr = com.example.data.UsernameRules.validate(guestName)
                                if (validationErr != null) {
                                    guestNameError = validationErr
                                    nameSuggestions = emptyList()
                                    return@Button
                                }
                                val normKey = com.example.data.UsernameRules.normalizeKey(guestName)
                                val taken = claimedUsernames.map { com.example.data.UsernameRules.normalizeKey(it) }.toSet()
                                if (normKey in taken) {
                                    guestNameError = "Username \"${guestName.trim()}\" is unavailable (case-insensitive match)."
                                    nameSuggestions = com.example.data.UsernameRules.generateSuggestions(guestName, taken)
                                    return@Button
                                }
                                onGuestContinue(
                                    guestName.trim(),
                                    guestPhotoUri?.toString().orEmpty(),
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("guest_enter_button"),
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Text("Enter EVERNIA WORLD", fontWeight = FontWeight.SemiBold)
                        }
                        TextButton(onClick = { showGuestForm = false }) {
                            Text("Back to Sign-In Options")
                        }
                    }
                }
            }

            Spacer(Modifier.height(28.dp))
            Text(
                text = strings.designedBy,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "EVERYTHING. EVERYWHERE. ALL IN ONE.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
