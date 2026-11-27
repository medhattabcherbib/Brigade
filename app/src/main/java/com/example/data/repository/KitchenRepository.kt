package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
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
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class KitchenRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Connexion Google requise pour accéder à la cuisine.")
    }

    // --- REALTIME STREAMS ---

    fun observeOrders(userId: String): Flow<List<Order>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session utilisateur modifiée." }
        val path = "users/$uid/orders"
        emitAll(
            db.collection("users").document(uid).collection("orders")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Order::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.timestamp ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, path, uid)
                    throw error
                }
        )
    }

    fun observeHaccpLogs(userId: String): Flow<List<HaccpLog>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session utilisateur modifiée." }
        val path = "users/$uid/haccp_logs"
        emitAll(
            db.collection("users").document(uid).collection("haccp_logs")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(HaccpLog::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, path, uid)
                    throw error
                }
        )
    }

    fun observePrepTasks(userId: String): Flow<List<PrepTask>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session utilisateur modifiée." }
        val path = "users/$uid/prep_tasks"
        emitAll(
            db.collection("users").document(uid).collection("prep_tasks")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PrepTask::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<PrepTask> { it.completed }
                                .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                        )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, path, uid)
                    throw error
                }
        )
    }

    fun observeInventory(userId: String): Flow<List<InventoryItem>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session utilisateur modifiée." }
        val path = "users/$uid/inventory_items"
        emitAll(
            db.collection("users").document(uid).collection("inventory_items")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(InventoryItem::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<InventoryItem> { it.isLowStock() }
                                .thenBy { it.name.lowercase() }
                        )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, path, uid)
                    throw error
                }
        )
    }

    private fun logStreamErrorIfActive(error: Throwable, path: String, uid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
        }
    }

    // --- KITCHEN ORDERS CRUD ---

    suspend fun addOrder(
        ticketNumber: String,
        tableNumber: String,
        station: KitchenStation,
        dishes: List<String>,
        notes: String?,
        priority: OrderPriority
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/orders"
        return try {
            val uid = requireUserId()
            val cleanTicket = ticketNumber.trim().take(20)
            val cleanTable = tableNumber.trim().take(40)
            val cleanDishes = dishes.map { it.trim() }.filter { it.isNotEmpty() }.take(30)
            require(cleanTicket.isNotEmpty()) { "Le numéro de bon est requis." }
            require(cleanTable.isNotEmpty()) { "Le numéro de table est requis." }
            require(cleanDishes.isNotEmpty()) { "Au moins un plat est requis." }

            val docRef = db.collection("users").document(uid).collection("orders").document()
            docPath = docRef.path
            val order = Order(
                userId = uid,
                ticketNumber = cleanTicket,
                tableNumber = cleanTable,
                dishes = cleanDishes,
                status = OrderStatus.EN_ATTENTE.name,
                station = station.name,
                priority = priority.name,
                notes = notes
            )
            docRef.set(order.toCreateMap(uid)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateOrderStatus(orderId: String, newStatus: OrderStatus): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/orders/$orderId"
        return try {
            val uid = requireUserId()
            require(orderId.isNotBlank()) { "Identifiant de bon invalide." }
            val docRef = db.collection("users").document(uid)
                .collection("orders").document(orderId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to newStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateOrderDetails(
        orderId: String,
        ticketNumber: String,
        tableNumber: String,
        station: KitchenStation,
        dishes: List<String>,
        notes: String?,
        priority: OrderPriority,
        status: OrderStatus
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/orders/$orderId"
        return try {
            val uid = requireUserId()
            require(orderId.isNotBlank()) { "Identifiant de bon invalide." }
            val cleanTicket = ticketNumber.trim().take(20)
            val cleanTable = tableNumber.trim().take(40)
            val cleanDishes = dishes.map { it.trim() }.filter { it.isNotEmpty() }.take(30)
            val cleanNotes = (notes ?: "").trim().take(200)
            require(cleanTicket.isNotEmpty() && cleanTable.isNotEmpty() && cleanDishes.isNotEmpty()) {
                "Les champs obligatoires du bon doivent être renseignés."
            }
            val docRef = db.collection("users").document(uid)
                .collection("orders").document(orderId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "ticketNumber" to cleanTicket,
                    "tableNumber" to cleanTable,
                    "station" to station.name,
                    "dishes" to cleanDishes,
                    "notes" to cleanNotes,
                    "priority" to priority.name,
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteOrder(orderId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/orders/$orderId"
        return try {
            val uid = requireUserId()
            require(orderId.isNotBlank()) { "Identifiant de bon invalide." }
            val docRef = db.collection("users").document(uid)
                .collection("orders").document(orderId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- HACCP LOGS CRUD ---

    suspend fun addHaccpLog(
        equipmentName: String,
        controlType: HaccpControlType,
        temperatureC: Double,
        correctiveAction: String?,
        operatorName: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/haccp_logs"
        return try {
            val uid = requireUserId()
            val cleanEquipment = equipmentName.trim().take(80)
            val cleanOperator = operatorName.trim().take(60).ifEmpty { "Chef" }
            val cleanAction = correctiveAction?.trim()?.takeIf { it.isNotEmpty() }?.take(250)
            require(cleanEquipment.isNotEmpty()) { "Le nom de l'équipement est requis." }
            require(temperatureC in -50.0..250.0) { "Température hors plage valide (-50 à 250 °C)." }

            val isCompliant = controlType.isTemperatureCompliant(temperatureC)
            val docRef = db.collection("users").document(uid).collection("haccp_logs").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "equipmentName" to cleanEquipment,
                "controlType" to controlType.name,
                "temperatureC" to temperatureC,
                "compliant" to isCompliant,
                "correctiveAction" to cleanAction,
                "operatorName" to cleanOperator,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateHaccpLog(
        logId: String,
        equipmentName: String,
        controlType: HaccpControlType,
        temperatureC: Double,
        correctiveAction: String?,
        operatorName: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/haccp_logs/$logId"
        return try {
            val uid = requireUserId()
            require(logId.isNotBlank()) { "Identifiant HACCP invalide." }
            val cleanEquipment = equipmentName.trim().take(80)
            val cleanOperator = operatorName.trim().take(60).ifEmpty { "Chef" }
            val cleanAction = (correctiveAction ?: "").trim().take(250)
            require(cleanEquipment.isNotEmpty()) { "Le nom de l'équipement est requis." }
            require(temperatureC in -50.0..250.0) { "Température hors plage valide." }

            val isCompliant = controlType.isTemperatureCompliant(temperatureC)
            val docRef = db.collection("users").document(uid).collection("haccp_logs").document(logId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "equipmentName" to cleanEquipment,
                    "controlType" to controlType.name,
                    "temperatureC" to temperatureC,
                    "compliant" to isCompliant,
                    "correctiveAction" to cleanAction,
                    "operatorName" to cleanOperator,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteHaccpLog(logId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/haccp_logs/$logId"
        return try {
            val uid = requireUserId()
            require(logId.isNotBlank()) { "Identifiant HACCP invalide." }
            val docRef = db.collection("users").document(uid).collection("haccp_logs").document(logId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- PREP TASKS CRUD ---

    suspend fun addPrepTask(
        title: String,
        station: PrepStation,
        quantityLabel: String,
        priority: PrepPriority
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/prep_tasks"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            val cleanQty = quantityLabel.trim().take(40).ifEmpty { "1 lot" }
            require(cleanTitle.isNotEmpty()) { "L'intitulé de la tâche est requis." }

            val docRef = db.collection("users").document(uid).collection("prep_tasks").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "station" to station.name,
                "quantityLabel" to cleanQty,
                "priority" to priority.name,
                "completed" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun togglePrepTask(taskId: String, completed: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/prep_tasks/$taskId"
        return try {
            val uid = requireUserId()
            require(taskId.isNotBlank()) { "Identifiant de tâche invalide." }
            val docRef = db.collection("users").document(uid).collection("prep_tasks").document(taskId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "completed" to completed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePrepTask(
        taskId: String,
        title: String,
        station: PrepStation,
        quantityLabel: String,
        priority: PrepPriority,
        completed: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/prep_tasks/$taskId"
        return try {
            val uid = requireUserId()
            require(taskId.isNotBlank()) { "Identifiant de tâche invalide." }
            val cleanTitle = title.trim().take(120)
            val cleanQty = quantityLabel.trim().take(40).ifEmpty { "1 lot" }
            require(cleanTitle.isNotEmpty()) { "L'intitulé de la tâche est requis." }

            val docRef = db.collection("users").document(uid).collection("prep_tasks").document(taskId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "title" to cleanTitle,
                    "station" to station.name,
                    "quantityLabel" to cleanQty,
                    "priority" to priority.name,
                    "completed" to completed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePrepTask(taskId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/prep_tasks/$taskId"
        return try {
            val uid = requireUserId()
            require(taskId.isNotBlank()) { "Identifiant de tâche invalide." }
            val docRef = db.collection("users").document(uid).collection("prep_tasks").document(taskId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- INVENTORY CRUD ---

    suspend fun addInventoryItem(
        name: String,
        category: InventoryCategory,
        quantity: Double,
        minThreshold: Double,
        unit: String,
        supplier: String?
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/inventory_items"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(100)
            val cleanUnit = unit.trim().take(20).ifEmpty { "unités" }
            val cleanSupplier = supplier?.trim()?.takeIf { it.isNotEmpty() }?.take(80)
            require(cleanName.isNotEmpty()) { "Le nom de l'article est requis." }
            require(quantity in 0.0..100000.0 && minThreshold in 0.0..100000.0) {
                "Les quantités doivent être positives."
            }

            val docRef = db.collection("users").document(uid).collection("inventory_items").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "category" to category.name,
                "quantity" to quantity,
                "minThreshold" to minThreshold,
                "unit" to cleanUnit,
                "supplier" to cleanSupplier,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun adjustInventoryQuantity(itemId: String, newQuantity: Double): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/inventory_items/$itemId"
        return try {
            val uid = requireUserId()
            require(itemId.isNotBlank()) { "Identifiant d'article invalide." }
            val clamped = newQuantity.coerceIn(0.0, 100000.0)
            val docRef = db.collection("users").document(uid).collection("inventory_items").document(itemId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "quantity" to clamped,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateInventoryItem(
        itemId: String,
        name: String,
        category: InventoryCategory,
        quantity: Double,
        minThreshold: Double,
        unit: String,
        supplier: String?
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/inventory_items/$itemId"
        return try {
            val uid = requireUserId()
            require(itemId.isNotBlank()) { "Identifiant d'article invalide." }
            val cleanName = name.trim().take(100)
            val cleanUnit = unit.trim().take(20).ifEmpty { "unités" }
            val cleanSupplier = (supplier ?: "").trim().take(80)
            require(cleanName.isNotEmpty()) { "Le nom de l'article est requis." }
            require(quantity in 0.0..100000.0 && minThreshold in 0.0..100000.0) {
                "Les quantités doivent être positives."
            }

            val docRef = db.collection("users").document(uid).collection("inventory_items").document(itemId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "name" to cleanName,
                    "category" to category.name,
                    "quantity" to quantity,
                    "minThreshold" to minThreshold,
                    "unit" to cleanUnit,
                    "supplier" to cleanSupplier,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteInventoryItem(itemId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/inventory_items/$itemId"
        return try {
            val uid = requireUserId()
            require(itemId.isNotBlank()) { "Identifiant d'article invalide." }
            val docRef = db.collection("users").document(uid).collection("inventory_items").document(itemId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- EXPLICIT STARTER SHIFT SEED (USER-TRIGGERED ONLY) ---

    suspend fun seedStarterShiftData(operatorName: String): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Connexion requise."))
        val userDoc = db.collection("users").document(uid)
        val cleanOperator = operatorName.trim().take(60).ifEmpty { "Chef de partie" }
        return try {
            val batch = db.batch()

            val orders = listOf(
                mapOf(
                    "userId" to uid,
                    "ticketNumber" to "#104",
                    "tableNumber" to "Table 12",
                    "station" to KitchenStation.CHAUD.name,
                    "dishes" to listOf("2x Magret de canard rôti", "1x Risotto aux cèpes"),
                    "notes" to "1 magret saignant, 1 à point — Sans arachide",
                    "priority" to OrderPriority.URGENT.name,
                    "status" to OrderStatus.EN_COURS.name,
                    "timestamp" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                mapOf(
                    "userId" to uid,
                    "ticketNumber" to "#105",
                    "tableNumber" to "Table 04",
                    "station" to KitchenStation.FROID.name,
                    "dishes" to listOf("2x Tartare de dorade royale", "1x Burrata truffée"),
                    "priority" to OrderPriority.NORMAL.name,
                    "status" to OrderStatus.EN_ATTENTE.name,
                    "timestamp" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                mapOf(
                    "userId" to uid,
                    "ticketNumber" to "#106",
                    "tableNumber" to "Table 08",
                    "station" to KitchenStation.PATISSERIE.name,
                    "dishes" to listOf("2x Paris-Brest praliné", "1x Mille-feuille vanille"),
                    "priority" to OrderPriority.NORMAL.name,
                    "status" to OrderStatus.PRET.name,
                    "timestamp" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            orders.forEach { payload ->
                batch.set(userDoc.collection("orders").document(), payload)
            }

            val haccpLogs = listOf(
                mapOf(
                    "userId" to uid,
                    "equipmentName" to "Chambre froide positive #1",
                    "controlType" to HaccpControlType.FROID_POSITIF.name,
                    "temperatureC" to 2.4,
                    "compliant" to true,
                    "operatorName" to cleanOperator,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                mapOf(
                    "userId" to uid,
                    "equipmentName" to "Chambre négative",
                    "controlType" to HaccpControlType.CONGELATION.name,
                    "temperatureC" to -19.2,
                    "compliant" to true,
                    "operatorName" to cleanOperator,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                mapOf(
                    "userId" to uid,
                    "equipmentName" to "Bain-marie sauces",
                    "controlType" to HaccpControlType.MAINTIEN_CHAUD.name,
                    "temperatureC" to 59.5,
                    "compliant" to false,
                    "correctiveAction" to "Thermostat remonté à 75 °C et remise en température immédiate",
                    "operatorName" to cleanOperator,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            haccpLogs.forEach { payload ->
                batch.set(userDoc.collection("haccp_logs").document(), payload)
            }

            val prepTasks = listOf(
                mapOf(
                    "userId" to uid,
                    "title" to "Réduction jus de veau corsé",
                    "station" to PrepStation.CHAUD.name,
                    "quantityLabel" to "5 L",
                    "priority" to PrepPriority.HAUTE.name,
                    "completed" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                mapOf(
                    "userId" to uid,
                    "title" to "Tailler brunoise échalotes & ciboulette",
                    "station" to PrepStation.FROID.name,
                    "quantityLabel" to "2 bacs GN",
                    "priority" to PrepPriority.NORMALE.name,
                    "completed" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                mapOf(
                    "userId" to uid,
                    "title" to "Pocher choux Paris-Brest",
                    "station" to PrepStation.PATISSERIE.name,
                    "quantityLabel" to "30 pièces",
                    "priority" to PrepPriority.HAUTE.name,
                    "completed" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            prepTasks.forEach { payload ->
                batch.set(userDoc.collection("prep_tasks").document(), payload)
            }

            val inventory = listOf(
                mapOf(
                    "userId" to uid,
                    "name" to "Beurre AOP Charentes-Poitou",
                    "category" to InventoryCategory.FRAIS.name,
                    "quantity" to 3.0,
                    "minThreshold" to 5.0,
                    "unit" to "kg",
                    "supplier" to "Crèmerie Val d'Or",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                mapOf(
                    "userId" to uid,
                    "name" to "Magret de canard fermier",
                    "category" to InventoryCategory.FRAIS.name,
                    "quantity" to 18.0,
                    "minThreshold" to 8.0,
                    "unit" to "pièces",
                    "supplier" to "Maison Sud-Ouest",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                mapOf(
                    "userId" to uid,
                    "name" to "Riz Carnaroli",
                    "category" to InventoryCategory.SEC.name,
                    "quantity" to 10.0,
                    "minThreshold" to 4.0,
                    "unit" to "kg",
                    "supplier" to "Épicerie Centrale",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            inventory.forEach { payload ->
                batch.set(userDoc.collection("inventory_items").document(), payload)
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid/seed")
            Result.failure(e)
        }
    }
}
