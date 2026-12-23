package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FixMateRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    // --- Private User Profile (/users/{userId}) ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.GET, "users/$userId", userId)
                throw error
            }

    suspend fun ensureUserProfile(
        displayName: String,
        email: String,
        photoUrl: String,
        phone: String = "",
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(
            IllegalStateException("Please sign in first.")
        )
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val safeName = displayName.trim().ifBlank { "FixMate User" }.take(80)
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", safeName)
                    put("role", UserRole.CUSTOMER.key)
                    if (email.isNotBlank()) put("email", email.trim().take(120))
                    if (phone.isNotBlank()) put("phone", phone.trim().take(30))
                    if (photoUrl.isNotBlank()) put("photoUrl", photoUrl.trim().take(2000))
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveUserContactProfile(
        displayName: String,
        phone: String,
        address: String,
        city: String,
        latitude: Double? = null,
        longitude: Double? = null,
    ): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val trimmedName = displayName.trim()
            require(trimmedName.length in 1..80) { "Name must be between 1 and 80 characters." }
            require(phone.trim().length <= 30) { "Phone number must be 30 characters or fewer." }
            require(address.trim().length <= 200) { "Address must be 200 characters or fewer." }
            require(city.trim().length <= 80) { "City must be 80 characters or fewer." }

            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", trimmedName)
                    put("role", UserRole.CUSTOMER.key)
                    auth.currentUser?.email?.takeIf { it.isNotBlank() }?.let {
                        put("email", it.take(120))
                    }
                    auth.currentUser?.photoUrl?.toString()?.takeIf { it.isNotBlank() }?.let {
                        put("photoUrl", it.take(2000))
                    }
                    put("phone", phone.trim())
                    put("address", address.trim())
                    put("city", city.trim())
                    if (latitude != null && longitude != null && latitude.isFinite() && longitude.isFinite()) {
                        put("latitude", latitude)
                        put("longitude", longitude)
                    }
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            } else {
                val updates = buildMap<String, Any> {
                    put("displayName", trimmedName)
                    put("phone", phone.trim())
                    put("address", address.trim())
                    put("city", city.trim())
                    if (latitude != null && longitude != null) {
                        put("latitude", latitude)
                        put("longitude", longitude)
                    }
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Public Service Provider Directory (/providers/{providerId}) ---

    fun observeAvailableProviders(currentUserId: String): Flow<List<ServiceProvider>> =
        db.collection("providers")
            .whereEqualTo("available", true)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    ServiceProvider::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.LIST, "providers", currentUserId)
                throw error
            }

    fun observeMyProviderProfile(userId: String): Flow<ServiceProvider?> =
        db.collection("providers").document(userId)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(
                    ServiceProvider::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.GET, "providers/$userId", userId)
                throw error
            }

    suspend fun saveProviderProfile(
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
    ): Result<Unit> {
        var path = "providers/unknown"
        return try {
            val uid = requireUserId()
            path = "providers/$uid"

            val cleanBusiness = businessName.trim()
            val cleanOwner = ownerName.trim()
            val cleanTrades = trades.distinct().take(8)
            val cleanBio = bio.trim()
            val cleanCity = city.trim()
            val cleanArea = serviceArea.trim()
            val cleanResponse = responseTime.trim().ifBlank { "Within 1 hour" }.take(40)
            val cleanPhone = businessPhone.trim()
            val cleanSkills = skills
                .map { it.trim().take(40) }
                .filter { it.isNotBlank() }
                .distinct()
                .take(10)

            require(cleanBusiness.length in 2..80) { "Business name must be 2–80 characters." }
            require(cleanOwner.length in 1..80) { "Owner name must be 1–80 characters." }
            require(cleanTrades.isNotEmpty()) { "Select at least one service you offer." }
            require(cleanBio.length in 10..400) { "About section must be at least 10 characters." }
            require(experienceYears in 0L..60L) { "Experience must be between 0 and 60 years." }
            require(cleanCity.length in 2..80) { "City must be 2–80 characters." }
            require(cleanArea.length in 2..120) { "Service area must be 2–120 characters." }
            require(cleanResponse.length >= 2) { "Please provide a valid response time." }
            require(cleanPhone.length <= 30) { "Business/WhatsApp phone must be 30 characters or fewer." }

            val primaryTradeKey = cleanTrades.first().key
            val tradeKeys = cleanTrades.map { it.key }

            val docRef = db.collection("providers").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("businessName", cleanBusiness)
                    put("ownerName", cleanOwner)
                    put("trade", primaryTradeKey)
                    put("trades", tradeKeys)
                    put("bio", cleanBio)
                    put("experienceYears", experienceYears)
                    put("city", cleanCity)
                    put("serviceArea", cleanArea)
                    put("available", available)
                    put("skills", cleanSkills)
                    put("responseTime", cleanResponse)
                    put("businessPhone", cleanPhone)
                    if (photoUrl.isNotBlank()) put("photoUrl", photoUrl.trim().take(2000))
                    if (latitude != null && longitude != null && latitude.isFinite() && longitude.isFinite()) {
                        put("latitude", latitude)
                        put("longitude", longitude)
                    }
                    put("completedJobs", 0L)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            } else {
                val updates = buildMap<String, Any> {
                    put("businessName", cleanBusiness)
                    put("ownerName", cleanOwner)
                    put("trade", primaryTradeKey)
                    put("trades", tradeKeys)
                    put("bio", cleanBio)
                    put("experienceYears", experienceYears)
                    put("city", cleanCity)
                    put("serviceArea", cleanArea)
                    put("available", available)
                    put("skills", cleanSkills)
                    put("responseTime", cleanResponse)
                    put("businessPhone", cleanPhone)
                    if (photoUrl.isNotBlank()) put("photoUrl", photoUrl.trim().take(2000))
                    if (latitude != null && longitude != null && latitude.isFinite() && longitude.isFinite()) {
                        put("latitude", latitude)
                        put("longitude", longitude)
                    }
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updates).await()
            }

            // Update user role indicator safely without failing the provider save
            try {
                val userRef = db.collection("users").document(uid)
                if (userRef.get().await().exists()) {
                    userRef.update(
                        mapOf(
                            "role" to UserRole.BOTH.key,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun setProviderAvailability(available: Boolean): Result<Unit> {
        var path = "providers/unknown"
        return try {
            val uid = requireUserId()
            path = "providers/$uid"
            db.collection("providers").document(uid)
                .update(
                    mapOf(
                        "available" to available,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Provider Portfolio / Previous Jobs (/providers/{providerId}/portfolio/{itemId}) ---

    fun observePortfolio(providerId: String): Flow<List<PortfolioItem>> =
        db.collection("providers").document(providerId)
            .collection("portfolio")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    PortfolioItem::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.LIST, "providers/$providerId/portfolio", auth.currentUser?.uid.orEmpty())
                throw error
            }

    suspend fun savePortfolioItem(
        existingId: String?,
        title: String,
        trade: TradeCategory,
        description: String,
        completedDate: String,
        duration: String,
        location: String,
        photoData: List<String>,
    ): Result<Unit> {
        var path = "providers/unknown/portfolio"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim()
            val cleanDesc = description.trim()
            val cleanDate = completedDate.trim()
            val cleanDuration = duration.trim()
            val cleanLocation = location.trim()
            val cleanPhotos = photoData.filter { it.isNotBlank() }.take(3)

            require(cleanTitle.length in 2..80) { "Job title must be 2–80 characters." }
            require(cleanDesc.length <= 500) { "Description must be 500 characters or fewer." }
            require(cleanDate.length <= 40) { "Date must be 40 characters or fewer." }
            require(cleanDuration.length <= 40) { "Duration must be 40 characters or fewer." }
            require(cleanLocation.length <= 80) { "Location must be 80 characters or fewer." }
            require(cleanPhotos.all { it.length <= 340_000 }) { "One of the selected photos is too large." }

            val colRef = db.collection("providers").document(uid).collection("portfolio")
            if (existingId.isNullOrBlank()) {
                val docRef = colRef.document()
                path = docRef.path
                val payload = mapOf(
                    "providerId" to uid,
                    "title" to cleanTitle,
                    "trade" to trade.key,
                    "description" to cleanDesc,
                    "completedDate" to cleanDate,
                    "duration" to cleanDuration,
                    "location" to cleanLocation,
                    "photoData" to cleanPhotos,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            } else {
                val docRef = colRef.document(existingId)
                path = docRef.path
                val updates = mapOf(
                    "title" to cleanTitle,
                    "trade" to trade.key,
                    "description" to cleanDesc,
                    "completedDate" to cleanDate,
                    "duration" to cleanDuration,
                    "location" to cleanLocation,
                    "photoData" to cleanPhotos,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePortfolioItem(itemId: String): Result<Unit> {
        var path = "providers/unknown/portfolio/$itemId"
        return try {
            val uid = requireUserId()
            require(itemId.isNotBlank()) { "Invalid item ID." }
            path = "providers/$uid/portfolio/$itemId"
            db.collection("providers").document(uid)
                .collection("portfolio").document(itemId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Provider Service Catalog (/providers/{providerId}/catalog/{itemId}) ---

    fun observeCatalog(providerId: String): Flow<List<CatalogItem>> =
        db.collection("providers").document(providerId)
            .collection("catalog")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    CatalogItem::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.LIST, "providers/$providerId/catalog", auth.currentUser?.uid.orEmpty())
                throw error
            }

    suspend fun saveCatalogItem(
        existingId: String?,
        name: String,
        trade: TradeCategory,
        description: String,
        estimatedDuration: String,
        priceNote: String,
        photoData: String,
    ): Result<Unit> {
        var path = "providers/unknown/catalog"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim()
            val cleanDesc = description.trim()
            val cleanDuration = estimatedDuration.trim()
            val cleanPriceNote = priceNote.trim()
            val cleanPhoto = photoData.trim()

            require(cleanName.length in 2..80) { "Service name must be 2–80 characters." }
            require(cleanDesc.length <= 400) { "Description must be 400 characters or fewer." }
            require(cleanDuration.length <= 40) { "Duration must be 40 characters or fewer." }
            require(cleanPriceNote.length <= 80) { "Pricing note must be 80 characters or fewer." }
            require(cleanPhoto.length <= 340_000) { "The selected photo is too large." }

            val colRef = db.collection("providers").document(uid).collection("catalog")
            if (existingId.isNullOrBlank()) {
                val docRef = colRef.document()
                path = docRef.path
                val payload = mapOf(
                    "providerId" to uid,
                    "name" to cleanName,
                    "trade" to trade.key,
                    "description" to cleanDesc,
                    "estimatedDuration" to cleanDuration,
                    "priceNote" to cleanPriceNote,
                    "photoData" to cleanPhoto,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            } else {
                val docRef = colRef.document(existingId)
                path = docRef.path
                val updates = mapOf(
                    "name" to cleanName,
                    "trade" to trade.key,
                    "description" to cleanDesc,
                    "estimatedDuration" to cleanDuration,
                    "priceNote" to cleanPriceNote,
                    "photoData" to cleanPhoto,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCatalogItem(itemId: String): Result<Unit> {
        var path = "providers/unknown/catalog/$itemId"
        return try {
            val uid = requireUserId()
            require(itemId.isNotBlank()) { "Invalid item ID." }
            path = "providers/$uid/catalog/$itemId"
            db.collection("providers").document(uid)
                .collection("catalog").document(itemId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Job Requests (/jobs/{jobId}) ---

    fun observeMySentJobs(userId: String): Flow<List<JobRequest>> =
        db.collection("jobs")
            .whereEqualTo("customerId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    JobRequest::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.LIST, "jobs", userId)
                throw error
            }

    fun observeIncomingJobs(providerId: String): Flow<List<JobRequest>> =
        db.collection("jobs")
            .whereEqualTo("providerId", providerId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    JobRequest::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.LIST, "jobs", providerId)
                throw error
            }

    suspend fun createJobRequest(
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
    ): Result<Unit> {
        var path = "jobs"
        return try {
            val uid = requireUserId()
            require(uid != provider.userId) { "You cannot send a job request to your own listing." }
            val cleanCustomerName = customerName.trim().ifBlank { "Homeowner" }.take(80)
            val cleanPhone = customerPhone.trim()
            val cleanTitle = title.trim()
            val cleanDescription = description.trim()
            val cleanAddress = address.trim()
            val cleanDate = preferredDate.trim()
            val cleanTime = preferredTime.trim()

            require(cleanPhone.length <= 30) { "Phone number must be 30 characters or fewer." }
            require(cleanTitle.length in 3..100) { "Job title must be 3–100 characters." }
            require(cleanDescription.length in 10..600) { "Please describe the job in at least 10 characters." }
            require(cleanAddress.length in 5..200) { "Please enter a complete service address." }
            require(cleanDate.length in 3..60) { "Please select a preferred date." }
            require(cleanTime.length in 3..60) { "Please select a preferred time window." }
            require(estimatedBudget in 0.0..100000.0) { "Budget must be between 0 and 100,000." }

            val docRef = db.collection("jobs").document()
            path = docRef.path

            val payload = buildMap<String, Any> {
                put("customerId", uid)
                put("customerName", cleanCustomerName)
                if (cleanPhone.isNotBlank()) put("customerPhone", cleanPhone)
                put("providerId", provider.userId)
                put("providerName", provider.businessName.take(80))
                put("providerTrade", selectedTrade.key)
                put("title", cleanTitle)
                put("description", cleanDescription)
                put("address", cleanAddress)
                put("preferredDate", cleanDate)
                put("preferredTime", cleanTime)
                put("estimatedBudget", estimatedBudget)
                put("status", JobStatus.PENDING.key)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun respondToJob(
        jobId: String,
        accept: Boolean,
        providerNote: String,
    ): Result<Unit> {
        val path = "jobs/$jobId"
        return try {
            requireUserId()
            require(jobId.isNotBlank()) { "Invalid job ID." }
            val cleanNote = providerNote.trim()
            require(cleanNote.length <= 300) { "Note must be 300 characters or fewer." }
            val newStatus = if (accept) JobStatus.ACCEPTED.key else JobStatus.DECLINED.key
            db.collection("jobs").document(jobId)
                .update(
                    mapOf(
                        "status" to newStatus,
                        "providerNote" to cleanNote,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun completeJob(
        jobId: String,
        asProvider: Boolean,
        providerNote: String = "",
    ): Result<Unit> {
        val path = "jobs/$jobId"
        return try {
            val uid = requireUserId()
            require(jobId.isNotBlank()) { "Invalid job ID." }
            val updates = buildMap<String, Any> {
                put("status", JobStatus.COMPLETED.key)
                if (asProvider && providerNote.isNotBlank()) {
                    put("providerNote", providerNote.trim().take(300))
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("jobs").document(jobId).update(updates).await()
            if (asProvider) {
                try {
                    db.collection("providers").document(uid)
                        .update(
                            mapOf(
                                "completedJobs" to FieldValue.increment(1L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        .await()
                } catch (_: Exception) {
                    // Non-fatal if counter increment fails separately
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelJob(jobId: String): Result<Unit> {
        val path = "jobs/$jobId"
        return try {
            requireUserId()
            require(jobId.isNotBlank()) { "Invalid job ID." }
            db.collection("jobs").document(jobId)
                .update(
                    mapOf(
                        "status" to JobStatus.CANCELLED.key,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteJob(jobId: String): Result<Unit> {
        val path = "jobs/$jobId"
        return try {
            requireUserId()
            require(jobId.isNotBlank()) { "Invalid job ID." }
            db.collection("jobs").document(jobId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String,
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val toLog = firestoreError ?: (error as? Exception)
        if (toLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(toLog, operationType, path)
        }
    }
}
