package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class VoucherCategory(val label: String, val shortLabel: String) {
    HARIAN("Harian", "Harian"),
    MINGGUAN("Mingguan", "Mingguan"),
    BULANAN("Bulanan", "Bulanan");

    companion object {
        fun fromRaw(raw: String?): VoucherCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BULANAN
    }
}

enum class PaymentMethod(val label: String) {
    TUNAI("Tunai"),
    QRIS("QRIS"),
    TRANSFER("Transfer"),
    TEMPO("Tempo");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: TUNAI
    }
}

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val provider: String = "Lainnya",
    val category: String = VoucherCategory.BULANAN.name,
    val sku: String = "",
    val costPrice: Long = 0L,
    val sellPrice: Long = 0L,
    val wholesalePrice: Long = 0L,
    val wholesaleMinQty: Long = 10L,
    val stock: Long = 0L,
    val lowStockThreshold: Long = 10L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: VoucherCategory
        get() = VoucherCategory.fromRaw(category)

    val isLowStock: Boolean
        get() = stock <= lowStockThreshold

    val isOutOfStock: Boolean
        get() = stock <= 0L

    fun hasWholesaleTier(): Boolean =
        wholesalePrice > 0L && wholesalePrice < sellPrice && wholesaleMinQty >= 1L

    fun effectiveUnitPrice(qty: Int): Long {
        return if (hasWholesaleTier() && qty >= wholesaleMinQty) {
            wholesalePrice
        } else {
            sellPrice
        }
    }

    fun toCreateMap(ownerUid: String): Map<String, Any> = mapOf(
        "userId" to ownerUid,
        "name" to name.trim().take(120),
        "provider" to provider.trim().ifBlank { "Lainnya" }.take(40),
        "category" to VoucherCategory.fromRaw(category).name,
        "sku" to sku.trim().take(40),
        "costPrice" to costPrice.coerceIn(0L, 100_000_000L),
        "sellPrice" to sellPrice.coerceIn(0L, 100_000_000L),
        "wholesalePrice" to wholesalePrice.coerceIn(0L, 100_000_000L),
        "wholesaleMinQty" to wholesaleMinQty.coerceIn(1L, 100_000L),
        "stock" to stock.coerceIn(0L, 1_000_000L),
        "lowStockThreshold" to lowStockThreshold.coerceIn(0L, 100_000L),
        "active" to active,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "name" to name.trim().take(120),
        "provider" to provider.trim().ifBlank { "Lainnya" }.take(40),
        "category" to VoucherCategory.fromRaw(category).name,
        "sku" to sku.trim().take(40),
        "costPrice" to costPrice.coerceIn(0L, 100_000_000L),
        "sellPrice" to sellPrice.coerceIn(0L, 100_000_000L),
        "wholesalePrice" to wholesalePrice.coerceIn(0L, 100_000_000L),
        "wholesaleMinQty" to wholesaleMinQty.coerceIn(1L, 100_000L),
        "stock" to stock.coerceIn(0L, 1_000_000L),
        "lowStockThreshold" to lowStockThreshold.coerceIn(0L, 100_000L),
        "active" to active,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class OrderLineItem(
    val productId: String = "",
    val productName: String = "",
    val provider: String = "",
    val category: String = VoucherCategory.BULANAN.name,
    val quantity: Long = 0L,
    val unitCost: Long = 0L,
    val unitPrice: Long = 0L,
    val wholesaleApplied: Boolean = false,
    val lineSubtotal: Long = 0L,
    val lineProfit: Long = 0L
) {
    fun toMap(): Map<String, Any> = mapOf(
        "productId" to productId,
        "productName" to productName,
        "provider" to provider,
        "category" to category,
        "quantity" to quantity,
        "unitCost" to unitCost,
        "unitPrice" to unitPrice,
        "wholesaleApplied" to wholesaleApplied,
        "lineSubtotal" to lineSubtotal,
        "lineProfit" to lineProfit
    )
}

@Keep
@IgnoreExtraProperties
data class OrderRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val receiptNumber: String = "",
    val customerName: String = "",
    val paymentMethod: String = PaymentMethod.TUNAI.name,
    val items: List<OrderLineItem> = emptyList(),
    val subtotal: Long = 0L,
    val discount: Long = 0L,
    val totalAmount: Long = 0L,
    val totalCost: Long = 0L,
    val totalProfit: Long = 0L,
    val paidAmount: Long = 0L,
    val changeAmount: Long = 0L,
    val totalItemsCount: Long = 0L,
    val orderDayKey: String = "",
    val orderMonthKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val paymentMethodEnum: PaymentMethod
        get() = PaymentMethod.fromRaw(paymentMethod)

    fun toCreateMap(ownerUid: String): Map<String, Any> = mapOf(
        "userId" to ownerUid,
        "receiptNumber" to receiptNumber.trim().take(40),
        "customerName" to customerName.trim().take(80),
        "paymentMethod" to PaymentMethod.fromRaw(paymentMethod).name,
        "items" to items.take(50).map { it.toMap() },
        "subtotal" to subtotal.coerceIn(0L, 1_000_000_000L),
        "discount" to discount.coerceIn(0L, 1_000_000_000L),
        "totalAmount" to totalAmount.coerceIn(0L, 1_000_000_000L),
        "totalCost" to totalCost.coerceIn(0L, 1_000_000_000L),
        "totalProfit" to totalProfit.coerceIn(-1_000_000_000L, 1_000_000_000L),
        "paidAmount" to paidAmount.coerceIn(0L, 1_000_000_000L),
        "changeAmount" to changeAmount.coerceIn(0L, 1_000_000_000L),
        "totalItemsCount" to totalItemsCount.coerceIn(1L, 1_000_000L),
        "orderDayKey" to orderDayKey.take(10),
        "orderMonthKey" to orderMonthKey.take(7),
        "createdAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class StoreSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val storeName: String = "Toko Voucher Grosir",
    val storePhone: String = "",
    val storeAddress: String = "",
    val receiptFooter: String = "Terima kasih telah berbelanja!",
    val defaultLowStockThreshold: Long = 10L,
    val defaultMarginPercent: Long = 10L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(ownerUid: String): Map<String, Any> = mapOf(
        "userId" to ownerUid,
        "storeName" to storeName.trim().ifBlank { "Toko Voucher Grosir" }.take(80),
        "storePhone" to storePhone.trim().take(30),
        "storeAddress" to storeAddress.trim().take(160),
        "receiptFooter" to receiptFooter.trim().take(160),
        "defaultLowStockThreshold" to defaultLowStockThreshold.coerceIn(0L, 10_000L),
        "defaultMarginPercent" to defaultMarginPercent.coerceIn(0L, 500L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "storeName" to storeName.trim().ifBlank { "Toko Voucher Grosir" }.take(80),
        "storePhone" to storePhone.trim().take(30),
        "storeAddress" to storeAddress.trim().take(160),
        "receiptFooter" to receiptFooter.trim().take(160),
        "defaultLowStockThreshold" to defaultLowStockThreshold.coerceIn(0L, 10_000L),
        "defaultMarginPercent" to defaultMarginPercent.coerceIn(0L, 500L),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

data class CartItem(
    val product: Product,
    val quantity: Int
) {
    val wholesaleApplied: Boolean
        get() = product.hasWholesaleTier() && quantity >= product.wholesaleMinQty

    val unitPrice: Long
        get() = product.effectiveUnitPrice(quantity)

    val lineSubtotal: Long
        get() = unitPrice * quantity

    val lineCost: Long
        get() = product.costPrice * quantity

    val lineProfit: Long
        get() = lineSubtotal - lineCost

    val wholesaleSavings: Long
        get() = if (wholesaleApplied) (product.sellPrice - product.wholesalePrice) * quantity else 0L
}

data class CartSummary(
    val items: List<CartItem> = emptyList(),
    val subtotal: Long = 0L,
    val discount: Long = 0L,
    val totalAmount: Long = 0L,
    val totalCost: Long = 0L,
    val estimatedProfit: Long = 0L,
    val totalQty: Int = 0,
    val totalWholesaleSavings: Long = 0L
) {
    val marginPercent: Double
        get() = if (totalAmount > 0L) (estimatedProfit.toDouble() / totalAmount.toDouble()) * 100.0 else 0.0
}

data class ParsedProductDraft(
    val tempId: String,
    val name: String,
    val provider: String,
    val category: VoucherCategory,
    val sku: String,
    val costPrice: Long,
    val sellPrice: Long,
    val wholesalePrice: Long,
    val wholesaleMinQty: Long,
    val stock: Long,
    val lowStockThreshold: Long
) {
    val estimatedUnitProfit: Long
        get() = sellPrice - costPrice

    fun toProduct(userId: String): Product = Product(
        userId = userId,
        name = name,
        provider = provider,
        category = category.name,
        sku = sku,
        costPrice = costPrice,
        sellPrice = sellPrice,
        wholesalePrice = wholesalePrice,
        wholesaleMinQty = wholesaleMinQty,
        stock = stock,
        lowStockThreshold = lowStockThreshold,
        active = true
    )
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
