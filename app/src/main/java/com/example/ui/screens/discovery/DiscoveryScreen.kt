package com.example.ui.screens.discovery

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Biotech
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Directions
import androidx.compose.material.icons.outlined.EditLocationAlt
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CareSortOption
import com.example.data.model.LabTest
import com.example.data.model.Medicine
import com.example.data.model.NearbyCarePlace
import com.example.data.repository.DiscoveryRepository
import com.example.ui.components.ErrorRetryCard
import com.example.ui.components.MedZCard
import com.example.ui.components.MedZSegmentedControl
import com.example.ui.components.PillChip
import com.example.ui.components.RoundIconButton
import com.example.ui.components.SkeletonBox
import com.example.ui.components.SourceBadge
import com.example.ui.theme.MedZRadii
import com.example.ui.theme.MedZTheme
import com.example.ui.viewmodel.DiscoveryTab
import com.example.ui.viewmodel.DiscoveryViewModel
import com.example.ui.viewmodel.IndianDoctorSpecialties
import com.example.util.AppPreferences
import com.example.util.ExternalUrlHelper
import com.example.util.NearbyCareParser
import java.util.Locale

private val DiscoveryCardCorner = 20.dp

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DiscoveryScreen(
    viewModel: DiscoveryViewModel,
    onAskAboutItem: (String) -> Unit,
    onBookCareAppointment: (doctorOrLab: String, specialty: String, clinicOrAddress: String) -> Unit = { _, _, _ -> },
    appPreferences: AppPreferences? = null,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    val colors = MedZTheme.colors
    val context = LocalContext.current
    var showEditLocationDialog by remember { mutableStateOf(false) }
    var locationInput by remember { mutableStateOf("") }
    var dialogValidationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(context, appPreferences) {
        if (appPreferences != null) {
            viewModel.attachContext(context, appPreferences)
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.detectCurrentLocation()
        } else {
            viewModel.onLocationPermissionDenied()
        }
    }

    // Auto-trigger location detection once if permission is already granted and no area is set
    LaunchedEffect(Unit) {
        if (!state.hasAreaSelected && viewModel.hasLocationPermission()) {
            viewModel.detectCurrentLocation()
        }
    }

    val openMaps: (NearbyCarePlace) -> Unit = remember(context, state.locationLabel) {
        { place ->
            val url = NearbyCareParser.buildMapsSearchUrl(place, state.locationLabel)
            ExternalUrlHelper.openWebUrl(
                context = context,
                rawUrl = url,
                fallbackMessage = "Unable to open Google Maps"
            )
        }
    }

    val openUrl: (String) -> Unit = remember(context) {
        { url ->
            ExternalUrlHelper.openWebUrl(
                context = context,
                rawUrl = url,
                fallbackMessage = "Unable to open listing link"
            )
        }
    }

    val medicineCategories = remember {
        listOf("All", "Antibiotics", "Diabetes", "Cardiovascular", "Respiratory", "Gastrointestinal", "Vitamins & Supplements")
    }
    val labCategories = remember {
        listOf("All", "Blood Test", "Diabetes", "Cardiac", "Biochemistry", "Hormones", "Vitamins")
    }

    val isCareFinderMode = state.activeTab == DiscoveryTab.LABS || state.activeTab == DiscoveryTab.DOCTORS

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundBrush)
    ) {
        // 1. Sticky Frosted-Glass iOS Header
        DiscoveryStickyHeader(
            activeTab = state.activeTab,
            locationLabel = state.locationLabel,
            locationLat = state.locationLat,
            isLocationManual = state.isLocationManual,
            isDetectingLocation = state.isDetectingLocation,
            locationError = state.locationError,
            bookingLabTests = state.bookingLabTests,
            onBack = onBack,
            onSelectTab = viewModel::setTab,
            onDetectLocation = {
                if (viewModel.hasLocationPermission()) {
                    viewModel.detectCurrentLocation()
                } else {
                    locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
            },
            onEditLocation = {
                locationInput = state.locationLabel.orEmpty()
                dialogValidationError = null
                showEditLocationDialog = true
            },
            onClearBookingTests = viewModel::clearBookingLabTests
        )

        // 2. Smooth 60fps Scrollable Feed
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .testTag("discovery_screen_list"),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 52.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (isCareFinderMode) {
                // Specialty snap-scrolling chips on Doctors tab
                if (state.activeTab == DiscoveryTab.DOCTORS) {
                    item(key = "doctor_specialties", contentType = "filter_strip") {
                        DoctorSpecialtyStrip(
                            selectedSpecialty = state.selectedSpecialty,
                            onSelectSpecialty = viewModel::selectSpecialty
                        )
                    }
                }

                // Section Title & Sort Options Row
                item(key = "care_sort_row", contentType = "sort_bar") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (state.activeTab == DiscoveryTab.LABS) {
                                "Nearby Diagnostic Labs"
                            } else {
                                "Top ${state.selectedSpecialty}s"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.inkPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CareSortOption.entries.forEach { option ->
                                val selected = state.sortOption == option
                                Surface(
                                    shape = RoundedCornerShape(MedZRadii.chip),
                                    color = if (selected) colors.tabActiveBg else colors.cardSurface,
                                    border = if (selected) null else BorderStroke(0.75.dp, colors.divider),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(MedZRadii.chip))
                                        .clickable(role = Role.Tab) { viewModel.selectSortOption(option) }
                                        .testTag("sort_${option.name.lowercase()}")
                                ) {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selected) colors.tabActiveIcon else colors.inkSecondary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (!state.hasAreaSelected) {
                    item(key = "no_location_prompt", contentType = "empty_card") {
                        MedZCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("care_no_location_prompt"),
                            containerColor = colors.cardSurface,
                            cornerRadius = DiscoveryCardCorner
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(CircleShape)
                                        .background(colors.bentoMint),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.LocationOn,
                                        contentDescription = null,
                                        tint = colors.inkPrimary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Text(
                                    text = "Set your area in India",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.inkPrimary
                                )
                                Text(
                                    text = "We never show fabricated listings. Tap Detect or enter your city, locality, or 6-digit PIN code to load verified ${if (state.activeTab == DiscoveryTab.LABS) "diagnostic labs" else "doctors"} nearby.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkSecondary
                                )
                                Button(
                                    onClick = {
                                        locationInput = ""
                                        dialogValidationError = null
                                        showEditLocationDialog = true
                                    },
                                    shape = RoundedCornerShape(MedZRadii.chip),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.tabActiveBg,
                                        contentColor = colors.tabActiveIcon
                                    ),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Enter City / PIN Code", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                } else if (state.isLoadingNearby) {
                    // Fixed-height shimmer skeletons matching NearbyCarePlaceCard dimensions (zero CLS)
                    items(count = 3, key = { "skeleton_place_$it" }, contentType = { "skeleton" }) {
                        SkeletonBox(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(178.dp),
                            cornerRadius = DiscoveryCardCorner
                        )
                    }
                } else {
                    if (!state.nearbyError.isNullOrBlank()) {
                        item(key = "nearby_error", contentType = "error") {
                            ErrorRetryCard(
                                message = state.nearbyError!!,
                                onRetry = { viewModel.retryNearbyLookup() }
                            )
                        }
                    }

                    val activeList = if (state.activeTab == DiscoveryTab.LABS) {
                        state.sortedLabs
                    } else {
                        state.sortedDoctors
                    }

                    if (activeList.isEmpty() && state.nearbyError.isNullOrBlank()) {
                        item(key = "empty_places", contentType = "empty_card") {
                            EmptyDiscoveryCard(
                                message = "No verified listings returned for ${state.locationLabel ?: "this area"}. Try editing your city or PIN code."
                            )
                        }
                    } else {
                        items(
                            items = activeList,
                            key = { "${state.activeTab.name}_${it.id}_${it.name}" },
                            contentType = { "care_place_card" }
                        ) { place ->
                            NearbyCarePlaceCard(
                                place = place,
                                onDirections = { openMaps(place) },
                                onBookAppointment = {
                                    val bookedTitle = if (state.activeTab == DiscoveryTab.LABS && state.bookingLabTests.isNotEmpty()) {
                                        "${state.bookingLabTests.joinToString(", ")} at ${place.name}"
                                    } else {
                                        place.name
                                    }
                                    val bookedSpec = if (state.activeTab == DiscoveryTab.LABS && state.bookingLabTests.isNotEmpty()) {
                                        "Diagnostic Lab • ${state.bookingLabTests.joinToString(", ")}"
                                    } else {
                                        place.categoryOrSpecialty
                                    }
                                    onBookCareAppointment(
                                        bookedTitle,
                                        bookedSpec,
                                        place.address ?: state.locationLabel.orEmpty()
                                    )
                                }
                            )
                        }
                    }

                    if (state.groundingSources.isNotEmpty()) {
                        item(key = "grounding_sources", contentType = "sources") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = if (state.usedGoogleMapsGrounding) "Sources (Google Maps)" else "Sources (Google Search)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.inkMuted,
                                    fontWeight = FontWeight.SemiBold
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    state.groundingSources.take(5).forEach { src ->
                                        Surface(
                                            shape = RoundedCornerShape(MedZRadii.chip),
                                            color = colors.cardSurface,
                                            border = BorderStroke(0.75.dp, colors.divider),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(MedZRadii.chip))
                                                .clickable { openUrl(src.uri) }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = src.title.take(28),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.inkSecondary,
                                                    maxLines = 1
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Icon(
                                                    imageVector = Icons.Outlined.OpenInNew,
                                                    contentDescription = "Open source",
                                                    tint = colors.inkMuted,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "care_disclaimer", contentType = "disclaimer") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.cardSurface)
                            .border(0.75.dp, colors.divider.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = "Listing disclaimer",
                            tint = colors.inkMuted,
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Ratings and listing details are sourced from public listings. Please confirm timings, fees, NABL accreditation, and appointment availability directly with the clinic or lab.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkMuted
                        )
                    }
                }
            } else {
                // Reference Catalog Tabs: Lab Tests & Medicines (INR)
                item(key = "catalog_search", contentType = "search_bar") {
                    CatalogSearchBar(
                        initialQuery = state.searchQuery,
                        placeholder = if (state.activeTab == DiscoveryTab.MEDICINES) {
                            "Search medicines, salt, generic..."
                        } else {
                            "Search CBC, HbA1c, LFT, KFT, Vitamin D..."
                        },
                        onQueryChange = viewModel::onSearchQueryChange
                    )
                }

                item(key = "catalog_notice", contentType = "banner") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.bentoButter.copy(alpha = 0.7f))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = colors.inkPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (state.activeTab == DiscoveryTab.LAB_TESTS) {
                                DiscoveryRepository.INDIA_PRICE_DISCLAIMER
                            } else {
                                DiscoveryRepository.INDIA_MED_PRICE_DISCLAIMER
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = colors.inkPrimary
                        )
                    }
                }

                val activeCategories = if (state.activeTab == DiscoveryTab.MEDICINES) medicineCategories else labCategories
                item(key = "catalog_categories", contentType = "filter_strip") {
                    val catRowState = rememberLazyListState()
                    LazyRow(
                        state = catRowState,
                        flingBehavior = rememberSnapFlingBehavior(catRowState),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(activeCategories, key = { it }) { category ->
                            PillChip(
                                label = category,
                                selected = state.selectedCategory == category,
                                onClick = { viewModel.onCategorySelect(category) }
                            )
                        }
                    }
                }

                if (state.activeTab == DiscoveryTab.MEDICINES) {
                    if (state.medicines.isEmpty()) {
                        item(key = "empty_meds", contentType = "empty_card") {
                            EmptyDiscoveryCard(message = "No medicines match your search")
                        }
                    } else {
                        items(state.medicines, key = { it.id }, contentType = { "medicine_card" }) { medicine ->
                            MedicineCard(
                                medicine = medicine,
                                onClick = { viewModel.selectMedicine(medicine) }
                            )
                        }
                    }
                } else {
                    if (state.labTests.isEmpty()) {
                        item(key = "empty_labs", contentType = "empty_card") {
                            EmptyDiscoveryCard(message = "No diagnostic tests match your search")
                        }
                    } else {
                        items(state.labTests, key = { it.id }, contentType = { "lab_test_card" }) { test ->
                            LabTestCard(
                                test = test,
                                onClick = { viewModel.selectLabTest(test) }
                            )
                        }
                    }
                }
            }
        }
    }

    // Manual Indian City / Locality / 6-digit PIN Code Dialog
    if (showEditLocationDialog) {
        AlertDialog(
            onDismissRequest = { showEditLocationDialog = false },
            containerColor = colors.cardSurface,
            title = {
                Text(
                    text = "Set Area in India",
                    fontWeight = FontWeight.Bold,
                    color = colors.inkPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter your Indian city, locality, or 6-digit PIN code (e.g., Indiranagar Bengaluru, Bandra Mumbai, or 110001).",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                    OutlinedTextField(
                        value = locationInput,
                        onValueChange = {
                            locationInput = it
                            dialogValidationError = null
                        },
                        label = { Text("City, locality, or 6-digit PIN") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manual_location_input")
                    )
                    if (dialogValidationError != null) {
                        Text(
                            text = dialogValidationError!!,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.danger
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (viewModel.setManualLocation(locationInput)) {
                            showEditLocationDialog = false
                        } else {
                            dialogValidationError = "Enter a valid Indian city/locality or 6-digit PIN code."
                        }
                    },
                    shape = RoundedCornerShape(MedZRadii.chip),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.tabActiveBg,
                        contentColor = colors.tabActiveIcon
                    ),
                    modifier = Modifier.testTag("save_manual_location_button")
                ) {
                    Text("Search Area", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditLocationDialog = false }) {
                    Text("Cancel", color = colors.inkSecondary)
                }
            }
        )
    }

    // Medicine Detail Bottom Sheet
    val selectedMedicine = state.selectedMedicine
    if (selectedMedicine != null) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.selectMedicine(null) },
            containerColor = colors.cardSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedMedicine.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.inkPrimary
                        )
                        Text(
                            text = "${selectedMedicine.genericName} • ${selectedMedicine.strength}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkSecondary
                        )
                    }
                    SourceBadge(
                        label = selectedMedicine.priceEstimate,
                        containerColor = colors.bentoMint,
                        contentColor = colors.inkPrimary
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = DiscoveryRepository.INDIA_MED_PRICE_DISCLAIMER,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkMuted
                )

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = selectedMedicine.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkPrimary,
                    lineHeight = 20.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Therapeutic Uses",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.inkPrimary
                )
                Text(
                    text = selectedMedicine.uses.joinToString(", "),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Typical Guidance",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.inkPrimary
                )
                Text(
                    text = selectedMedicine.dosageInfo,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary
                )
                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.bentoSky.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Med Z AI Clinical Overview",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.inkPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        if (state.isAiLoading) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = colors.accent,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Loading safety & interaction notes...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkSecondary
                                )
                            }
                        } else if (!state.aiInsightError.isNullOrBlank()) {
                            Text(
                                text = state.aiInsightError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.danger,
                                lineHeight = 19.sp
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            TextButton(
                                onClick = { viewModel.retryAiMedicineInsight() },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text("Retry AI Overview", fontWeight = FontWeight.Bold, color = colors.accent)
                            }
                        } else {
                            Text(
                                text = state.aiInsightText ?: "Tap below to ask Med Z about ${selectedMedicine.name}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkPrimary,
                                lineHeight = 19.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = {
                        val name = selectedMedicine.name
                        viewModel.selectMedicine(null)
                        onAskAboutItem("Tell me more about $name: precautions and interactions")
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(MedZRadii.chip),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.tabActiveBg,
                        contentColor = colors.tabActiveIcon
                    )
                ) {
                    Icon(imageVector = Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Consult Med Z About This Medicine", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // Lab Test Detail Bottom Sheet
    val selectedLab = state.selectedLabTest
    if (selectedLab != null) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.selectLabTest(null) },
            containerColor = colors.cardSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedLab.testName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.inkPrimary
                        )
                        Text(
                            text = "${selectedLab.category} • Turnaround: ${selectedLab.turnaroundTime}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = colors.inkSecondary
                        )
                    }
                    SourceBadge(
                        label = selectedLab.priceEstimate,
                        containerColor = colors.bentoMint,
                        contentColor = colors.inkPrimary
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = DiscoveryRepository.INDIA_PRICE_DISCLAIMER,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkMuted
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(text = selectedLab.description, style = MaterialTheme.typography.bodyMedium, color = colors.inkPrimary)
                Spacer(modifier = Modifier.height(12.dp))
                Text("Preparation", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
                Text(
                    text = if (selectedLab.fastingHours > 0) "${selectedLab.fastingHours} hours fasting advised before sample collection." else "No fasting required.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.statusCaution,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text("Reference Ranges", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
                Text(
                    text = selectedLab.normalRange,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = colors.inkSecondary
                )

                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = {
                        val name = selectedLab.testName
                        viewModel.selectLabTest(null)
                        onAskAboutItem("What does $name test for and how should I prepare?")
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(MedZRadii.chip),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.tabActiveBg,
                        contentColor = colors.tabActiveIcon
                    )
                ) {
                    Icon(imageVector = Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Ask Med Z About This Test", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun DiscoveryStickyHeader(
    activeTab: DiscoveryTab,
    locationLabel: String?,
    locationLat: Double?,
    isLocationManual: Boolean,
    isDetectingLocation: Boolean,
    locationError: String?,
    bookingLabTests: List<String>,
    onBack: (() -> Unit)?,
    onSelectTab: (DiscoveryTab) -> Unit,
    onDetectLocation: () -> Unit,
    onEditLocation: () -> Unit,
    onClearBookingTests: () -> Unit
) {
    val colors = MedZTheme.colors
    val isCareFinder = activeTab == DiscoveryTab.LABS || activeTab == DiscoveryTab.DOCTORS

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colors.cardGlass,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(top = 10.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Row 1: Title + Mode Switcher Pill (Nearby Care vs INR Reference Guides)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (onBack != null) {
                    RoundIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Go back",
                        onClick = onBack,
                        size = 42.dp,
                        modifier = Modifier.testTag("discovery_back_button")
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isCareFinder) "Labs & Doctors" else "INR Care Guides",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isCareFinder) "India Care Finder" else "Tests & medicines reference",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkSecondary
                    )
                }
                Surface(
                    shape = RoundedCornerShape(MedZRadii.chip),
                    color = colors.iconButtonBg,
                    border = BorderStroke(0.75.dp, colors.divider),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(MedZRadii.chip))
                        .clickable(role = Role.Button) {
                            onSelectTab(if (isCareFinder) DiscoveryTab.LAB_TESTS else DiscoveryTab.LABS)
                        }
                        .testTag(
                            if (isCareFinder) "discovery_tab_lab_tests" else "discovery_tab_labs"
                        )
                ) {
                    Text(
                        text = if (isCareFinder) "INR Guides" else "Nearby Care",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.accent,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            // Compact iOS Location Bar inside sticky header when in Care Finder mode
            if (isCareFinder) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.cardSurface)
                            .border(0.75.dp, colors.divider, RoundedCornerShape(16.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("care_location_bar"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LocationOn,
                                contentDescription = "Selected area",
                                tint = colors.accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when {
                                        isDetectingLocation -> "Detecting location..."
                                        !locationLabel.isNullOrBlank() -> locationLabel
                                        else -> "Set Indian City / PIN"
                                    },
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = colors.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = when {
                                        isLocationManual -> "Saved PIN / City"
                                        locationLat != null -> "Detected GPS area"
                                        else -> "Tap Detect or Edit"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.inkMuted,
                                    maxLines = 1
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(MedZRadii.chip),
                                color = colors.tabActiveBg,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(MedZRadii.chip))
                                    .clickable(enabled = !isDetectingLocation, role = Role.Button) {
                                        onDetectLocation()
                                    }
                                    .testTag("detect_location_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (isDetectingLocation) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(13.dp),
                                            color = colors.tabActiveIcon,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Outlined.MyLocation,
                                            contentDescription = "Detect location",
                                            tint = colors.tabActiveIcon,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Detect",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.tabActiveIcon
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(MedZRadii.chip),
                                color = colors.iconButtonBg,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(MedZRadii.chip))
                                    .clickable(role = Role.Button) { onEditLocation() }
                                    .testTag("edit_location_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.EditLocationAlt,
                                        contentDescription = "Edit City or PIN",
                                        tint = colors.inkPrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Edit",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.inkPrimary
                                    )
                                }
                            }
                        }
                    }

                    if (!locationError.isNullOrBlank()) {
                        Text(
                            text = locationError,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.danger
                        )
                    }
                }
            }

            // GPU-Sliding Segmented Switcher
            if (isCareFinder) {
                MedZSegmentedControl(
                    options = listOf("Labs", "Doctors"),
                    selectedIndex = if (activeTab == DiscoveryTab.LABS) 0 else 1,
                    onSelect = { idx ->
                        onSelectTab(if (idx == 0) DiscoveryTab.LABS else DiscoveryTab.DOCTORS)
                    }
                )
            } else {
                MedZSegmentedControl(
                    options = listOf("Lab Tests", "Medicines"),
                    selectedIndex = if (activeTab == DiscoveryTab.LAB_TESTS) 0 else 1,
                    onSelect = { idx ->
                        onSelectTab(if (idx == 0) DiscoveryTab.LAB_TESTS else DiscoveryTab.MEDICINES)
                    }
                )
            }

            // Dismissible "Booking for: ..." Context Banner pinned right below switcher
            if (activeTab == DiscoveryTab.LABS && bookingLabTests.isNotEmpty()) {
                val testSummary = bookingLabTests.joinToString(", ")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.bentoMint)
                        .border(0.75.dp, colors.divider.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("labs_booking_context_banner"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Biotech,
                            contentDescription = null,
                            tint = colors.inkPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Booking for: $testSummary",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.inkPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    RoundIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Clear lab test filter",
                        onClick = onClearBookingTests,
                        containerColor = colors.cardSurface,
                        size = 32.dp,
                        modifier = Modifier.testTag("clear_labs_booking_context")
                    )
                }
            }
        }
    }
    HorizontalDivider(thickness = 0.75.dp, color = colors.divider.copy(alpha = 0.7f))
}

@Composable
private fun DoctorSpecialtyStrip(
    selectedSpecialty: String,
    onSelectSpecialty: (String) -> Unit
) {
    val colors = MedZTheme.colors
    val rowState = rememberLazyListState()
    val snapFling = rememberSnapFlingBehavior(lazyListState = rowState)

    LazyRow(
        state = rowState,
        flingBehavior = snapFling,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(IndianDoctorSpecialties, key = { it }) { spec ->
            val selected = selectedSpecialty == spec
            Surface(
                shape = RoundedCornerShape(MedZRadii.chip),
                color = if (selected) colors.bentoButter else colors.cardSurface,
                border = BorderStroke(
                    width = 0.75.dp,
                    color = if (selected) Color.Transparent else colors.divider
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(MedZRadii.chip))
                    .clickable(role = Role.Tab) { onSelectSpecialty(spec) }
                    .testTag("specialty_chip_${spec.lowercase().replace(" ", "_")}")
            ) {
                Text(
                    text = spec,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = colors.inkPrimary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@Composable
private fun CatalogSearchBar(
    initialQuery: String,
    placeholder: String,
    onQueryChange: (String) -> Unit
) {
    val colors = MedZTheme.colors
    var localQuery by remember { mutableStateOf(initialQuery) }
    LaunchedEffect(initialQuery) {
        if (initialQuery.isEmpty() && localQuery.isNotEmpty()) {
            localQuery = ""
        }
    }

    val searchBg = Color(0xFFE5E5EA)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(searchBg)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.Search,
            contentDescription = "Search",
            tint = colors.inkMuted,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (localQuery.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = localQuery,
                onValueChange = { updated ->
                    localQuery = updated
                    onQueryChange(updated)
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.inkPrimary),
                cursorBrush = SolidColor(colors.accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("discovery_search_input")
            )
        }
        if (localQuery.isNotEmpty()) {
            RoundIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = "Clear search",
                onClick = {
                    localQuery = ""
                    onQueryChange("")
                },
                containerColor = Color.Transparent,
                size = 32.dp
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NearbyCarePlaceCard(
    place: NearbyCarePlace,
    onDirections: () -> Unit,
    onBookAppointment: () -> Unit
) {
    val colors = MedZTheme.colors
    val isLab = remember(place.categoryOrSpecialty) {
        place.categoryOrSpecialty.contains("lab", ignoreCase = true) ||
            place.categoryOrSpecialty.contains("diagnostic", ignoreCase = true) ||
            place.categoryOrSpecialty.contains("pathology", ignoreCase = true)
    }

    MedZCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("nearby_place_card_${place.id}"),
        containerColor = colors.cardSurface,
        cornerRadius = DiscoveryCardCorner
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(if (isLab) colors.bentoMint else colors.bentoButter),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isLab) Icons.Outlined.Biotech else Icons.Outlined.MedicalServices,
                            contentDescription = place.categoryOrSpecialty,
                            tint = colors.inkPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = place.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.inkPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = place.categoryOrSpecialty,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accent,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (place.rating != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(MedZRadii.chip))
                            .background(colors.bentoButter.copy(alpha = 0.85f))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Star,
                            contentDescription = "Rating",
                            tint = colors.accent,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = String.format(Locale.US, "%.1f", place.rating) +
                                (place.reviewCount?.let { " ($it)" } ?: ""),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = colors.inkPrimary
                        )
                    }
                }
            }

            if (!place.address.isNullOrBlank()) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        imageVector = Icons.Outlined.LocationOn,
                        contentDescription = null,
                        tint = colors.inkMuted,
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = place.address,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            val hasBadges = place.isNablAccredited == true ||
                place.homeCollectionAvailable == true ||
                !place.openStatus.isNullOrBlank() ||
                !place.hours.isNullOrBlank() ||
                place.distanceKm != null

            if (hasBadges) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (place.isNablAccredited == true) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(MedZRadii.chip))
                                .background(colors.statusGood.copy(alpha = 0.16f))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Verified,
                                contentDescription = null,
                                tint = colors.statusGood,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "NABL Accredited",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.statusGood
                            )
                        }
                    }
                    if (place.homeCollectionAvailable == true) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(MedZRadii.chip))
                                .background(colors.bentoSky.copy(alpha = 0.7f))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Home,
                                contentDescription = null,
                                tint = colors.inkPrimary,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Home Collection",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.inkPrimary
                            )
                        }
                    }
                    if (place.distanceKm != null) {
                        SourceBadge(
                            label = String.format(Locale.US, "%.1f km", place.distanceKm),
                            containerColor = colors.iconButtonBg,
                            contentColor = colors.inkSecondary
                        )
                    }
                    val timingText = listOfNotNull(place.openStatus, place.hours).joinToString(" • ")
                    if (timingText.isNotBlank()) {
                        SourceBadge(
                            label = timingText.take(40),
                            containerColor = colors.iconButtonBg,
                            contentColor = colors.inkSecondary
                        )
                    }
                }
            }

            // Balanced bottom actions: secondary soft Directions pill + primary accent Book Appointment pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onDirections,
                    shape = RoundedCornerShape(MedZRadii.chip),
                    border = BorderStroke(0.75.dp, colors.divider),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = colors.iconButtonBg.copy(alpha = 0.7f),
                        contentColor = colors.inkPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("place_directions_${place.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Directions,
                        contentDescription = null,
                        tint = colors.inkPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Directions",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.inkPrimary,
                        maxLines = 1
                    )
                }

                Button(
                    onClick = onBookAppointment,
                    shape = RoundedCornerShape(MedZRadii.chip),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.onAccent
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1.25f)
                        .height(48.dp)
                        .testTag("place_book_${place.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarToday,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Book Appointment",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun MedicineCard(medicine: Medicine, onClick: () -> Unit) {
    val colors = MedZTheme.colors
    MedZCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("med_card_${medicine.id}"),
        containerColor = colors.cardSurface,
        cornerRadius = DiscoveryCardCorner,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(colors.bentoButter),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Medication, contentDescription = null, tint = colors.inkPrimary, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = medicine.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.inkPrimary
                )
                Text(
                    text = "${medicine.genericName} (${medicine.strength})",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${medicine.category} • ${medicine.form}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.accent,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            SourceBadge(
                label = medicine.priceEstimate,
                containerColor = colors.iconButtonBg,
                contentColor = colors.inkPrimary
            )
        }
    }
}

@Composable
fun LabTestCard(test: LabTest, onClick: () -> Unit) {
    val colors = MedZTheme.colors
    MedZCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("lab_card_${test.id}"),
        containerColor = colors.cardSurface,
        cornerRadius = DiscoveryCardCorner,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(colors.bentoMint),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Biotech, contentDescription = null, tint = colors.inkPrimary, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = test.testName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.inkPrimary
                )
                Text(
                    text = "${test.sampleType} • ${test.turnaroundTime}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = colors.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (test.fastingHours > 0) {
                    Text(
                        text = "Requires ${test.fastingHours} hrs fasting",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = colors.statusCaution,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            SourceBadge(
                label = test.priceEstimate,
                containerColor = colors.bentoMint.copy(alpha = 0.7f),
                contentColor = colors.inkPrimary
            )
        }
    }
}

@Composable
fun EmptyDiscoveryCard(message: String) {
    val colors = MedZTheme.colors
    MedZCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = colors.cardSurface,
        cornerRadius = DiscoveryCardCorner
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(imageVector = Icons.Outlined.Info, contentDescription = null, tint = colors.inkMuted)
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = message, style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary)
        }
    }
}
