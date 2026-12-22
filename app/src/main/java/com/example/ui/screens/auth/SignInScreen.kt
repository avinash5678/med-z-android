package com.example.ui.screens.auth

import com.example.ui.components.ink
import com.example.ui.components.GlassButton
import com.example.ui.components.Glass
import android.app.Activity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.google.firebase.auth.AuthCredential
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.MedZBrandLogo
import com.example.ui.components.MedZCard
import com.example.ui.theme.MedZRadii
import com.example.ui.theme.MedZTheme
import com.example.ui.viewmodel.AuthUiState

@Composable
fun SignInScreen(
    authState: AuthUiState,
    onEmailSignIn: suspend (AuthCredential) -> Unit,
    onSignInClick: (Activity) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val colors = MedZTheme.colors
    val scrollState = rememberScrollState()
    val showEmail = remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        if (showEmail.value && activity != null) {
            Surface(Modifier.align(Alignment.Center), shape = MaterialTheme.shapes.extraLarge) {
                EmailOtpForm(null, { showEmail.value = false }, onEmailSignIn)
            }
            return@Box
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                // Hero visual
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(MedZRadii.hero))
                        .background(colors.bentoMint),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_heart_hero_1796569738601),
                        contentDescription = "Med Z heart visual",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MedZBrandLogo(
                        size = 42.dp,
                        cornerRadius = 12.dp,
                        modifier = Modifier.testTag("sign_in_brand_logo")
                    )
                    Column {
                        Text(
                            text = "Med Z",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.accent,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Personal Health Companion",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkSecondary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Tracking your\nhealth, clearly.",
                    style = MaterialTheme.typography.displayMedium,
                    color = colors.inkPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Log real vitals, scan prescriptions with AI, and keep records synced privately to your Med Z account.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSecondary
                )

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HighlightPillCard(
                        icon = Icons.Outlined.MonitorHeart,
                        label = "Live Vitals",
                        bg = colors.bentoSky,
                        modifier = Modifier.weight(1f)
                    )
                    HighlightPillCard(
                        icon = Icons.Outlined.DocumentScanner,
                        label = "Scan Rx",
                        bg = colors.bentoMint,
                        modifier = Modifier.weight(1f)
                    )
                    HighlightPillCard(
                        icon = Icons.Outlined.AutoAwesome,
                        label = "Ask Med Z",
                        bg = colors.bentoButter,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (authState is AuthUiState.Unauthenticated && authState.errorMessage != null) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            text = authState.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                val isLoading = authState is AuthUiState.Loading
                GlassButton(
                    onClick = { if (activity != null) onSignInClick(activity) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("google_sign_in_button"),
                    enabled = !isLoading && activity != null,
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = Glass.Primary.ink,
                            strokeWidth = 2.5.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Signing in...", fontWeight = FontWeight.SemiBold)
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                modifier = Modifier.size(26.dp),
                                shape = CircleShape,
                                color = Color.White
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "G",
                                        color = Color(0xFF4285F4),
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 15.sp
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Continue with Google",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                GlassButton(
                    onClick = { showEmail.value = true },
                    enabled = !isLoading && activity != null,
                    variant = Glass.Clear,
                    modifier = Modifier.fillMaxWidth().testTag("email_sign_in_button")
                ) { Text("Continue with email", fontWeight = FontWeight.Bold) }
                Text(
                    text = "Protected by Firebase Authentication & Cloud Firestore",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkMuted,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun HighlightPillCard(
    icon: ImageVector,
    label: String,
    bg: Color,
    modifier: Modifier = Modifier
) {
    val colors = MedZTheme.colors
    MedZCard(
        modifier = modifier,
        containerColor = bg,
        cornerRadius = 22.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = colors.inkPrimary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = colors.inkPrimary,
                maxLines = 1
            )
        }
    }
}
