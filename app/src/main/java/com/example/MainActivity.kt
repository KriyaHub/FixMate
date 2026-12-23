package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOut
import com.example.data.FixMateRepository
import com.example.data.LocationHelper
import com.example.data.UiState
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.JobsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ProviderDetailSheet
import com.example.ui.theme.FixMateTheme
import com.example.util.MessagingHelper
import com.example.viewmodel.FixMateViewModel
import com.example.viewmodel.ProviderListItem
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private data class SentRequestNotifyState(
    val providerName: String,
    val providerPhone: String,
    val message: String,
)

private enum class AppTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    DISCOVER(
        route = "discover",
        labelRes = R.string.nav_discover,
        selectedIcon = Icons.Filled.Search,
        unselectedIcon = Icons.Outlined.Search,
        testTag = "nav_discover",
    ),
    JOBS(
        route = "jobs",
        labelRes = R.string.nav_jobs,
        selectedIcon = Icons.Filled.Assignment,
        unselectedIcon = Icons.Outlined.Assignment,
        testTag = "nav_jobs",
    ),
    PROFILE(
        route = "profile",
        labelRes = R.string.nav_profile,
        selectedIcon = Icons.Filled.Person,
        unselectedIcon = Icons.Outlined.Person,
        testTag = "nav_profile",
    ),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FixMateTheme {
                AppContent()
            }
        }
    }
}

@Composable
private fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            val safeName = user.displayName?.takeIf { it.isNotBlank() }
                ?: user.phoneNumber?.takeIf { it.isNotBlank() }
                ?: "FixMate User"
            AuthenticatedFixMateApp(
                currentUserId = user.uid,
                userDisplayName = safeName,
                userEmail = user.email.orEmpty(),
                userPhotoUrl = user.photoUrl?.toString().orEmpty(),
                userPhone = user.phoneNumber.orEmpty(),
            )
        }
    }
}

@Composable
private fun AuthenticatedFixMateApp(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String,
    userPhotoUrl: String,
    userPhone: String,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: FixMateViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                FixMateViewModel(
                    repository = FixMateRepository(db),
                    currentUserId = currentUserId,
                    initialDisplayName = userDisplayName,
                    initialEmail = userEmail,
                    initialPhotoUrl = userPhotoUrl,
                    initialPhone = userPhone,
                )
            }
        }
    )

    val providersState by viewModel.filteredProviders.collectAsStateWithLifecycle()
    val userProfileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val myProviderState by viewModel.myProviderProfile.collectAsStateWithLifecycle()
    val myPortfolioState by viewModel.myPortfolio.collectAsStateWithLifecycle()
    val myCatalogState by viewModel.myCatalog.collectAsStateWithLifecycle()
    val detailPortfolioState by viewModel.detailProviderPortfolio.collectAsStateWithLifecycle()
    val detailCatalogState by viewModel.detailProviderCatalog.collectAsStateWithLifecycle()
    val mySentJobsState by viewModel.mySentJobs.collectAsStateWithLifecycle()
    val incomingJobsState by viewModel.incomingJobs.collectAsStateWithLifecycle()
    val pendingIncomingCount by viewModel.pendingIncomingCount.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedTrade by viewModel.selectedTrade.collectAsStateWithLifecycle()
    val userLocation by viewModel.userLocation.collectAsStateWithLifecycle()
    val isFetchingLocation by viewModel.isFetchingLocation.collectAsStateWithLifecycle()
    val isMutating by viewModel.isMutating.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val isErrorMessage by viewModel.isErrorMessage.collectAsStateWithLifecycle()

    val userProfile = (userProfileState as? UiState.Success)?.data
    val myProviderProfile = (myProviderState as? UiState.Success)?.data
    val myPortfolio = (myPortfolioState as? UiState.Success)?.data.orEmpty()
    val myCatalog = (myCatalogState as? UiState.Success)?.data.orEmpty()
    val detailPortfolio = (detailPortfolioState as? UiState.Success)?.data.orEmpty()
    val detailCatalog = (detailCatalogState as? UiState.Success)?.data.orEmpty()

    var currentTab by remember { mutableStateOf(AppTab.DISCOVER) }
    var selectedProviderItem by remember { mutableStateOf<ProviderListItem?>(null) }
    var sentNotifyState by remember { mutableStateOf<SentRequestNotifyState?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(selectedProviderItem) {
        viewModel.setDetailProvider(selectedProviderItem?.provider?.userId)
    }

    // Return to Discover tab when pressing Back on secondary tabs
    BackHandler(enabled = currentTab != AppTab.DISCOVER) {
        currentTab = AppTab.DISCOVER
    }

    // Fetch GPS silently on start if already permitted
    LaunchedEffect(Unit) {
        if (LocationHelper.hasLocationPermission(context)) {
            viewModel.refreshLocation(context, silent = true)
        }
    }

    // Surface success / error messages in snackbar
    LaunchedEffect(feedbackMessage) {
        val msg = feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearFeedback()
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 640.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = if (isErrorMessage) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.inverseSurface
                        },
                        contentColor = if (isErrorMessage) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.inverseOnSurface
                        },
                    )
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        selected = selected,
                                        pendingIncomingCount = pendingIncomingCount,
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        selected = selected,
                                        pendingIncomingCount = pendingIncomingCount,
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (currentTab) {
                        AppTab.DISCOVER -> DiscoverScreen(
                            currentUserId = currentUserId,
                            providersState = providersState,
                            myProviderProfile = myProviderProfile,
                            searchQuery = searchQuery,
                            selectedTrade = selectedTrade,
                            userLocation = userLocation,
                            isFetchingLocation = isFetchingLocation,
                            onSearchChange = viewModel::updateSearchQuery,
                            onSelectTrade = viewModel::selectTrade,
                            onRequestLocation = { viewModel.refreshLocation(context) },
                            onProviderClick = { selectedProviderItem = it },
                            onGoToProfile = { currentTab = AppTab.PROFILE },
                        )

                        AppTab.JOBS -> JobsScreen(
                            mySentJobsState = mySentJobsState,
                            incomingJobsState = incomingJobsState,
                            myProviderProfile = myProviderProfile,
                            pendingIncomingCount = pendingIncomingCount,
                            isMutating = isMutating,
                            onRespondToJob = { jobId, accept, note ->
                                viewModel.respondToJob(jobId, accept, note)
                            },
                            onCompleteJob = { jobId, asProvider ->
                                viewModel.completeJob(jobId, asProvider)
                            },
                            onCancelJob = viewModel::cancelJob,
                            onDeleteJob = viewModel::deleteJob,
                            onGoToDiscover = { currentTab = AppTab.DISCOVER },
                            onGoToProfile = { currentTab = AppTab.PROFILE },
                        )

                        AppTab.PROFILE -> ProfileScreen(
                            userDisplayName = userDisplayName,
                            userEmail = userEmail,
                            userPhotoUrl = userPhotoUrl,
                            userProfile = userProfile,
                            providerProfile = myProviderProfile,
                            portfolioItems = myPortfolio,
                            catalogItems = myCatalog,
                            userLocation = userLocation,
                            isMutating = isMutating,
                            onRequestLocation = { viewModel.refreshLocation(context) },
                            onSaveContact = { name, phone, address, city ->
                                viewModel.saveUserContactProfile(name, phone, address, city)
                            },
                            onSaveProvider = { businessName, ownerName, trades, bio, exp, city, area, skills, response, avail, lat, lng, phone, photo, onComplete ->
                                viewModel.saveProviderProfile(
                                    businessName = businessName,
                                    ownerName = ownerName,
                                    trades = trades,
                                    bio = bio,
                                    experienceYears = exp,
                                    city = city,
                                    serviceArea = area,
                                    skills = skills,
                                    responseTime = response,
                                    available = avail,
                                    latitude = lat,
                                    longitude = lng,
                                    businessPhone = phone,
                                    photoUrl = photo,
                                    onComplete = onComplete,
                                )
                            },
                            onToggleAvailability = viewModel::toggleAvailability,
                            onSavePortfolio = { existingId, title, trade, desc, date, duration, location, photos, onComplete ->
                                viewModel.savePortfolioItem(
                                    existingId = existingId,
                                    title = title,
                                    trade = trade,
                                    description = desc,
                                    completedDate = date,
                                    duration = duration,
                                    location = location,
                                    photoData = photos,
                                    onComplete = onComplete,
                                )
                            },
                            onDeletePortfolio = viewModel::deletePortfolioItem,
                            onSaveCatalog = { existingId, name, trade, desc, duration, priceNote, photo, onComplete ->
                                viewModel.saveCatalogItem(
                                    existingId = existingId,
                                    name = name,
                                    trade = trade,
                                    description = desc,
                                    estimatedDuration = duration,
                                    priceNote = priceNote,
                                    photoData = photo,
                                    onComplete = onComplete,
                                )
                            },
                            onDeleteCatalog = viewModel::deleteCatalogItem,
                            onSignOut = {
                                signOut(credentialManager = credentialManager, scope = scope)
                            },
                        )
                    }
                }
            }
        }
    }

    // Provider Detail & Job Request Bottom Sheet
    selectedProviderItem?.let { item ->
        ProviderDetailSheet(
            item = item,
            portfolioItems = detailPortfolio,
            catalogItems = detailCatalog,
            isOwnListing = item.provider.userId == currentUserId,
            userProfile = userProfile,
            fallbackCustomerName = userDisplayName,
            isSubmitting = isMutating,
            onDismiss = { selectedProviderItem = null },
            onEditOwnProfile = {
                selectedProviderItem = null
                currentTab = AppTab.PROFILE
            },
            onSendRequest = { provider, selectedTrade, name, phone, title, desc, address, date, time, budget ->
                viewModel.sendJobRequest(
                    provider = provider,
                    selectedTrade = selectedTrade,
                    customerName = name,
                    customerPhone = phone,
                    title = title,
                    description = desc,
                    address = address,
                    preferredDate = date,
                    preferredTime = time,
                    estimatedBudget = budget,
                    onComplete = { ok ->
                        if (ok) {
                            val message = MessagingHelper.buildRequestReceivedMessage(
                                provider = provider,
                                trade = selectedTrade,
                                customerName = name,
                                customerPhone = phone,
                                title = title,
                                description = desc,
                                address = address,
                                preferredDate = date,
                                preferredTime = time,
                            )
                            sentNotifyState = SentRequestNotifyState(
                                providerName = provider.businessName,
                                providerPhone = provider.businessPhone,
                                message = message,
                            )
                            selectedProviderItem = null
                            currentTab = AppTab.JOBS
                        }
                    },
                )
            },
        )
    }

    // Offer instant WhatsApp / SMS alert right after a job request is submitted
    sentNotifyState?.let { notify ->
        AlertDialog(
            onDismissRequest = { sentNotifyState = null },
            title = { Text("Request Sent!") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (notify.providerPhone.isNotBlank()) {
                            "Send ${notify.providerName} an instant job alert on WhatsApp or SMS."
                        } else {
                            "Share your job request with ${notify.providerName} via WhatsApp or SMS."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Button(
                        onClick = {
                            MessagingHelper.openWhatsApp(context, notify.providerPhone, notify.message)
                            sentNotifyState = null
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sent_notify_whatsapp_button"),
                    ) {
                        Icon(Icons.Outlined.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Send via WhatsApp")
                    }
                    OutlinedButton(
                        onClick = {
                            MessagingHelper.openSms(context, notify.providerPhone, notify.message)
                            sentNotifyState = null
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sent_notify_sms_button"),
                    ) {
                        Icon(Icons.Outlined.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Send via SMS Text")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { sentNotifyState = null }) {
                    Text("Skip")
                }
            },
        )
    }
}

@Composable
private fun TabIconWithBadge(
    tab: AppTab,
    selected: Boolean,
    pendingIncomingCount: Int,
) {
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    if (tab == AppTab.JOBS && pendingIncomingCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                ) {
                    Text(pendingIncomingCount.coerceAtMost(99).toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = null)
        }
    } else {
        Icon(imageVector = icon, contentDescription = null)
    }
}
