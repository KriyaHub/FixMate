package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WorkHistory
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.CatalogItem
import com.example.data.PortfolioItem
import com.example.data.ServiceProvider
import com.example.data.UserProfile
import com.example.data.formatDistance
import com.example.ui.components.AvailabilityBadge
import com.example.ui.components.ProviderAvatar
import com.example.ui.components.ProviderCatalogPreview
import com.example.ui.components.ProviderPortfolioPreview
import com.example.ui.components.TradeIconChip
import com.example.viewmodel.ProviderListItem
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProviderDetailSheet(
    item: ProviderListItem,
    portfolioItems: List<PortfolioItem>,
    catalogItems: List<CatalogItem>,
    isOwnListing: Boolean,
    userProfile: UserProfile?,
    fallbackCustomerName: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onEditOwnProfile: () -> Unit,
    onSendRequest: (
        provider: ServiceProvider,
        selectedTrade: com.example.data.TradeCategory,
        customerName: String,
        customerPhone: String,
        title: String,
        description: String,
        address: String,
        preferredDate: String,
        preferredTime: String,
        estimatedBudget: Double,
    ) -> Unit,
) {
    val provider = item.provider
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showRequestForm by remember { mutableStateOf(false) }

    // Precomputed date quick-pick options
    val dateOptions = remember {
        val fmt = SimpleDateFormat("MMM d, yyyy", Locale.US)
        val cal = Calendar.getInstance()
        listOf("Today (${fmt.format(cal.time)})").plus(
            listOf(1, 2, 3).map { offset ->
                val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, offset) }
                if (offset == 1) "Tomorrow (${fmt.format(c.time)})" else fmt.format(c.time)
            }
        )
    }
    val timeSlots = remember {
        listOf("8:00 AM - 10:00 AM", "10:00 AM - 12:00 PM", "1:00 PM - 4:00 PM", "4:00 PM - 7:00 PM")
    }

    val offeredTrades = remember(provider) { provider.serviceTrades }
    var selectedTrade by remember(provider) { mutableStateOf(offeredTrades.first()) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var address by remember(userProfile) { mutableStateOf(userProfile?.address.orEmpty()) }
    var phone by remember(userProfile) { mutableStateOf(userProfile?.phone.orEmpty()) }
    var selectedDate by remember { mutableStateOf(dateOptions.first()) }
    var selectedTime by remember { mutableStateOf(timeSlots[1]) }
    var budgetText by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
        ) {
            // Provider Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ProviderAvatar(
                    name = provider.businessName,
                    photoUrl = provider.photoUrl,
                    trade = provider.tradeCategory,
                    size = 68.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = provider.businessName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = provider.ownerName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        offeredTrades.forEach { trade ->
                            TradeIconChip(trade = trade)
                        }
                        AvailabilityBadge(available = provider.available)
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // Key Stats Strip
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp, horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    StatCell(
                        value = offeredTrades.size.toString(),
                        label = if (offeredTrades.size == 1) "Service" else "Services"
                    )
                    StatCell(
                        value = "${provider.experienceYears} yrs",
                        label = "Experience"
                    )
                    StatCell(
                        value = provider.completedJobs.toString(),
                        label = "Completed"
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            ) {
                Text(
                    text = "Pricing depends on the nature of work and time required.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }

            Spacer(Modifier.height(18.dp))

            if (!showRequestForm) {
                Text(
                    text = "About",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = provider.bio,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(Modifier.height(16.dp))

                InfoLine(
                    icon = Icons.Outlined.LocationOn,
                    text = buildString {
                        append(provider.serviceArea)
                        append(" • ")
                        append(provider.city)
                        formatDistance(item.distanceKm)?.let { append(" ($it)") }
                    }
                )
                Spacer(Modifier.height(8.dp))
                InfoLine(
                    icon = Icons.Outlined.AccessTime,
                    text = "Typical reply: ${provider.responseTime}"
                )
                Spacer(Modifier.height(8.dp))
                InfoLine(
                    icon = Icons.Outlined.VerifiedUser,
                    text = "Direct phone is shared once your request is accepted"
                )

                if (provider.skills.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Specialties",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        provider.skills.forEach { skill ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = skill,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }

                if (portfolioItems.isNotEmpty()) {
                    Spacer(Modifier.height(20.dp))
                    ProviderPortfolioPreview(items = portfolioItems)
                }

                if (catalogItems.isNotEmpty()) {
                    Spacer(Modifier.height(20.dp))
                    ProviderCatalogPreview(
                        items = catalogItems,
                        canRequest = !isOwnListing,
                        onRequestCatalogItem = { catalogItem ->
                            title = catalogItem.name.take(100)
                            if (offeredTrades.contains(catalogItem.tradeCategory)) {
                                selectedTrade = catalogItem.tradeCategory
                            }
                            showRequestForm = true
                        },
                    )
                }

                Spacer(Modifier.height(24.dp))

                if (isOwnListing) {
                    Button(
                        onClick = onEditOwnProfile,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("detail_edit_own_listing_button"),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Edit My Service Listing")
                    }
                } else {
                    Button(
                        onClick = { showRequestForm = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("detail_request_job_button"),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Icon(Icons.Outlined.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Request Job")
                    }
                }
            } else {
                // Job Request Booking Form
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(16.dp))

                Text(
                    text = "Describe your job",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${provider.businessName} can accept or decline your request.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(Modifier.height(14.dp))

                if (offeredTrades.size > 1) {
                    Text("Which service do you need?", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        offeredTrades.forEach { trade ->
                            FilterChip(
                                selected = selectedTrade == trade,
                                onClick = { selectedTrade = trade },
                                label = { Text(trade.label) },
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(100); formError = null },
                    label = { Text("Job title *") },
                    placeholder = { Text("e.g., Fix loose wooden door hinge") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("job_title_input"),
                )

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(600); formError = null },
                    label = { Text("Job details * (min 10 chars)") },
                    placeholder = { Text("Explain what needs to be fixed, materials available, or urgency…") },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("job_description_input"),
                )

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it.take(200); formError = null },
                    label = { Text("Service address *") },
                    placeholder = { Text("Street, apt/house no., neighborhood") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("job_address_input"),
                )

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it.take(30); formError = null },
                        label = { Text("Phone (optional)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("job_phone_input"),
                    )
                    OutlinedTextField(
                        value = budgetText,
                        onValueChange = { budgetText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(8) },
                        label = { Text("Budget (optional)") },
                        placeholder = { Text("By work") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("job_budget_input"),
                    )
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarToday,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text("Preferred date", style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    dateOptions.forEach { dateLabel ->
                        FilterChip(
                            selected = selectedDate == dateLabel,
                            onClick = { selectedDate = dateLabel },
                            label = { Text(dateLabel.substringBefore(" (")) },
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WorkHistory,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text("Preferred arrival window", style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    timeSlots.forEach { slot ->
                        FilterChip(
                            selected = selectedTime == slot,
                            onClick = { selectedTime = slot },
                            label = { Text(slot) },
                        )
                    }
                }

                AnimatedVisibility(visible = formError != null) {
                    Text(
                        text = formError ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }

                Spacer(Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = { showRequestForm = false },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text("Back")
                    }
                    Button(
                        onClick = {
                            val budget = budgetText.toDoubleOrNull() ?: 0.0
                            when {
                                title.trim().length < 3 -> formError = "Enter a job title (at least 3 characters)."
                                description.trim().length < 10 -> formError = "Add more details (at least 10 characters)."
                                address.trim().length < 5 -> formError = "Enter your full service address."
                                budget < 0 || budget > 100000 -> formError = "Enter a valid budget amount."
                                else -> {
                                    onSendRequest(
                                        provider,
                                        selectedTrade,
                                        userProfile?.displayName?.ifBlank { fallbackCustomerName } ?: fallbackCustomerName,
                                        phone,
                                        title,
                                        description,
                                        address,
                                        selectedDate,
                                        selectedTime,
                                        budget
                                    )
                                }
                            }
                        },
                        enabled = !isSubmitting,
                        modifier = Modifier
                            .weight(1.5f)
                            .height(50.dp)
                            .testTag("submit_job_request_button"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(Icons.Outlined.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Send Request")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCell(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun InfoLine(icon: ImageVector, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
