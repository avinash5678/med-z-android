package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.MedZCard
import com.example.ui.theme.MedZRadii
import com.example.ui.theme.MedZTheme
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.ThemePreferences

/**
 * Displayed when the user opens Med Z's Health Connect privacy policy / permission rationale
 * from the system Health Connect permission sheet or Android 14+ settings.
 */
class HealthConnectRationaleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        setContent {
            val context = LocalContext.current
            val themePrefs = remember(context) { ThemePreferences(context) }
            MyApplicationTheme(
                visualTheme = themePrefs.visualTheme.value
            ) {
                HealthConnectRationaleContent(onClose = { finish() })
            }
        }
    }
}

@Composable
private fun HealthConnectRationaleContent(onClose: () -> Unit) {
    val colors = MedZTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.backgroundBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Health Connect\nAccess",
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            color = colors.inkPrimary
        )
        Text(
            text = "Med Z requests read-only access to keep your dashboard synchronized with your smartwatch.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.inkSecondary
        )

        MedZCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = colors.cardSurface,
            cornerRadius = MedZRadii.card
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                RationaleBullet(
                    title = "Heart Rate (Read-Only)",
                    body = "Displays your newest heart rate, min/max range, and variability trends across Home, Health, and Records."
                )
                RationaleBullet(
                    title = "Steps (Read-Only, Aggregated)",
                    body = "Reads daily step totals using Health Connect aggregation so steps from both your phone and watch are never double counted."
                )
                RationaleBullet(
                    title = "Background Sync (Optional)",
                    body = "Lets Med Z refresh your heart rate and steps periodically even when the app is closed. If declined, foreground and manual sync remain available."
                )
                RationaleBullet(
                    title = "Privacy & Control",
                    body = "Synced readings are stored strictly in your private signed-in account, never sold or shared with advertisers, and never sent to Ask Med Z unless you opt in. You can revoke access anytime in Health Connect settings."
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Button(
            onClick = onClose,
            shape = RoundedCornerShape(MedZRadii.chip),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.tabActiveBg,
                contentColor = colors.tabActiveIcon
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            Text("Done", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun RationaleBullet(title: String, body: String) {
    val colors = MedZTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = colors.inkPrimary
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkSecondary
        )
    }
}
