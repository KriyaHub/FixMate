package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CatalogItem
import com.example.data.FixMateRepository
import com.example.data.JobRequest
import com.example.data.JobStatus
import com.example.data.LocationHelper
import com.example.data.PortfolioItem
import com.example.data.ServiceProvider
import com.example.data.TradeCategory
import com.example.data.UiState
import com.example.data.UserLocation
import com.example.data.UserProfile
import com.example.data.calculateDistanceKm
import com.example.data.friendlyFirestoreMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ProviderListItem(
    val provider: ServiceProvider,
    val distanceKm: Double?,
)

class FixMateViewModel(
    private val repository: FixMateRepository,
    val currentUserId: String,
    initialDisplayName: String,
    initialEmail: String,
    initialPhotoUrl: String,
    initialPhone: String = "",
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedTrade = MutableStateFlow<TradeCategory?>(null)
    val selectedTrade: StateFlow<TradeCategory?> = _selectedTrade.asStateFlow()

    private val _userLocation = MutableStateFlow<UserLocation?>(null)
    val userLocation: StateFlow<UserLocation?> = _userLocation.asStateFlow()

    private val _isFetchingLocation = MutableStateFlow(false)
    val isFetchingLocation: StateFlow<Boolean> = _isFetchingLocation.asStateFlow()

    private val _isMutating = MutableStateFlow(false)
    val isMutating: StateFlow<Boolean> = _isMutating.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _isErrorMessage = MutableStateFlow(false)
    val isErrorMessage: StateFlow<Boolean> = _isErrorMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(
                displayName = initialDisplayName,
                email = initialEmail,
                photoUrl = initialPhotoUrl,
                phone = initialPhone
            )
        }
    }

    val userProfile: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
            .catch { error -> handleFlowError(error, "Failed to load account profile") { emit(it) } }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val myProviderProfile: StateFlow<UiState<ServiceProvider?>> =
        repository.observeMyProviderProfile(currentUserId)
            .map<ServiceProvider?, UiState<ServiceProvider?>> { UiState.Success(it) }
            .catch { error -> handleFlowError(error, "Failed to load your provider profile") { emit(it) } }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val myPortfolio: StateFlow<UiState<List<PortfolioItem>>> =
        repository.observePortfolio(currentUserId)
            .map<List<PortfolioItem>, UiState<List<PortfolioItem>>> { UiState.Success(it) }
            .catch { error -> handleFlowError(error, "Failed to load previous jobs") { emit(it) } }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val myCatalog: StateFlow<UiState<List<CatalogItem>>> =
        repository.observeCatalog(currentUserId)
            .map<List<CatalogItem>, UiState<List<CatalogItem>>> { UiState.Success(it) }
            .catch { error -> handleFlowError(error, "Failed to load service catalog") { emit(it) } }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    private val _detailProviderId = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val detailProviderPortfolio: StateFlow<UiState<List<PortfolioItem>>> =
        _detailProviderId.flatMapLatest { providerId ->
            if (providerId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observePortfolio(providerId)
                    .map<List<PortfolioItem>, UiState<List<PortfolioItem>>> { UiState.Success(it) }
                    .catch { error -> handleFlowError(error, "Failed to load previous jobs") { emit(it) } }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Success(emptyList())
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val detailProviderCatalog: StateFlow<UiState<List<CatalogItem>>> =
        _detailProviderId.flatMapLatest { providerId ->
            if (providerId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeCatalog(providerId)
                    .map<List<CatalogItem>, UiState<List<CatalogItem>>> { UiState.Success(it) }
                    .catch { error -> handleFlowError(error, "Failed to load service catalog") { emit(it) } }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Success(emptyList())
        )

    fun setDetailProvider(providerId: String?) {
        _detailProviderId.value = providerId
    }

    private val availableProvidersRaw: StateFlow<UiState<List<ServiceProvider>>> =
        repository.observeAvailableProviders(currentUserId)
            .map<List<ServiceProvider>, UiState<List<ServiceProvider>>> { UiState.Success(it) }
            .catch { error -> handleFlowError(error, "Failed to load nearby professionals") { emit(it) } }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val filteredProviders: StateFlow<UiState<List<ProviderListItem>>> = combine(
        availableProvidersRaw,
        _selectedTrade,
        _searchQuery,
        _userLocation,
    ) { state, trade, query, location ->
        when (state) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> state
            is UiState.Success -> {
                val trimmed = query.trim().lowercase()
                val mapped = state.data
                    .filter { provider ->
                        val tradeMatch = trade == null || provider.serviceTrades.contains(trade)
                        val searchMatch = trimmed.isBlank() ||
                            provider.businessName.lowercase().contains(trimmed) ||
                            provider.ownerName.lowercase().contains(trimmed) ||
                            provider.serviceTrades.any { it.label.lowercase().contains(trimmed) } ||
                            provider.city.lowercase().contains(trimmed) ||
                            provider.serviceArea.lowercase().contains(trimmed) ||
                            provider.bio.lowercase().contains(trimmed) ||
                            provider.skills.any { it.lowercase().contains(trimmed) }
                        tradeMatch && searchMatch
                    }
                    .map { provider ->
                        val distance = if (
                            location != null &&
                            provider.latitude != null &&
                            provider.longitude != null
                        ) {
                            calculateDistanceKm(
                                location.latitude,
                                location.longitude,
                                provider.latitude,
                                provider.longitude
                            )
                        } else null
                        ProviderListItem(provider = provider, distanceKm = distance)
                    }
                    .sortedWith(
                        compareBy<ProviderListItem> { it.distanceKm ?: Double.MAX_VALUE }
                            .thenByDescending { it.provider.completedJobs }
                            .thenBy { it.provider.businessName.lowercase() }
                    )
                UiState.Success(mapped)
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = UiState.Loading
    )

    val mySentJobs: StateFlow<UiState<List<JobRequest>>> =
        repository.observeMySentJobs(currentUserId)
            .map<List<JobRequest>, UiState<List<JobRequest>>> { UiState.Success(it) }
            .catch { error -> handleFlowError(error, "Failed to load your job requests") { emit(it) } }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val incomingJobs: StateFlow<UiState<List<JobRequest>>> =
        repository.observeIncomingJobs(currentUserId)
            .map<List<JobRequest>, UiState<List<JobRequest>>> { UiState.Success(it) }
            .catch { error -> handleFlowError(error, "Failed to load incoming jobs") { emit(it) } }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val pendingIncomingCount: StateFlow<Int> = incomingJobs
        .map { state ->
            if (state is UiState.Success) {
                state.data.count { it.jobStatus == JobStatus.PENDING }
            } else 0
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = 0
        )

    fun updateSearchQuery(value: String) {
        _searchQuery.value = value
    }

    fun selectTrade(trade: TradeCategory?) {
        _selectedTrade.value = if (_selectedTrade.value == trade) null else trade
    }

    fun refreshLocation(context: Context, silent: Boolean = false) {
        if (_isFetchingLocation.value) return
        viewModelScope.launch {
            _isFetchingLocation.value = true
            try {
                val loc = LocationHelper.fetchCurrentLocation(context.applicationContext)
                if (loc != null) {
                    _userLocation.value = loc
                    if (!silent) showSuccess("Showing professionals sorted by distance.")
                } else if (!silent) {
                    showError("Could not detect GPS location. Showing all available pros.")
                }
            } finally {
                _isFetchingLocation.value = false
            }
        }
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun saveUserContactProfile(
        displayName: String,
        phone: String,
        address: String,
        city: String,
        onComplete: (Boolean) -> Unit = {},
    ) {
        runMutation(
            successMsg = "Contact details saved.",
            errorFallback = "Could not save contact details.",
            onComplete = onComplete
        ) {
            val loc = _userLocation.value
            repository.saveUserContactProfile(
                displayName = displayName,
                phone = phone,
                address = address,
                city = city,
                latitude = loc?.latitude,
                longitude = loc?.longitude
            )
        }
    }

    fun saveProviderProfile(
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
        onComplete: (Boolean) -> Unit = {},
    ) {
        runMutation(
            successMsg = if (available) "Service profile published and live!" else "Service profile saved.",
            errorFallback = "Could not save service provider profile.",
            onComplete = onComplete
        ) {
            repository.saveProviderProfile(
                businessName = businessName,
                ownerName = ownerName,
                trades = trades,
                bio = bio,
                experienceYears = experienceYears,
                city = city,
                serviceArea = serviceArea,
                skills = skills,
                responseTime = responseTime,
                available = available,
                latitude = latitude,
                longitude = longitude,
                businessPhone = businessPhone,
                photoUrl = photoUrl
            )
        }
    }

    fun toggleAvailability(available: Boolean) {
        runMutation(
            successMsg = if (available) "You are now visible to nearby customers." else "You are paused and hidden from search.",
            errorFallback = "Could not update availability."
        ) {
            repository.setProviderAvailability(available)
        }
    }

    fun savePortfolioItem(
        existingId: String?,
        title: String,
        trade: TradeCategory,
        description: String,
        completedDate: String,
        duration: String,
        location: String,
        photoData: List<String>,
        onComplete: (Boolean) -> Unit = {},
    ) {
        runMutation(
            successMsg = if (existingId == null) "Previous job added to your showcase!" else "Previous job updated.",
            errorFallback = "Could not save previous job.",
            onComplete = onComplete
        ) {
            repository.savePortfolioItem(
                existingId = existingId,
                title = title,
                trade = trade,
                description = description,
                completedDate = completedDate,
                duration = duration,
                location = location,
                photoData = photoData
            )
        }
    }

    fun deletePortfolioItem(itemId: String) {
        runMutation(
            successMsg = "Previous job removed.",
            errorFallback = "Could not remove previous job."
        ) {
            repository.deletePortfolioItem(itemId)
        }
    }

    fun saveCatalogItem(
        existingId: String?,
        name: String,
        trade: TradeCategory,
        description: String,
        estimatedDuration: String,
        priceNote: String,
        photoData: String,
        onComplete: (Boolean) -> Unit = {},
    ) {
        runMutation(
            successMsg = if (existingId == null) "Service added to your catalog!" else "Catalog item updated.",
            errorFallback = "Could not save catalog item.",
            onComplete = onComplete
        ) {
            repository.saveCatalogItem(
                existingId = existingId,
                name = name,
                trade = trade,
                description = description,
                estimatedDuration = estimatedDuration,
                priceNote = priceNote,
                photoData = photoData
            )
        }
    }

    fun deleteCatalogItem(itemId: String) {
        runMutation(
            successMsg = "Catalog item removed.",
            errorFallback = "Could not remove catalog item."
        ) {
            repository.deleteCatalogItem(itemId)
        }
    }

    fun sendJobRequest(
        provider: ServiceProvider,
        selectedTrade: TradeCategory,
        customerName: String,
        customerPhone: String,
        title: String,
        description: String,
        address: String,
        preferredDate: String,
        preferredTime: String,
        estimatedBudget: Double,
        onComplete: (Boolean) -> Unit = {},
    ) {
        runMutation(
            successMsg = "Job request sent to ${provider.businessName}.",
            errorFallback = "Could not send job request.",
            onComplete = onComplete
        ) {
            repository.createJobRequest(
                provider = provider,
                selectedTrade = selectedTrade,
                customerName = customerName,
                customerPhone = customerPhone,
                title = title,
                description = description,
                address = address,
                preferredDate = preferredDate,
                preferredTime = preferredTime,
                estimatedBudget = estimatedBudget
            )
        }
    }

    fun respondToJob(
        jobId: String,
        accept: Boolean,
        providerNote: String,
        onComplete: (Boolean) -> Unit = {},
    ) {
        runMutation(
            successMsg = if (accept) "Job accepted! The customer can now see your note." else "Job request declined.",
            errorFallback = "Could not update job request.",
            onComplete = onComplete
        ) {
            repository.respondToJob(jobId, accept, providerNote)
        }
    }

    fun completeJob(
        jobId: String,
        asProvider: Boolean,
        providerNote: String = "",
    ) {
        runMutation(
            successMsg = "Job marked as completed.",
            errorFallback = "Could not complete job."
        ) {
            repository.completeJob(jobId, asProvider, providerNote)
        }
    }

    fun cancelJob(jobId: String) {
        runMutation(
            successMsg = "Job request cancelled.",
            errorFallback = "Could not cancel job request."
        ) {
            repository.cancelJob(jobId)
        }
    }

    fun deleteJob(jobId: String) {
        runMutation(
            successMsg = "Request removed.",
            errorFallback = "Could not delete request."
        ) {
            repository.deleteJob(jobId)
        }
    }

    private fun runMutation(
        successMsg: String,
        errorFallback: String,
        onComplete: (Boolean) -> Unit = {},
        block: suspend () -> Result<Unit>,
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            try {
                val result = block()
                result.fold(
                    onSuccess = {
                        showSuccess(successMsg)
                        onComplete(true)
                    },
                    onFailure = { error ->
                        showError(friendlyFirestoreMessage(error, errorFallback))
                        onComplete(false)
                    }
                )
            } finally {
                _isMutating.value = false
            }
        }
    }

    private suspend fun handleFlowError(
        error: Throwable,
        fallback: String,
        emitError: suspend (UiState.Error) -> Unit,
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, fallback, rootError)
        emitError(UiState.Error(friendlyFirestoreMessage(rootError, fallback)))
    }

    private fun showSuccess(msg: String) {
        _isErrorMessage.value = false
        _feedbackMessage.value = msg
    }

    private fun showError(msg: String) {
        _isErrorMessage.value = true
        _feedbackMessage.value = msg
    }

    private companion object {
        const val TAG = "FixMateVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
