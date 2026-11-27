package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class KitchenStation(val label: String) {
    CHAUD("Chaud"),
    FROID("Garde-manger"),
    PATISSERIE("Pâtisserie"),
    PASSE("Passe");

    companion object {
        fun fromRaw(raw: String?): KitchenStation =
            entries.firstOrNull { it.name == raw } ?: CHAUD
    }
}

enum class OrderPriority(val label: String) {
    NORMAL("Standard"),
    URGENT("Urgent");

    companion object {
        fun fromRaw(raw: String?): OrderPriority =
            entries.firstOrNull { it.name == raw } ?: NORMAL
    }
}

enum class OrderStatus(val label: String, val nextActionLabel: String?) {
    EN_ATTENTE("En attente", "En cours"),
    EN_COURS("En cours", "Prêt"),
    PRET("Prêt", "Terminé"),
    SERVI("Terminé", null);

    fun nextStatus(): OrderStatus? = when (this) {
        EN_ATTENTE -> EN_COURS
        EN_COURS -> PRET
        PRET -> SERVI
        SERVI -> null
    }

    companion object {
        fun fromRaw(raw: String?): OrderStatus =
            entries.firstOrNull { it.name == raw } ?: EN_ATTENTE
    }
}

enum class HaccpControlType(
    val label: String,
    val normLabel: String,
    val minTemp: Double,
    val maxTemp: Double,
    val defaultEquipment: String,
    val defaultTemp: Double
) {
    FROID_POSITIF("Froid positif", "0 °C à +4 °C", -1.0, 4.0, "Chambre froide positive", 2.5),
    CONGELATION("Congélation", "≤ -18 °C", -45.0, -18.0, "Chambre négative", -19.5),
    MAINTIEN_CHAUD("Maintien au chaud", "≥ +63 °C", 63.0, 120.0, "Bain-marie / Passe chaud", 68.0),
    RECEPTION("Réception marchandise", "0 °C à +4 °C", -1.0, 4.0, "Quai réception frais", 3.2),
    NETTOYAGE("Temp. eau plonge", "≥ +60 °C", 60.0, 95.0, "Lave-batterie / Plonge", 65.0);

    fun isTemperatureCompliant(tempC: Double): Boolean = tempC in minTemp..maxTemp

    companion object {
        fun fromRaw(raw: String?): HaccpControlType =
            entries.firstOrNull { it.name == raw } ?: FROID_POSITIF
    }
}

enum class PrepStation(val label: String) {
    CHAUD("Chaud"),
    FROID("Garde-manger"),
    PATISSERIE("Pâtisserie"),
    NETTOYAGE("Hygiène / Fermeture");

    companion object {
        fun fromRaw(raw: String?): PrepStation =
            entries.firstOrNull { it.name == raw } ?: CHAUD
    }
}

enum class PrepPriority(val label: String) {
    BASSE("Basse"),
    NORMALE("Normale"),
    HAUTE("Haute");

    companion object {
        fun fromRaw(raw: String?): PrepPriority =
            entries.firstOrNull { it.name == raw } ?: NORMALE
    }
}

enum class InventoryCategory(val label: String) {
    FRAIS("Frais"),
    SEC("Épicerie sèche"),
    SURGELE("Surgelé"),
    BOISSONS("Cave / Boissons"),
    HYGIENE("Entretien");

    companion object {
        fun fromRaw(raw: String?): InventoryCategory =
            entries.firstOrNull { it.name == raw } ?: FRAIS
    }
}

@Keep
@IgnoreExtraProperties
data class HaccpLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val equipmentName: String = "",
    val controlType: String = HaccpControlType.FROID_POSITIF.name,
    val temperatureC: Double = 0.0,
    val compliant: Boolean = true,
    val correctiveAction: String? = null,
    val operatorName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun controlTypeEnum(): HaccpControlType = HaccpControlType.fromRaw(controlType)
}

@Keep
@IgnoreExtraProperties
data class PrepTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val station: String = PrepStation.CHAUD.name,
    val quantityLabel: String = "",
    val priority: String = PrepPriority.NORMALE.name,
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun stationEnum(): PrepStation = PrepStation.fromRaw(station)
    fun priorityEnum(): PrepPriority = PrepPriority.fromRaw(priority)
}

@Keep
@IgnoreExtraProperties
data class InventoryItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val category: String = InventoryCategory.FRAIS.name,
    val quantity: Double = 0.0,
    val minThreshold: Double = 0.0,
    val unit: String = "kg",
    val supplier: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): InventoryCategory = InventoryCategory.fromRaw(category)
    fun isLowStock(): Boolean = quantity <= minThreshold
}
