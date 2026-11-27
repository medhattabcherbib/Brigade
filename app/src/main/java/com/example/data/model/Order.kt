package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class Order(
    @DocumentId val id: String = "",
    val userId: String = "",
    val ticketNumber: String = "",
    val tableNumber: String = "",
    val dishes: List<String> = emptyList(),
    val status: String = OrderStatus.EN_ATTENTE.name,
    @ServerTimestamp val timestamp: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val station: String = KitchenStation.CHAUD.name,
    val priority: String = OrderPriority.NORMAL.name,
    val notes: String? = null
) {
    fun stationEnum(): KitchenStation = KitchenStation.fromRaw(station)
    fun priorityEnum(): OrderPriority = OrderPriority.fromRaw(priority)
    fun statusEnum(): OrderStatus = OrderStatus.fromRaw(status)

    fun toCreateMap(ownerUid: String): Map<String, Any> = buildMap {
        val cleanDishes = dishes.map { it.trim() }.filter { it.isNotEmpty() }.take(30)
        val cleanNotes = notes?.trim()?.takeIf { it.isNotEmpty() }?.take(200)
        put("userId", ownerUid)
        put("ticketNumber", ticketNumber.trim().take(20))
        put("tableNumber", tableNumber.trim().take(40))
        put("dishes", cleanDishes)
        put("status", statusEnum().name)
        put("timestamp", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
        put("station", stationEnum().name)
        put("priority", priorityEnum().name)
        if (cleanNotes != null) put("notes", cleanNotes)
    }
}
