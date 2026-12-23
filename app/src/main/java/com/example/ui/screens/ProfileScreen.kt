package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CatalogItem
import com.example.data.LocationHelper
import com.example.data.PortfolioItem
import com.example.data.ServiceProvider
import com.example.data.TradeCategory
import com.example.data.UserLocation
import com.example.data.UserProfile
import com.example.ui.components.AvailabilityBadge
import com.example.ui.components.CatalogManagementCard
import com.example.ui.components.PortfolioManagementCard
import com.example.ui.components.ProviderAvatar
import com.example.ui.components.icon
import com.example.ui.theme.LocalFixMateColors
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    userDisplayName: String,
    userEmail: String,
    userPhotoUrl: String,
    userProfile: UserProfile?,
    providerProfile: ServiceProvider?,
    portfolioItems: List<PortfolioItem>,
    catalogItems: List<CatalogItem>,
    userLocation: UserLocation?,
    isMutating: Boolean,
    onRequestLocation: () -> Unit,
    onSaveContact: (name: String, phone: String, address: String, city: String) -> Unit,
    onSaveProvider: (
        businessName: String,
        ownerName: String,
        trades: List<TradeCategory>,
        bio: String,
        experienceYears: Long,
        city: String,
        serviceArea: String,
        skills: List<String>,
        responseTime: String,
        available: Boolean,
        latitude: Double?,
        longitude: Double?,
        businessPhone: String,
        photoUrl: String,
        onComplete: (Boolean) -> Unit,
    ) -> Unit,
    onToggleAvailability: (Boolean) -> Unit,
    onSavePortfolio: (
        existingId: String?,
        title: String,
        trade: TradeCategory,
        description: String,
        completedDate: String,
        duration: String,
        location: String,
        photoData: List<String>,
        onComplete: (Boolean) -> Unit,
    ) -> Unit,
    onDeletePortfolio: (String) -> Unit,
    onSaveCatalog: (
        existingId: String?,
        name: String,
        trade: TradeCategory,
        description: String,
        estimatedDuration: String,
        priceNote: String,
        photoData: String,
        onComplete: (Boolean) -> Unit,
    ) -> Unit,
    onDeleteCatalog: (String) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val ext = LocalFixMateColors.current

    // Personal contact form state
    var contactName by remember(userProfile, userDisplayName) {
        mutableStateOf(userProfile?.displayName?.ifBlank { userDisplayName } ?: userDisplayName)
    }
    var contactPhone by remember(userProfile) { mutableStateOf(userProfile?.phone.orEmpty()) }
    var contactAddress by remember(userProfile) { mutableStateOf(userProfile?.address.orEmpty()) }
    var contactCity by remember(userProfile) { mutableStateOf(userProfile?.city.orEmpty()) }
    var showContactEditor by remember { mutableStateOf(false) }

    // Service Provider form state
    var showProviderForm by remember { mutableStateOf(false) }
    var businessName by remember(providerProfile) { mutableStateOf(providerProfile?.businessName.orEmpty()) }
    var ownerName by remember(providerProfile, contactName) {
        mutableStateOf(providerProfile?.ownerName?.ifBlank { contactName } ?: contactName)
    }
    var selectedTrades by remember(providerProfile) {
        mutableStateOf(
            providerProfile?.serviceTrades?.toSet() ?: setOf(TradeCategory.CARPENTER)
        )
    }
    var bio by remember(providerProfile) { mutableStateOf(providerProfile?.bio.orEmpty()) }
    var experienceText by remember(providerProfile) {
        mutableStateOf(providerProfile?.experienceYears?.toString() ?: "2")
    }
    var city by remember(providerProfile, contactCity) {
        mutableStateOf(providerProfile?.city?.ifBlank { contactCity } ?: contactCity)
    }
    var serviceArea by remember(providerProfile) { mutableStateOf(providerProfile?.serviceArea.orEmpty()) }
    var responseTime by remember(providerProfile) {
        mutableStateOf(providerProfile?.responseTime?.ifBlank { "Within 30 min" } ?: "Within 30 min")
    }
    var available by remember(providerProfile) { mutableStateOf(providerProfile?.available ?: true) }
    var skills by remember(providerProfile) { mutableStateOf(providerProfile?.skills ?: emptyList()) }
    var skillDraft by remember { mutableStateOf("") }
    var pinnedLat by remember(providerProfile) { mutableStateOf(providerProfile?.latitude) }
    var pinnedLng by remember(providerProfile) { mutableStateOf(providerProfile?.longitude) }
    var businessPhone by remember(providerProfile, contactPhone) {
        mutableStateOf(providerProfile?.businessPhone?.ifBlank { contactPhone } ?: contactPhone)
    }
    var providerError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(userLocation) {
        if (userLocation != null && (pinnedLat == null || pinnedLng == null)) {
            pinnedLat = userLocation.latitude
            pinnedLng = userLocation.longitude
        }
    }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) onRequestLocation()
    }

    val responseTimeOptions = remember {
        listOf("Within 15 min", "Within 30 min", "Within 1 hour", "Same day")
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Screen Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Profile",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                TextButton(
                    onClick = onSignOut,
                    modifier = Modifier.testTag("sign_out_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_sign_out))
                }
            }
        }

        // Account Summary Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                ),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ProviderAvatar(
                            name = contactName.ifBlank { userDisplayName },
                            photoUrl = userPhotoUrl,
                            trade = providerProfile?.tradeCategory ?: TradeCategory.HANDYMAN,
                            size = 56.dp,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = contactName.ifBlank { userDisplayName },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = userEmail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { showContactEditor = !showContactEditor }) {
                            Text(if (showContactEditor) "Close" else "Edit")
                        }
                    }

                    AnimatedVisibility(visible = showContactEditor) {
                        Column(
                            modifier = Modifier.padding(top = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedTextField(
                                value = contactName,
                                onValueChange = { contactName = it.take(80) },
                                label = { Text("Display name") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = contactPhone,
                                onValueChange = { contactPhone = it.take(30) },
                                label = { Text("Phone number (private)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = contactAddress,
                                onValueChange = { contactAddress = it.take(200) },
                                label = { Text("Default service address") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = contactCity,
                                onValueChange = { contactCity = it.take(80) },
                                label = { Text("City / neighborhood") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Button(
                                onClick = {
                                    onSaveContact(contactName, contactPhone, contactAddress, contactCity)
                                    showContactEditor = false
                                },
                                enabled = !isMutating && contactName.isNotBlank(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Save Contact Info")
                            }
                        }
                    }
                }
            }
        }

        // Service Provider Listing Card (Live Availability Switch + Edit / Create CTA)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                ),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                modifier = Modifier.size(42.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Storefront,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "Service Provider Profile",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = if (providerProfile != null) {
                                        val tradeLabels = providerProfile.serviceTrades.joinToString(", ") { it.label }
                                        "${providerProfile.businessName} • $tradeLabels"
                                    } else {
                                        "Earn by offering carpentry, plumbing, or repairs"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    if (providerProfile != null) {
                        Spacer(Modifier.height(14.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = if (providerProfile.available) {
                                ext.statusAvailableContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    AvailabilityBadge(available = providerProfile.available)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = if (providerProfile.available) {
                                            "Visible in nearby searches"
                                        } else {
                                            "Hidden from search right now"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                Switch(
                                    checked = providerProfile.available,
                                    onCheckedChange = onToggleAvailability,
                                    enabled = !isMutating,
                                    modifier = Modifier.testTag("availability_switch"),
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    Button(
                        onClick = { showProviderForm = !showProviderForm },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("toggle_provider_form_button"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text(
                            when {
                                showProviderForm -> "Hide Provider Form"
                                providerProfile == null -> "Create Provider Profile"
                                else -> "Edit Provider Details"
                            }
                        )
                    }

                    AnimatedVisibility(visible = showProviderForm) {
                        Column(
                            modifier = Modifier.padding(top = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Services you offer * (select one or more)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${selectedTrades.size} selected",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                TradeCategory.entries.forEach { trade ->
                                    val isSelected = selectedTrades.contains(trade)
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            providerError = null
                                            selectedTrades = if (isSelected) {
                                                selectedTrades - trade
                                            } else {
                                                selectedTrades + trade
                                            }
                                        },
                                        label = { Text(trade.label) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = trade.icon(),
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                                        ),
                                        modifier = Modifier.testTag("provider_trade_${trade.key}"),
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = businessName,
                                onValueChange = { businessName = it.take(80); providerError = null },
                                label = { Text("Business / service name *") },
                                placeholder = { Text("e.g., Oak & Chisel Carpentry") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("provider_business_input"),
                            )

                            OutlinedTextField(
                                value = ownerName,
                                onValueChange = { ownerName = it.take(80); providerError = null },
                                label = { Text("Your name *") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )

                            OutlinedTextField(
                                value = businessPhone,
                                onValueChange = { businessPhone = it.take(30); providerError = null },
                                label = { Text("Mobile / WhatsApp number (for job alerts)") },
                                placeholder = { Text("e.g., +91 98765 43210") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("provider_phone_input"),
                            )

                            OutlinedTextField(
                                value = bio,
                                onValueChange = { bio = it.take(400); providerError = null },
                                label = { Text("About your services * (min 10 chars)") },
                                placeholder = { Text("Describe your experience, tools, and types of jobs you take.") },
                                minLines = 3,
                                maxLines = 5,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("provider_bio_input"),
                            )

                            OutlinedTextField(
                                value = experienceText,
                                onValueChange = { experienceText = it.filter { ch -> ch.isDigit() }.take(2) },
                                label = { Text("Years of experience *") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("provider_exp_input"),
                            )

                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            ) {
                                Text(
                                    text = "Pricing depends on the nature of work and time required. Discuss and agree directly once you accept a request.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                )
                            }

                            OutlinedTextField(
                                value = city,
                                onValueChange = { city = it.take(80); providerError = null },
                                label = { Text("City *") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("provider_city_input"),
                            )

                            OutlinedTextField(
                                value = serviceArea,
                                onValueChange = { serviceArea = it.take(120); providerError = null },
                                label = { Text("Service area / neighborhoods *") },
                                placeholder = { Text("e.g., Downtown, Oakwood & Eastside") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("provider_area_input"),
                            )

                            // Pin approximate GPS for nearby distance sorting
                            OutlinedButton(
                                onClick = {
                                    if (LocationHelper.hasLocationPermission(context)) {
                                        onRequestLocation()
                                    } else {
                                        locationLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION
                                            )
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Outlined.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (pinnedLat != null && pinnedLng != null) {
                                        String.format(Locale.US, "Area pinned (%.2f, %.2f)", pinnedLat, pinnedLng)
                                    } else {
                                        "Pin current GPS area (optional)"
                                    }
                                )
                            }

                            // Skills tags editor
                            Text("Specialty skills (up to 10)", style = MaterialTheme.typography.labelLarge)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedTextField(
                                    value = skillDraft,
                                    onValueChange = { skillDraft = it.take(40) },
                                    placeholder = { Text("e.g., Door hinges") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f),
                                )
                                Button(
                                    onClick = {
                                        val clean = skillDraft.trim()
                                        if (clean.isNotBlank() && skills.size < 10 && clean !in skills) {
                                            skills = skills + clean
                                            skillDraft = ""
                                        }
                                    },
                                    modifier = Modifier.height(52.dp),
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = "Add skill")
                                }
                            }
                            if (skills.isNotEmpty()) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    skills.forEach { tag ->
                                        InputChip(
                                            selected = false,
                                            onClick = { skills = skills - tag },
                                            label = { Text(tag) },
                                            trailingIcon = {
                                                Icon(
                                                    Icons.Outlined.Close,
                                                    contentDescription = "Remove $tag",
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            },
                                        )
                                    }
                                }
                            }

                            // Response time quick selection
                            Text("Typical response time", style = MaterialTheme.typography.labelLarge)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                responseTimeOptions.forEach { opt ->
                                    FilterChip(
                                        selected = responseTime == opt,
                                        onClick = { responseTime = opt },
                                        label = { Text(opt) },
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Show as available right away",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                                Switch(
                                    checked = available,
                                    onCheckedChange = { available = it },
                                )
                            }

                            AnimatedVisibility(visible = providerError != null) {
                                Text(
                                    text = providerError ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }

                            Button(
                                onClick = {
                                    val exp = experienceText.toLongOrNull() ?: 0L
                                    when {
                                        selectedTrades.isEmpty() -> providerError = "Select at least one service you offer."
                                        businessName.trim().length < 2 -> providerError = "Enter a business or service name."
                                        ownerName.trim().isBlank() -> providerError = "Enter your name."
                                        bio.trim().length < 10 -> providerError = "Write at least 10 characters about your work."
                                        exp < 0L || exp > 60L -> providerError = "Experience must be between 0 and 60 years."
                                        city.trim().length < 2 -> providerError = "Enter your city."
                                        serviceArea.trim().length < 2 -> providerError = "Enter your service area."
                                        else -> {
                                            providerError = null
                                            onSaveProvider(
                                                businessName,
                                                ownerName,
                                                selectedTrades.toList(),
                                                bio,
                                                exp,
                                                city,
                                                serviceArea,
                                                skills,
                                                responseTime,
                                                available,
                                                pinnedLat,
                                                pinnedLng,
                                                businessPhone,
                                                userPhotoUrl,
                                                { success ->
                                                    if (success) showProviderForm = false
                                                },
                                            )
                                        }
                                    }
                                },
                                enabled = !isMutating,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("save_provider_profile_button"),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                if (isMutating) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (providerProfile == null) "Publish Service Profile" else "Update Service Profile")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Previous Jobs & Photos Management Card
        item {
            PortfolioManagementCard(
                items = portfolioItems,
                availableTrades = selectedTrades.toList(),
                isMutating = isMutating,
                onSave = onSavePortfolio,
                onDelete = onDeletePortfolio,
            )
        }

        // Service Catalog Management Card
        item {
            CatalogManagementCard(
                items = catalogItems,
                availableTrades = selectedTrades.toList(),
                isMutating = isMutating,
                onSave = onSaveCatalog,
                onDelete = onDeleteCatalog,
            )
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}
