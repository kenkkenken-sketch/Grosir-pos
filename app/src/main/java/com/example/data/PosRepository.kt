package com.example.data

import android.content.Context
import com.example.R
import com.example.model.CartItem
import com.example.model.OrderLineItem
import com.example.model.OrderRecord
import com.example.model.PaymentMethod
import com.example.model.Product
import com.example.model.StoreSettings
import com.example.util.FormatUtils
import com.example.util.awaitTask
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlin.coroutines.cancellation.CancellationException

class PosRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Silakan masuk dengan Google terlebih dahulu.")
    }

    private fun productsCollection(uid: String) =
        db.collection("users").document(uid).collection("products")

    private fun ordersCollection(uid: String) =
        db.collection("users").document(uid).collection("orders")

    private fun settingsDoc(uid: String) =
        db.collection("users").document(uid).collection("settings").document("store")

    fun observeProducts(userId: String): Flow<List<Product>> = flow {
        require(userId.isNotBlank()) { "User ID cannot be blank" }
        val path = "users/$userId/products"
        emitAll(
            productsCollection(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Product::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.name.lowercase() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeOrders(userId: String): Flow<List<OrderRecord>> = flow {
        require(userId.isNotBlank()) { "User ID cannot be blank" }
        val path = "users/$userId/orders"
        emitAll(
            ordersCollection(userId)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        OrderRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeStoreSettings(userId: String): Flow<StoreSettings> = flow {
        require(userId.isNotBlank()) { "User ID cannot be blank" }
        val path = "users/$userId/settings/store"
        emitAll(
            settingsDoc(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            StoreSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: StoreSettings(id = "store", userId = userId)
                    } else {
                        StoreSettings(id = "store", userId = userId)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addProduct(product: Product): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/products"
        return try {
            val uid = requireUserId()
            require(product.name.trim().isNotEmpty()) { "Nama produk wajib diisi." }
            val docRef = productsCollection(uid).document()
            docPath = docRef.path
            docRef.set(product.toCreateMap(uid)).awaitTask()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun importProductsBatch(products: List<Product>): Result<Int> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/products"
        return try {
            val uid = requireUserId()
            val validProducts = products.filter { it.name.trim().isNotEmpty() }
            if (validProducts.isEmpty()) {
                return Result.failure(IllegalArgumentException("Tidak ada produk valid untuk diimpor."))
            }
            path = "users/$uid/products"
            val chunks = validProducts.chunked(350)
            for (chunk in chunks) {
                val batch = db.batch()
                for (item in chunk) {
                    val ref = productsCollection(uid).document()
                    batch.set(ref, item.toCreateMap(uid))
                }
                batch.commit().awaitTask()
            }
            Result.success(validProducts.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProduct(product: Product): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/products/${product.id}"
        return try {
            val uid = requireUserId()
            require(product.id.isNotBlank()) { "ID produk tidak boleh kosong." }
            require(product.name.trim().isNotEmpty()) { "Nama produk wajib diisi." }
            val docRef = productsCollection(uid).document(product.id)
            docPath = docRef.path
            docRef.update(product.toUpdateMap()).awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun adjustStock(productId: String, newStock: Long): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/products/$productId"
        return try {
            val uid = requireUserId()
            require(productId.isNotBlank()) { "ID produk tidak valid." }
            val boundedStock = newStock.coerceIn(0L, 1_000_000L)
            val docRef = productsCollection(uid).document(productId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "stock" to boundedStock,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(productId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/products/$productId"
        return try {
            val uid = requireUserId()
            require(productId.isNotBlank()) { "ID produk tidak valid." }
            val docRef = productsCollection(uid).document(productId)
            docPath = docRef.path
            docRef.delete().awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun completeOrder(
        cartItems: List<CartItem>,
        customerName: String,
        paymentMethod: PaymentMethod,
        discount: Long,
        paidAmount: Long
    ): Result<OrderRecord> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/orders"
        return try {
            val uid = requireUserId()
            require(cartItems.isNotEmpty()) { "Keranjang masih kosong." }
            require(cartItems.size <= 50) { "Maksimal 50 jenis produk dalam 1 transaksi." }

            for (cartItem in cartItems) {
                require(cartItem.quantity > 0) { "Jumlah item harus lebih dari 0." }
                require(cartItem.quantity <= cartItem.product.stock) {
                    "Stok ${cartItem.product.name} tidak mencukupi (tersisa ${cartItem.product.stock})."
                }
            }

            val subtotal = cartItems.sumOf { it.lineSubtotal }
            val safeDiscount = discount.coerceIn(0L, subtotal)
            val totalAmount = (subtotal - safeDiscount).coerceAtLeast(0L)
            val totalCost = cartItems.sumOf { it.lineCost }
            val totalProfit = totalAmount - totalCost
            val safePaid = paidAmount.coerceAtLeast(totalAmount)
            val changeAmount = (safePaid - totalAmount).coerceAtLeast(0L)
            val totalItemsCount = cartItems.sumOf { it.quantity.toLong() }

            val lineItems = cartItems.map { ci ->
                OrderLineItem(
                    productId = ci.product.id,
                    productName = ci.product.name,
                    provider = ci.product.provider,
                    category = ci.product.categoryEnum.name,
                    quantity = ci.quantity.toLong(),
                    unitCost = ci.product.costPrice,
                    unitPrice = ci.unitPrice,
                    wholesaleApplied = ci.wholesaleApplied,
                    lineSubtotal = ci.lineSubtotal,
                    lineProfit = ci.lineProfit
                )
            }

            val orderRef = ordersCollection(uid).document()
            docPath = orderRef.path
            val receiptNum = FormatUtils.generateReceiptNumber()
            val dayKey = FormatUtils.todayDayKey()
            val monthKey = FormatUtils.currentMonthKey()

            val order = OrderRecord(
                id = orderRef.id,
                userId = uid,
                receiptNumber = receiptNum,
                customerName = customerName.trim(),
                paymentMethod = paymentMethod.name,
                items = lineItems,
                subtotal = subtotal,
                discount = safeDiscount,
                totalAmount = totalAmount,
                totalCost = totalCost,
                totalProfit = totalProfit,
                paidAmount = safePaid,
                changeAmount = changeAmount,
                totalItemsCount = totalItemsCount,
                orderDayKey = dayKey,
                orderMonthKey = monthKey,
                createdAt = com.google.firebase.Timestamp.now()
            )

            val batch = db.batch()
            batch.set(orderRef, order.toCreateMap(uid))

            for (cartItem in cartItems) {
                val productRef = productsCollection(uid).document(cartItem.product.id)
                batch.update(
                    productRef,
                    mapOf(
                        "stock" to FieldValue.increment(-cartItem.quantity.toLong()),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().awaitTask()
            Result.success(order)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteOrder(orderId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/orders/$orderId"
        return try {
            val uid = requireUserId()
            require(orderId.isNotBlank()) { "ID transaksi tidak valid." }
            val docRef = ordersCollection(uid).document(orderId)
            docPath = docRef.path
            docRef.delete().awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveStoreSettings(settings: StoreSettings): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/settings/store"
        return try {
            val uid = requireUserId()
            val docRef = settingsDoc(uid)
            docPath = docRef.path
            val existingSnap = docRef.get().awaitTask()
            if (existingSnap.exists()) {
                docRef.update(settings.toUpdateMap()).awaitTask()
            } else {
                docRef.set(settings.toCreateMap(uid)).awaitTask()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
