package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.Textsms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.JobRequest
import com.example.data.JobStatus
import com.example.data.ServiceProvider
import com.example.data.UiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.JobStatusPill
import com.example.ui.components.TradeIconChip
import com.example.ui.theme.LocalFixMateColors
import com.example.util.MessagingHelper
import java.util.Locale

private data class RespondDialogTarget(
    val job: JobRequest,
    val accept: Boolean,
)

private data class NotifyDialogTarget(
    val job: JobRequest,
    val accepted: Boolean,
    val note: String,
)

@Composable
fun JobsScreen(
    mySentJobsState: UiState<List<JobRequest>>,
    incomingJobsState: UiState<List<JobRequest>>,
    myProviderProfile: ServiceProvider?,
    pendingIncomingCount: Int,
    isMutating: Boolean,
    onRespondToJob: (jobId: String, accept: Boolean, note: String) -> Unit,
    onCompleteJob: (jobId: String, asProvider: Boolean) -> Unit,
    onCancelJob: (jobId: String) -> Unit,
    onDeleteJob: (jobId: String) -> Unit,
    onGoToDiscover: () -> Unit,
    onGoToProfile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = My Requests, 1 = Incoming Jobs
    var respondTarget by remember { mutableStateOf<RespondDialogTarget?>(null) }
    var notifyTarget by remember { mutableStateOf<NotifyDialogTarget?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
        ) {
            Text(
                text = "Jobs & Requests",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "Track requests you sent or reply to incoming work",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(14.dp))

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("jobs_tab_sent"),
                ) {
                    Text("My Requests")
                }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("jobs_tab_incoming"),
                ) {
                    Text(
                        if (pendingIncomingCount > 0) "Incoming ($pendingIncomingCount)"
                        else "Incoming"
                    )
                }
            }
        }

        val activeState = if (selectedTab == 0) mySentJobsState else incomingJobsState
        when (activeState) {
            is UiState.Loading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }

            is UiState.Error -> {
                EmptyStatePanel(
                    icon = Icons.Outlined.ErrorOutline,
                    title = "Couldn't load jobs",
                    subtitle = activeState.message,
                )
            }

            is UiState.Success -> {
                if (activeState.data.isEmpty()) {
                    if (selectedTab == 0) {
                        EmptyStatePanel(
                            icon = Icons.Outlined.Assignment,
                            title = "No job requests yet",
                            subtitle = "Find an available carpenter, plumber, or electrician and tell them what needs fixing.",
                            actionLabel = "Browse Professionals",
                            onAction = onGoToDiscover,
                        )
                    } else if (myProviderProfile == null) {
                        EmptyStatePanel(
                            icon = Icons.Outlined.Inbox,
                            title = "Offer your trade skills",
                            subtitle = "Create a service provider profile to receive local job requests you can accept or decline.",
                            actionLabel = "Create Service Profile",
                            onAction = onGoToProfile,
                        )
                    } else {
                        EmptyStatePanel(
                            icon = Icons.Outlined.Inbox,
                            title = "No incoming requests yet",
                            subtitle = if (myProviderProfile.available) {
                                "Your profile is live and visible to homeowners nearby."
                            } else {
                                "Your profile is paused. Switch availability ON to start receiving jobs."
                            },
                            actionLabel = if (myProviderProfile.available) null else "Manage Availability",
                            onAction = if (myProviderProfile.available) null else onGoToProfile,
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(activeState.data, key = { it.id }) { job ->
                            JobRequestCard(
                                job = job,
                                isProviderView = selectedTab == 1,
                                isMutating = isMutating,
                                onAccept = { respondTarget = RespondDialogTarget(job, true) },
                                onDecline = { respondTarget = RespondDialogTarget(job, false) },
                                onComplete = { onCompleteJob(job.id, selectedTab == 1) },
                                onCancel = { onCancelJob(job.id) },
                                onDelete = { onDeleteJob(job.id) },
                            )
                        }
                        item { Spacer(Modifier.height(16.dp)) }
                    }
                }
            }
        }
    }

    // Accept / Decline confirmation dialog with optional note or contact phone
    respondTarget?.let { target ->
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { respondTarget = null },
            title = {
                Text(if (target.accept) "Accept this job?" else "Decline this job?")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (target.accept) {
                            "Share your ETA, confirmation message, or phone number with ${target.job.customerName}."
                        } else {
                            "Optionally let ${target.job.customerName} know why you can't take this job."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it.take(300) },
                        label = {
                            Text(
                                if (target.accept) "Arrival note / contact phone"
                                else "Message (optional)"
                            )
                        },
                        placeholder = {
                            Text(
                                if (target.accept) "e.g., Available at 10 AM. Call 555-0142"
                                else "e.g., Fully booked today"
                            )
                        },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("respond_note_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRespondToJob(target.job.id, target.accept, note)
                        notifyTarget = NotifyDialogTarget(target.job, target.accept, note)
                        respondTarget = null
                    },
                    colors = if (target.accept) {
                        ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    } else {
                        ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    },
                    modifier = Modifier.testTag("confirm_respond_button"),
                ) {
                    Text(if (target.accept) "Accept Job" else "Decline")
                }
            },
            dismissButton = {
                TextButton(onClick = { respondTarget = null }) {
                    Text("Back")
                }
            },
        )
    }

    // Post accept/decline notification prompt via WhatsApp or SMS
    notifyTarget?.let { target ->
        val message = if (target.accepted) {
            MessagingHelper.buildRequestAcceptedMessage(target.job, target.note)
        } else {
            MessagingHelper.buildRequestDeclinedMessage(target.job, target.note)
        }
        AlertDialog(
            onDismissRequest = { notifyTarget = null },
            title = {
                Text(if (target.accepted) "Job Accepted — Notify Customer" else "Notify Customer")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Send ${target.job.customerName} an instant update by WhatsApp or SMS.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Button(
                        onClick = {
                            MessagingHelper.openWhatsApp(context, target.job.customerPhone, message)
                            notifyTarget = null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("notify_whatsapp_button"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Outlined.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Send via WhatsApp")
                    }
                    OutlinedButton(
                        onClick = {
                            MessagingHelper.openSms(context, target.job.customerPhone, message)
                            notifyTarget = null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("notify_sms_button"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Outlined.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Send via SMS Text")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { notifyTarget = null }) {
                    Text("Done")
                }
            },
        )
    }
}

@Composable
private fun JobRequestCard(
    job: JobRequest,
    isProviderView: Boolean,
    isMutating: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onComplete: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val status = job.jobStatus
    val ext = LocalFixMateColors.current

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("job_card_${job.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TradeIconChip(trade = job.tradeCategory)
                    JobStatusPill(status = status)
                }

                if (!isProviderView && status in setOf(JobStatus.PENDING, JobStatus.CANCELLED, JobStatus.DECLINED)) {
                    IconButton(
                        onClick = onDelete,
                        enabled = !isMutating,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete request",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = job.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Text(
                text = if (isProviderView) {
                    "Requested by ${job.customerName}"
                } else {
                    "Sent to ${job.providerName}"
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )

            Spacer(Modifier.height(6.dp))

            Text(
                text = job.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                JobMetaRow(
                    icon = Icons.Outlined.CalendarToday,
                    text = "${job.preferredDate} • ${job.preferredTime}"
                )
                JobMetaRow(
                    icon = Icons.Outlined.LocationOn,
                    text = job.address
                )
                if (job.estimatedBudget > 0) {
                    JobMetaRow(
                        icon = Icons.Outlined.Payments,
                        text = String.format(Locale.US, "Estimated budget: $%.0f", job.estimatedBudget)
                    )
                }
                if (isProviderView && job.customerPhone.isNotBlank()) {
                    JobMetaRow(
                        icon = Icons.Outlined.Phone,
                        text = "Customer phone: ${job.customerPhone}"
                    )
                }
            }

            if (job.providerNote.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = if (status == JobStatus.ACCEPTED || status == JobStatus.COMPLETED) {
                        ext.statusAvailableContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Textsms,
                            contentDescription = null,
                            tint = if (status == JobStatus.ACCEPTED || status == JobStatus.COMPLETED) {
                                ext.statusAvailable
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(16.dp),
                        )
                        Column {
                            Text(
                                text = "Pro's note",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = job.providerNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            // Action Buttons per role & status
            if (isProviderView && status == JobStatus.PENDING) {
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onDecline,
                        enabled = !isMutating,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("decline_job_${job.id}"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Decline")
                    }
                    Button(
                        onClick = onAccept,
                        enabled = !isMutating,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("accept_job_${job.id}"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Accept")
                    }
                }
            } else if (status == JobStatus.ACCEPTED) {
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (!isProviderView) {
                        OutlinedButton(
                            onClick = onCancel,
                            enabled = !isMutating,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Outlined.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Cancel")
                        }
                    }
                    Button(
                        onClick = onComplete,
                        enabled = !isMutating,
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp)
                            .testTag("complete_job_${job.id}"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Mark Completed")
                    }
                }
            } else if (!isProviderView && status == JobStatus.PENDING) {
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onCancel,
                    enabled = !isMutating,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("cancel_job_${job.id}"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("Cancel Request")
                }
            }

            // Direct WhatsApp & SMS notification actions for active jobs
            if (status == JobStatus.PENDING || status == JobStatus.ACCEPTED) {
                val targetPhone = if (isProviderView) job.customerPhone else ""
                val msg = if (isProviderView) {
                    MessagingHelper.buildRequestAcceptedMessage(job, job.providerNote)
                } else {
                    MessagingHelper.buildRequestReceivedMessageFromJob(job)
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { MessagingHelper.openWhatsApp(context, targetPhone, msg) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Icon(Icons.Outlined.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("WhatsApp", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = { MessagingHelper.openSms(context, targetPhone, msg) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Icon(Icons.Outlined.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("SMS", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun JobMetaRow(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
