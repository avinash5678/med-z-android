package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Biotech
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocalPharmacy
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.MedicationItem
import com.example.data.model.RecommendedLabTest
import com.example.ui.theme.MedZRadii
import com.example.ui.theme.MedZTheme
import com.example.util.IndianPharmacy
import com.example.util.IndianPharmacyHelper

@Composable
fun PreferredPharmacySelector(
    selectedPharmacy: IndianPharmacy,
    onSelectPharmacy: (IndianPharmacy) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MedZTheme.colors
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.LocalPharmacy,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Preferred Pharmacy: ${selectedPharmacy.displayName}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = colors.inkPrimary
            )
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(IndianPharmacy.entries) { pharmacy ->
                val selected = pharmacy == selectedPharmacy
                Surface(
                    shape = RoundedCornerShape(MedZRadii.chip),
                    color = if (selected) colors.tabActiveBg else colors.iconButtonBg,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(MedZRadii.chip))
                        .clickable { onSelectPharmacy(pharmacy) }
                        .testTag("pharmacy_selector_${pharmacy.id}")
                ) {
                    Text(
                        text = pharmacy.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) colors.tabActiveIcon else colors.inkSecondary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MedicineBuyCard(
    medicine: MedicationItem,
    preferredPharmacy: IndianPharmacy,
    itemIndex: Int,
    onOpenPharmacy: (IndianPharmacy, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MedZTheme.colors
    val query = remember(medicine) { medicine.buyQuery }
    var showPlatformMenu by remember { mutableStateOf(false) }

    val metaSummary = remember(medicine) {
        listOf(medicine.dosage, medicine.frequency, medicine.timing, medicine.duration)
            .filter { it.isNotBlank() }
            .joinToString(" • ")
    }

    MedZCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("rx_medicine_card_$itemIndex"),
        containerColor = colors.iconButtonBg.copy(alpha = 0.75f),
        cornerRadius = 18.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(colors.bentoMint),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Medication,
                        contentDescription = null,
                        tint = colors.inkPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = query.ifBlank { medicine.name },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.inkPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (metaSummary.isNotBlank()) {
                        Text(
                            text = metaSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary
                        )
                    }
                    if (medicine.instructions.isNotBlank()) {
                        Text(
                            text = medicine.instructions,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkMuted
                        )
                    }
                }
            }

            if (query.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { onOpenPharmacy(preferredPharmacy, query) },
                        shape = RoundedCornerShape(
                            topStart = MedZRadii.chip,
                            bottomStart = MedZRadii.chip,
                            topEnd = 6.dp,
                            bottomEnd = 6.dp
                        ),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("rx_buy_button_$itemIndex")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ShoppingBag,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Buy on ${preferredPharmacy.shortLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }

                    Spacer(modifier = Modifier.width(2.dp))

                    Box {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(48.dp)
                                .clip(
                                    RoundedCornerShape(
                                        topStart = 6.dp,
                                        bottomStart = 6.dp,
                                        topEnd = MedZRadii.chip,
                                        bottomEnd = MedZRadii.chip
                                    )
                                )
                                .background(colors.accent.copy(alpha = 0.88f))
                                .clickable { showPlatformMenu = true }
                                .padding(horizontal = 10.dp)
                                .testTag("rx_buy_dropdown_$itemIndex"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Compare other pharmacies for $query",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = showPlatformMenu,
                            onDismissRequest = { showPlatformMenu = false }
                        ) {
                            IndianPharmacy.entries.forEach { platform ->
                                DropdownMenuItem(
                                    text = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "Compare on ${platform.displayName}",
                                                fontWeight = if (platform == preferredPharmacy) FontWeight.Bold else FontWeight.Normal
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Icon(
                                                imageVector = Icons.Outlined.OpenInNew,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    },
                                    onClick = {
                                        showPlatformMenu = false
                                        onOpenPharmacy(platform, query)
                                    },
                                    modifier = Modifier.testTag("rx_compare_${platform.id}_$itemIndex")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PharmacyComplianceBanner(modifier: Modifier = Modifier) {
    val colors = MedZTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.bentoButter.copy(alpha = 0.6f))
            .padding(horizontal = 12.dp, vertical = 9.dp)
            .testTag("pharmacy_compliance_note"),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = colors.inkPrimary,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(15.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = IndianPharmacyHelper.COMPLIANCE_NOTE,
            style = MaterialTheme.typography.labelSmall,
            color = colors.inkSecondary
        )
    }
}

@Composable
fun RecommendedLabTestsCard(
    labTests: List<RecommendedLabTest>,
    onBookTest: (String) -> Unit,
    onBookAllTests: (List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    if (labTests.isEmpty()) return
    val colors = MedZTheme.colors

    MedZCard(
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = colors.bentoSky.copy(alpha = 0.8f),
                shape = RoundedCornerShape(MedZRadii.tile)
            )
            .testTag("recommended_lab_tests_card"),
        containerColor = colors.bentoSky.copy(alpha = 0.42f),
        cornerRadius = MedZRadii.tile
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Biotech,
                            contentDescription = null,
                            tint = colors.inkPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Recommended Lab Tests",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.inkPrimary
                        )
                        Text(
                            text = "${labTests.size} test${if (labTests.size > 1) "s" else ""} advised on this Rx",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkSecondary
                        )
                    }
                }

                if (labTests.size > 1) {
                    OutlinedButton(
                        onClick = { onBookAllTests(labTests.map { it.testName }) },
                        shape = RoundedCornerShape(MedZRadii.chip),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("book_all_lab_tests_button")
                    ) {
                        Text(
                            text = "Book All Tests",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.inkPrimary
                        )
                    }
                }
            }

            labTests.forEachIndexed { idx, test ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.cardSurface)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("recommended_lab_test_row_$idx"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = test.testName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.inkPrimary
                        )
                        if (test.notes.isNotBlank()) {
                            Text(
                                text = test.notes,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.statusCaution,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Button(
                        onClick = { onBookTest(test.testName) },
                        shape = RoundedCornerShape(MedZRadii.chip),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.tabActiveBg,
                            contentColor = colors.tabActiveIcon
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("book_lab_test_button_$idx")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarToday,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Book Appointment",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PrescriptionFulfillmentSection(
    medications: List<MedicationItem>,
    recommendedLabTests: List<RecommendedLabTest>,
    preferredPharmacy: IndianPharmacy,
    onSelectPharmacy: (IndianPharmacy) -> Unit,
    onBookLabTests: (List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (medications.isNotEmpty()) {
            PreferredPharmacySelector(
                selectedPharmacy = preferredPharmacy,
                onSelectPharmacy = onSelectPharmacy
            )
            medications.forEachIndexed { idx, med ->
                MedicineBuyCard(
                    medicine = med,
                    preferredPharmacy = preferredPharmacy,
                    itemIndex = idx,
                    onOpenPharmacy = { platform, query ->
                        IndianPharmacyHelper.openPharmacyUrl(context, platform, query)
                    }
                )
            }
            PharmacyComplianceBanner()
        }

        if (recommendedLabTests.isNotEmpty()) {
            RecommendedLabTestsCard(
                labTests = recommendedLabTests,
                onBookTest = { testName -> onBookLabTests(listOf(testName)) },
                onBookAllTests = onBookLabTests
            )
        }
    }
}
