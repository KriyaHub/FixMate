package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

enum class TradeCategory(val key: String, val label: String, val shortHint: String) {
    CARPENTER("carpenter", "Carpenter", "Furniture, doors & wood"),
    PLUMBER("plumber", "Plumber", "Leaks, pipes & fixtures"),
    ELECTRICIAN("electrician", "Electrician", "Wiring, lights & switches"),
    PAINTER("painter", "Painter", "Walls, rooms & polish"),
    AC_REPAIR("ac_repair", "AC Repair", "Cooling, gas & service"),
    APPLIANCE("appliance", "Appliance", "Washer, fridge & oven"),
    CLEANING("cleaning", "Cleaning", "Deep home & kitchen"),
    HANDYMAN("handyman", "Handyman", "Mounting & odd fixes");

    companion object {
        fun fromKey(raw: String?): TradeCategory =
            entries.firstOrNull { it.key == raw?.lowercase() } ?: HANDYMAN
    }
}

enum class JobStatus(val key: String, val label: String) {
    PENDING("pending", "Pending"),
    ACCEPTED("accepted", "Accepted"),
    DECLINED("declined", "Declined"),
    COMPLETED("completed", "Completed"),
    CANCELLED("cancelled", "Cancelled");

    val isTerminal: Boolean
        get() = this == DECLINED || this == COMPLETED || this == CANCELLED

    companion object {
        fun fromKey(raw: String?): JobStatus =
            entries.firstOrNull { it.key == raw?.lowercase() } ?: PENDING
    }
}

enum class UserRole(val key: String) {
    CUSTOMER("customer"),
    PROVIDER("provider"),
    BOTH("both");

    companion object {
        fun fromKey(raw: String?): UserRole =
            entries.firstOrNull { it.key == raw?.lowercase() } ?: CUSTOMER
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val phone: String = "",
    val address: String = "",
    val city: String = "",
    val photoUrl: String = "",
    val role: String = UserRole.CUSTOMER.key,
    val latitude: Double? = null,
    val longitude: Double? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ServiceProvider(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessName: String = "",
    val ownerName: String = "",
    val trade: String = TradeCategory.HANDYMAN.key,
    val trades: List<String> = emptyList(),
    val bio: String = "",
    val hourlyRate: Double = 0.0,
    val experienceYears: Long = 0L,
    val city: String = "",
    val serviceArea: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val available: Boolean = true,
    val skills: List<String> = emptyList(),
    val responseTime: String = "Within 1 hour",
    val businessPhone: String = "",
    val photoUrl: String = "",
    val completedJobs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val tradeCategory: TradeCategory
        get() = TradeCategory.fromKey(trade)

    val serviceTrades: List<TradeCategory>
        get() = if (trades.isNotEmpty()) {
            trades.map { TradeCategory.fromKey(it) }.distinct()
        } else {
            listOf(tradeCategory)
        }
}

@Keep
@IgnoreExtraProperties
data class PortfolioItem(
    @DocumentId val id: String = "",
    val providerId: String = "",
    val title: String = "",
    val trade: String = TradeCategory.HANDYMAN.key,
    val description: String = "",
    val completedDate: String = "",
    val duration: String = "",
    val location: String = "",
    val photoData: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val tradeCategory: TradeCategory
        get() = TradeCategory.fromKey(trade)
}

@Keep
@IgnoreExtraProperties
data class CatalogItem(
    @DocumentId val id: String = "",
    val providerId: String = "",
    val name: String = "",
    val trade: String = TradeCategory.HANDYMAN.key,
    val description: String = "",
    val estimatedDuration: String = "",
    val priceNote: String = "",
    val photoData: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val tradeCategory: TradeCategory
        get() = TradeCategory.fromKey(trade)
}

@Keep
@IgnoreExtraProperties
data class JobRequest(
    @DocumentId val id: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val providerId: String = "",
    val providerName: String = "",
    val providerTrade: String = TradeCategory.HANDYMAN.key,
    val title: String = "",
    val description: String = "",
    val address: String = "",
    val preferredDate: String = "",
    val preferredTime: String = "",
    val estimatedBudget: Double = 0.0,
    val status: String = JobStatus.PENDING.key,
    val providerNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val jobStatus: JobStatus
        get() = JobStatus.fromKey(status)

    val tradeCategory: TradeCategory
        get() = TradeCategory.fromKey(providerTrade)
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class UserLocation(
    val latitude: Double,
    val longitude: Double,
    val label: String = "Current location"
)

fun calculateDistanceKm(
    lat1: Double,
    lon1: Double,
    lat2: Double,
    lon2: Double
): Double {
    val earthRadiusKm = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2) * sin(dLat / 2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
        sin(dLon / 2) * sin(dLon / 2)
    val c = 2 * atan2(sqrt(a), sqrt(1 - a))
    return earthRadiusKm * c
}

fun formatDistance(distanceKm: Double?): String? {
    if (distanceKm == null) return null
    return if (distanceKm < 1.0) {
        "${(distanceKm * 1000).toInt().coerceAtLeast(100)} m away"
    } else if (distanceKm < 10.0) {
        String.format(java.util.Locale.US, "%.1f km away", distanceKm)
    } else {
        "${distanceKm.toInt()} km away"
    }
}
