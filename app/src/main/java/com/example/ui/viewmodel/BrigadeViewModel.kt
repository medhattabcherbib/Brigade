package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.HaccpControlType
import com.example.data.model.HaccpLog
import com.example.data.model.InventoryCategory
import com.example.data.model.InventoryItem
import com.example.data.model.KitchenStation
import com.example.data.model.Order
import com.example.data.model.OrderPriority
import com.example.data.model.OrderStatus
import com.example.data.model.PrepPriority
import com.example.data.model.PrepStation
import com.example.data.model.PrepTask
import com.example.data.model.UiState
import com.example.data.repository.KitchenRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class BrigadeViewModel(
    private val repository: KitchenRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _feedbackMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val feedbackMessages: SharedFlow<String> = _feedbackMessages.asSharedFlow()

    val ordersState: StateFlow<UiState<List<Order>>> =
        repository.observeOrders(currentUserId)
            .toUiStateFlow("bons de commande")

    val haccpState: StateFlow<UiState<List<HaccpLog>>> =
        repository.observeHaccpLogs(currentUserId)
            .toUiStateFlow("relevés HACCP")

    val prepState: StateFlow<UiState<List<PrepTask>>> =
        repository.observePrepTasks(currentUserId)
            .toUiStateFlow("tâches de mise en place")

    val inventoryState: StateFlow<UiState<List<InventoryItem>>> =
        repository.observeInventory(currentUserId)
            .toUiStateFlow("stocks de l'économat")

    private fun <T> Flow<List<T>>.toUiStateFlow(label: String): StateFlow<UiState<List<T>>> =
        this.map<List<T>, UiState<List<T>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Erreur lors de l'observation des $label", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Impossible de charger les $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    // --- KDS ORDERS ACTIONS ---

    fun createOrder(
        ticketNumber: String,
        tableNumber: String,
        station: KitchenStation,
        dishes: List<String>,
        notes: String?,
        priority: OrderPriority
    ) {
        viewModelScope.launch {
            val result = repository.addOrder(ticketNumber, tableNumber, station, dishes, notes, priority)
            emitResultFeedback(result, "Bon $ticketNumber envoyé en cuisine")
        }
    }

    fun setOrderStatus(order: Order, targetStatus: OrderStatus) {
        if (order.statusEnum() == targetStatus) return
        viewModelScope.launch {
            val result = repository.updateOrderStatus(order.id, targetStatus)
            emitResultFeedback(result, "Bon ${order.ticketNumber} : ${targetStatus.label}")
        }
    }

    fun updateOrder(
        orderId: String,
        ticketNumber: String,
        tableNumber: String,
        station: KitchenStation,
        dishes: List<String>,
        notes: String?,
        priority: OrderPriority,
        status: OrderStatus
    ) {
        viewModelScope.launch {
            val result = repository.updateOrderDetails(
                orderId, ticketNumber, tableNumber, station, dishes, notes, priority, status
            )
            emitResultFeedback(result, "Bon $ticketNumber mis à jour")
        }
    }

    fun deleteOrder(orderId: String) {
        viewModelScope.launch {
            val result = repository.deleteOrder(orderId)
            emitResultFeedback(result, "Bon supprimé")
        }
    }

    // --- HACCP ACTIONS ---

    fun createHaccpLog(
        equipmentName: String,
        controlType: HaccpControlType,
        temperatureC: Double,
        correctiveAction: String?,
        operatorName: String
    ) {
        viewModelScope.launch {
            val result = repository.addHaccpLog(equipmentName, controlType, temperatureC, correctiveAction, operatorName)
            emitResultFeedback(result, "Relevé HACCP enregistré")
        }
    }

    fun updateHaccpLog(
        logId: String,
        equipmentName: String,
        controlType: HaccpControlType,
        temperatureC: Double,
        correctiveAction: String?,
        operatorName: String
    ) {
        viewModelScope.launch {
            val result = repository.updateHaccpLog(logId, equipmentName, controlType, temperatureC, correctiveAction, operatorName)
            emitResultFeedback(result, "Relevé HACCP mis à jour")
        }
    }

    fun deleteHaccpLog(logId: String) {
        viewModelScope.launch {
            val result = repository.deleteHaccpLog(logId)
            emitResultFeedback(result, "Relevé HACCP supprimé")
        }
    }

    // --- PREP TASKS ACTIONS ---

    fun createPrepTask(
        title: String,
        station: PrepStation,
        quantityLabel: String,
        priority: PrepPriority
    ) {
        viewModelScope.launch {
            val result = repository.addPrepTask(title, station, quantityLabel, priority)
            emitResultFeedback(result, "Tâche ajoutée à la mise en place")
        }
    }

    fun togglePrepTask(task: PrepTask) {
        viewModelScope.launch {
            val result = repository.togglePrepTask(task.id, !task.completed)
            if (result.isFailure) {
                emitResultFeedback(result, "")
            }
        }
    }

    fun updatePrepTask(
        taskId: String,
        title: String,
        station: PrepStation,
        quantityLabel: String,
        priority: PrepPriority,
        completed: Boolean
    ) {
        viewModelScope.launch {
            val result = repository.updatePrepTask(taskId, title, station, quantityLabel, priority, completed)
            emitResultFeedback(result, "Tâche mise à jour")
        }
    }

    fun deletePrepTask(taskId: String) {
        viewModelScope.launch {
            val result = repository.deletePrepTask(taskId)
            emitResultFeedback(result, "Tâche supprimée")
        }
    }

    // --- INVENTORY ACTIONS ---

    fun createInventoryItem(
        name: String,
        category: InventoryCategory,
        quantity: Double,
        minThreshold: Double,
        unit: String,
        supplier: String?
    ) {
        viewModelScope.launch {
            val result = repository.addInventoryItem(name, category, quantity, minThreshold, unit, supplier)
            emitResultFeedback(result, "Article ajouté au stock")
        }
    }

    fun adjustInventoryQuantity(item: InventoryItem, delta: Double) {
        val nextQty = (item.quantity + delta).coerceAtLeast(0.0)
        viewModelScope.launch {
            val result = repository.adjustInventoryQuantity(item.id, nextQty)
            if (result.isFailure) {
                emitResultFeedback(result, "")
            }
        }
    }

    fun updateInventoryItem(
        itemId: String,
        name: String,
        category: InventoryCategory,
        quantity: Double,
        minThreshold: Double,
        unit: String,
        supplier: String?
    ) {
        viewModelScope.launch {
            val result = repository.updateInventoryItem(itemId, name, category, quantity, minThreshold, unit, supplier)
            emitResultFeedback(result, "Article mis à jour")
        }
    }

    fun deleteInventoryItem(itemId: String) {
        viewModelScope.launch {
            val result = repository.deleteInventoryItem(itemId)
            emitResultFeedback(result, "Article retiré du stock")
        }
    }

    // --- STARTER SHIFT SEED ---

    fun loadStarterShift(operatorName: String) {
        viewModelScope.launch {
            val result = repository.seedStarterShiftData(operatorName)
            emitResultFeedback(result, "Service type chargé avec succès")
        }
    }

    private suspend fun emitResultFeedback(result: Result<Unit>, successMessage: String) {
        if (result.isSuccess && successMessage.isNotBlank()) {
            _feedbackMessages.emit(successMessage)
        } else if (result.isFailure) {
            val message = result.exceptionOrNull()?.localizedMessage
                ?: "Une erreur est survenue lors de la synchronisation."
            _feedbackMessages.emit(message)
        }
    }

    private companion object {
        const val TAG = "BrigadeVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
