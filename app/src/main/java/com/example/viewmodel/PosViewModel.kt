package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PosRepository
import com.example.model.CartItem
import com.example.model.CartSummary
import com.example.model.OrderRecord
import com.example.model.ParsedProductDraft
import com.example.model.PaymentMethod
import com.example.model.Product
import com.example.model.StoreSettings
import com.example.model.UiState
import com.example.model.VoucherCategory
import com.example.util.FormatUtils
import com.example.util.VoucherImportParser
import com.example.util.WebCatalogFetcher
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException

enum class StokFilter(val label: String) {
    ALL("Semua"),
    LOW_STOCK("Stok Menipis"),
    OUT_OF_STOCK("Habis")
}

enum class ReportPeriod(val label: String) {
    HARIAN("Harian"),
    BULANAN("Bulanan")
}

data class ChartBarPoint(
    val label: String,
    val profit: Long,
    val revenue: Long
)

data class CategoryReportStat(
    val category: VoucherCategory,
    val qtySold: Long,
    val revenue: Long,
    val profit: Long
)

data class TopVoucherStat(
    val name: String,
    val provider: String,
    val qtySold: Long,
    val revenue: Long,
    val profit: Long
)

data class ReportMetrics(
    val period: ReportPeriod,
    val periodLabel: String,
    val totalRevenue: Long,
    val totalCost: Long,
    val totalProfit: Long,
    val marginPercent: Double,
    val orderCount: Int,
    val itemsSoldCount: Long,
    val categoryStats: List<CategoryReportStat>,
    val chartBars: List<ChartBarPoint>,
    val topVouchers: List<TopVoucherStat>,
    val orders: List<OrderRecord>
)

class PosViewModel(
    private val repository: PosRepository,
    private val currentUserId: String
) : ViewModel() {

    val productsState: StateFlow<UiState<List<Product>>> = repository.observeProducts(currentUserId)
        .map<List<Product>, UiState<List<Product>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing products", rootError)
            emit(UiState.Error(rootError.message ?: "Gagal memuat katalog produk"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val ordersState: StateFlow<UiState<List<OrderRecord>>> = repository.observeOrders(currentUserId)
        .map<List<OrderRecord>, UiState<List<OrderRecord>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing orders", rootError)
            emit(UiState.Error(rootError.message ?: "Gagal memuat riwayat transaksi"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val settingsState: StateFlow<StoreSettings> = repository.observeStoreSettings(currentUserId)
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing store settings", error)
            emit(StoreSettings(id = "store", userId = currentUserId))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = StoreSettings(id = "store", userId = currentUserId)
        )

    // Low-stock tracking & automatic notification trigger
    val lowStockProducts: StateFlow<List<Product>> = productsState
        .map { state ->
            when (state) {
                is UiState.Success -> state.data.filter { it.active && it.isLowStock }
                    .sortedBy { it.stock }
                else -> emptyList()
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    private val _lowStockAlertEvents = MutableSharedFlow<List<Product>>(extraBufferCapacity = 4)
    val lowStockAlertEvents: SharedFlow<List<Product>> = _lowStockAlertEvents.asSharedFlow()
    private var lastAlertSignature: String = ""

    // Kasir filters
    private val _kasirSearch = MutableStateFlow("")
    val kasirSearch = _kasirSearch.asStateFlow()

    private val _kasirCategory = MutableStateFlow<VoucherCategory?>(null)
    val kasirCategory = _kasirCategory.asStateFlow()

    private val _kasirProvider = MutableStateFlow<String?>(null)
    val kasirProvider = _kasirProvider.asStateFlow()

    // Stok filters
    private val _stokSearch = MutableStateFlow("")
    val stokSearch = _stokSearch.asStateFlow()

    private val _stokFilter = MutableStateFlow(StokFilter.ALL)
    val stokFilter = _stokFilter.asStateFlow()

    private val _stokCategory = MutableStateFlow<VoucherCategory?>(null)
    val stokCategory = _stokCategory.asStateFlow()

    // Cart & Checkout state
    private val _cartQuantities = MutableStateFlow<Map<String, Int>>(emptyMap())
    private val _discountAmount = MutableStateFlow(0L)
    val discountAmount = _discountAmount.asStateFlow()

    private val _customerName = MutableStateFlow("")
    val customerName = _customerName.asStateFlow()

    private val _paymentMethod = MutableStateFlow(PaymentMethod.TUNAI)
    val paymentMethod = _paymentMethod.asStateFlow()

    private val _isCheckingOut = MutableStateFlow(false)
    val isCheckingOut = _isCheckingOut.asStateFlow()

    val cartSummary: StateFlow<CartSummary> = combine(
        productsState,
        _cartQuantities,
        _discountAmount
    ) { prodState, quantities, discount ->
        val productsMap = when (prodState) {
            is UiState.Success -> prodState.data.associateBy { it.id }
            else -> emptyMap()
        }
        val items = quantities.mapNotNull { (productId, qty) ->
            val product = productsMap[productId] ?: return@mapNotNull null
            val validQty = qty.coerceAtMost(product.stock.toInt().coerceAtLeast(0))
            if (validQty <= 0) null else CartItem(product, validQty)
        }.sortedBy { it.product.name.lowercase() }

        val subtotal = items.sumOf { it.lineSubtotal }
        val safeDiscount = discount.coerceIn(0L, subtotal)
        val totalAmount = (subtotal - safeDiscount).coerceAtLeast(0L)
        val totalCost = items.sumOf { it.lineCost }
        val estimatedProfit = totalAmount - totalCost
        val totalQty = items.sumOf { it.quantity }
        val totalSavings = items.sumOf { it.wholesaleSavings }

        CartSummary(
            items = items,
            subtotal = subtotal,
            discount = safeDiscount,
            totalAmount = totalAmount,
            totalCost = totalCost,
            estimatedProfit = estimatedProfit,
            totalQty = totalQty,
            totalWholesaleSavings = totalSavings
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = CartSummary()
    )

    // Importer state
    private val _importUrl = MutableStateFlow("")
    val importUrl = _importUrl.asStateFlow()

    private val _importRawText = MutableStateFlow("")
    val importRawText = _importRawText.asStateFlow()

    private val _parsedDrafts = MutableStateFlow<List<ParsedProductDraft>>(emptyList())
    val parsedDrafts = _parsedDrafts.asStateFlow()

    private val _isFetchingWeb = MutableStateFlow(false)
    val isFetchingWeb = _isFetchingWeb.asStateFlow()

    private val _isImportingBatch = MutableStateFlow(false)
    val isImportingBatch = _isImportingBatch.asStateFlow()

    private val _importError = MutableStateFlow<String?>(null)
    val importError = _importError.asStateFlow()

    // Reports state
    private val _reportPeriod = MutableStateFlow(ReportPeriod.HARIAN)
    val reportPeriod = _reportPeriod.asStateFlow()

    private val _selectedDayKey = MutableStateFlow(FormatUtils.todayDayKey())
    val selectedDayKey = _selectedDayKey.asStateFlow()

    private val _selectedMonthKey = MutableStateFlow(FormatUtils.currentMonthKey())
    val selectedMonthKey = _selectedMonthKey.asStateFlow()

    val reportMetrics: StateFlow<ReportMetrics> = combine(
        ordersState,
        _reportPeriod,
        _selectedDayKey,
        _selectedMonthKey
    ) { state, period, dayKey, monthKey ->
        val allOrders = (state as? UiState.Success)?.data ?: emptyList()
        buildReportMetrics(allOrders, period, dayKey, monthKey)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = buildReportMetrics(emptyList(), ReportPeriod.HARIAN, FormatUtils.todayDayKey(), FormatUtils.currentMonthKey())
    )

    // Active receipt modal (customer-only view without profit)
    private val _activeReceiptOrder = MutableStateFlow<OrderRecord?>(null)
    val activeReceiptOrder = _activeReceiptOrder.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    init {
        viewModelScope.launch {
            lowStockProducts.collect { lowItems ->
                if (lowItems.isNotEmpty()) {
                    val sig = lowItems.joinToString(",") { "${it.id}:${it.stock}" }
                    if (sig != lastAlertSignature) {
                        lastAlertSignature = sig
                        _lowStockAlertEvents.tryEmit(lowItems)
                    }
                } else {
                    lastAlertSignature = ""
                }
            }
        }
    }

    // --- Filter Setters ---
    fun setKasirSearch(q: String) { _kasirSearch.value = q }
    fun setKasirCategory(cat: VoucherCategory?) { _kasirCategory.value = cat }
    fun setKasirProvider(provider: String?) { _kasirProvider.value = provider }

    fun setStokSearch(q: String) { _stokSearch.value = q }
    fun setStokFilter(filter: StokFilter) { _stokFilter.value = filter }
    fun setStokCategory(cat: VoucherCategory?) { _stokCategory.value = cat }

    // --- Cart Operations ---
    fun addToCart(product: Product, delta: Int = 1) {
        if (product.stock <= 0L) {
            _snackbarMessages.tryEmit("Stok ${product.name} sedang habis!")
            return
        }
        val current = _cartQuantities.value[product.id] ?: 0
        val maxStock = product.stock.toInt().coerceAtLeast(0)
        val next = (current + delta).coerceIn(0, maxStock)
        if (next == current && delta > 0) {
            _snackbarMessages.tryEmit("Maksimal stok ${product.name} tercapai ($maxStock pcs)")
            return
        }
        _cartQuantities.value = if (next == 0) {
            _cartQuantities.value - product.id
        } else {
            _cartQuantities.value + (product.id to next)
        }
    }

    fun setCartQty(product: Product, qty: Int) {
        val maxStock = product.stock.toInt().coerceAtLeast(0)
        val clamped = qty.coerceIn(0, maxStock)
        _cartQuantities.value = if (clamped == 0) {
            _cartQuantities.value - product.id
        } else {
            _cartQuantities.value + (product.id to clamped)
        }
    }

    fun removeFromCart(productId: String) {
        _cartQuantities.value = _cartQuantities.value - productId
    }

    fun clearCart() {
        _cartQuantities.value = emptyMap()
        _discountAmount.value = 0L
        _customerName.value = ""
        _paymentMethod.value = PaymentMethod.TUNAI
    }

    fun setDiscountAmount(amount: Long) { _discountAmount.value = amount.coerceAtLeast(0L) }
    fun setCustomerName(name: String) { _customerName.value = name }
    fun setPaymentMethod(method: PaymentMethod) { _paymentMethod.value = method }

    fun submitOrder(paidAmount: Long) {
        val summary = cartSummary.value
        if (summary.items.isEmpty() || _isCheckingOut.value) return
        viewModelScope.launch {
            _isCheckingOut.value = true
            val result = repository.completeOrder(
                cartItems = summary.items,
                customerName = _customerName.value,
                paymentMethod = _paymentMethod.value,
                discount = summary.discount,
                paidAmount = paidAmount
            )
            _isCheckingOut.value = false
            result.onSuccess { completedOrder ->
                clearCart()
                _activeReceiptOrder.value = completedOrder
                _snackbarMessages.tryEmit("Transaksi berhasil! Laba tercatat: ${FormatUtils.formatRupiah(completedOrder.totalProfit)}")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.localizedMessage ?: "Gagal memproses pesanan")
            }
        }
    }

    fun openReceipt(order: OrderRecord) {
        _activeReceiptOrder.value = order
    }

    fun dismissReceipt() {
        _activeReceiptOrder.value = null
    }

    // --- Product & Stock CRUD ---
    fun saveProduct(existingId: String?, product: Product, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            val result = if (existingId.isNullOrBlank()) {
                repository.addProduct(product).map { Unit }
            } else {
                repository.updateProduct(product.copy(id = existingId))
            }
            result.onSuccess {
                _snackbarMessages.tryEmit(
                    if (existingId.isNullOrBlank()) "Produk ditambahkan" else "Produk diperbarui"
                )
                onSuccess()
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.localizedMessage ?: "Gagal menyimpan produk")
            }
        }
    }

    fun adjustProductStock(product: Product, delta: Long) {
        val next = (product.stock + delta).coerceAtLeast(0L)
        viewModelScope.launch {
            repository.adjustStock(product.id, next)
                .onSuccess {
                    _snackbarMessages.tryEmit("Stok ${product.name} diperbarui: $next pcs")
                }
                .onFailure { err ->
                    _snackbarMessages.tryEmit(err.localizedMessage ?: "Gagal update stok")
                }
        }
    }

    fun setProductStock(product: Product, exactStock: Long) {
        viewModelScope.launch {
            repository.adjustStock(product.id, exactStock.coerceAtLeast(0L))
                .onSuccess {
                    _snackbarMessages.tryEmit("Stok ${product.name} diset ke $exactStock pcs")
                }
                .onFailure { err ->
                    _snackbarMessages.tryEmit(err.localizedMessage ?: "Gagal update stok")
                }
        }
    }

    fun deleteProduct(product: Product) {
        viewModelScope.launch {
            repository.deleteProduct(product.id)
                .onSuccess {
                    removeFromCart(product.id)
                    _snackbarMessages.tryEmit("${product.name} dihapus")
                }
                .onFailure { err ->
                    _snackbarMessages.tryEmit(err.localizedMessage ?: "Gagal menghapus produk")
                }
        }
    }

    fun deleteOrder(order: OrderRecord) {
        viewModelScope.launch {
            repository.deleteOrder(order.id)
                .onSuccess {
                    _snackbarMessages.tryEmit("Transaksi ${order.receiptNumber} dihapus")
                }
                .onFailure { err ->
                    _snackbarMessages.tryEmit(err.localizedMessage ?: "Gagal menghapus transaksi")
                }
        }
    }

    // --- Web & Clipboard Import ---
    fun setImportUrl(url: String) {
        _importUrl.value = url
        _importError.value = null
    }

    fun setImportRawText(text: String) {
        _importRawText.value = text
        _importError.value = null
    }

    fun fetchAndParseFromWeb() {
        val url = _importUrl.value.trim()
        if (url.isBlank()) {
            _importError.value = "Masukkan URL halaman web, CSV, atau JSON supplier terlebih dahulu."
            return
        }
        viewModelScope.launch {
            _isFetchingWeb.value = true
            _importError.value = null
            val res = WebCatalogFetcher.fetchUrlContent(url)
            _isFetchingWeb.value = false
            res.onSuccess { body ->
                _importRawText.value = body.take(25_000)
                val settings = settingsState.value
                val parsed = VoucherImportParser.parse(
                    rawInput = body,
                    defaultMarginPercent = settings.defaultMarginPercent,
                    defaultLowStockThreshold = settings.defaultLowStockThreshold
                )
                _parsedDrafts.value = parsed
                if (parsed.isEmpty()) {
                    _importError.value = "Halaman web berhasil diakses, namun tidak ditemukan format daftar produk & harga."
                }
            }.onFailure { err ->
                _importError.value = err.localizedMessage ?: "Gagal mengambil data dari URL"
            }
        }
    }

    fun parseFromRawText() {
        val raw = _importRawText.value
        if (raw.isBlank()) {
            _importError.value = "Tempel daftar harga voucher terlebih dahulu."
            return
        }
        val settings = settingsState.value
        val parsed = VoucherImportParser.parse(
            rawInput = raw,
            defaultMarginPercent = settings.defaultMarginPercent,
            defaultLowStockThreshold = settings.defaultLowStockThreshold
        )
        _parsedDrafts.value = parsed
        if (parsed.isEmpty()) {
            _importError.value = "Format teks tidak dikenali. Contoh: 'Telkomsel 3GB 3H | 9500 | 11000 | 50' atau 'XL 7GB 7 Hari Modal 18.000 Jual 20.500'"
        } else {
            _importError.value = null
        }
    }

    fun loadSampleImportTemplate() {
        val sample = """
            Telkomsel 1.5GB 1 Hari | 4500 | 6000 | 5500 | 40
            Telkomsel 3GB 3 Hari | 8500 | 10500 | 9800 | 35
            Indosat Freedom 5GB 7 Hari | 15000 | 17500 | 16500 | 25
            XL Xtra Mini 7GB 7 Hari | 18500 | 21000 | 19800 | 30
            Axis Aigo 12GB 30 Hari | 29000 | 33000 | 31000 | 20
            Tri Happy 20GB 30 Hari | 41000 | 46000 | 43500 | 15
            Smartfren Unlimited 30 Hari | 54000 | 60000 | 57500 | 8
        """.trimIndent()
        _importRawText.value = sample
        parseFromRawText()
    }

    fun updateDraft(updated: ParsedProductDraft) {
        _parsedDrafts.value = _parsedDrafts.value.map {
            if (it.tempId == updated.tempId) updated else it
        }
    }

    fun removeDraft(tempId: String) {
        _parsedDrafts.value = _parsedDrafts.value.filterNot { it.tempId == tempId }
    }

    fun clearImportState() {
        _importUrl.value = ""
        _importRawText.value = ""
        _parsedDrafts.value = emptyList()
        _importError.value = null
    }

    fun commitImportedDrafts(onSuccess: (Int) -> Unit) {
        val drafts = _parsedDrafts.value
        if (drafts.isEmpty() || _isImportingBatch.value) return
        viewModelScope.launch {
            _isImportingBatch.value = true
            val products = drafts.map { it.toProduct(currentUserId) }
            val result = repository.importProductsBatch(products)
            _isImportingBatch.value = false
            result.onSuccess { count ->
                clearImportState()
                _snackbarMessages.tryEmit("$count produk berhasil diimpor & dikategorikan!")
                onSuccess(count)
            }.onFailure { err ->
                _importError.value = err.localizedMessage ?: "Gagal menyimpan produk impor"
            }
        }
    }

    // --- Reports ---
    fun setReportPeriod(period: ReportPeriod) { _reportPeriod.value = period }
    fun shiftSelectedDay(delta: Int) {
        _selectedDayKey.value = FormatUtils.shiftDayKey(_selectedDayKey.value, delta)
    }
    fun shiftSelectedMonth(delta: Int) {
        _selectedMonthKey.value = FormatUtils.shiftMonthKey(_selectedMonthKey.value, delta)
    }
    fun resetReportToCurrent() {
        _selectedDayKey.value = FormatUtils.todayDayKey()
        _selectedMonthKey.value = FormatUtils.currentMonthKey()
    }

    // --- Store Settings ---
    fun saveStoreSettings(settings: StoreSettings, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveStoreSettings(settings)
                .onSuccess {
                    _snackbarMessages.tryEmit("Pengaturan toko disimpan")
                    onSuccess()
                }
                .onFailure { err ->
                    _snackbarMessages.tryEmit(err.localizedMessage ?: "Gagal menyimpan pengaturan")
                }
        }
    }

    private fun buildReportMetrics(
        allOrders: List<OrderRecord>,
        period: ReportPeriod,
        dayKey: String,
        monthKey: String
    ): ReportMetrics {
        val filtered = when (period) {
            ReportPeriod.HARIAN -> allOrders.filter { it.orderDayKey == dayKey }
            ReportPeriod.BULANAN -> allOrders.filter { it.orderMonthKey == monthKey }
        }

        val totalRevenue = filtered.sumOf { it.totalAmount }
        val totalCost = filtered.sumOf { it.totalCost }
        val totalProfit = filtered.sumOf { it.totalProfit }
        val marginPercent = if (totalRevenue > 0L) {
            (totalProfit.toDouble() / totalRevenue.toDouble()) * 100.0
        } else 0.0
        val itemsSoldCount = filtered.sumOf { it.totalItemsCount }

        // Category breakdown (Harian / Mingguan / Bulanan vouchers)
        val catMap = mutableMapOf<VoucherCategory, Triple<Long, Long, Long>>()
        for (cat in VoucherCategory.entries) {
            catMap[cat] = Triple(0L, 0L, 0L)
        }
        val voucherAgg = mutableMapOf<String, TopVoucherStat>()

        for (order in filtered) {
            val orderRatio = if (order.subtotal > 0L) {
                order.totalAmount.toDouble() / order.subtotal.toDouble()
            } else 1.0

            for (line in order.items) {
                val cat = VoucherCategory.fromRaw(line.category)
                val adjustedRev = (line.lineSubtotal * orderRatio).toLong()
                val adjustedProfit = adjustedRev - (line.unitCost * line.quantity)

                val prevCat = catMap[cat] ?: Triple(0L, 0L, 0L)
                catMap[cat] = Triple(
                    prevCat.first + line.quantity,
                    prevCat.second + adjustedRev,
                    prevCat.third + adjustedProfit
                )

                val prevVoucher = voucherAgg[line.productName]
                voucherAgg[line.productName] = TopVoucherStat(
                    name = line.productName,
                    provider = line.provider,
                    qtySold = (prevVoucher?.qtySold ?: 0L) + line.quantity,
                    revenue = (prevVoucher?.revenue ?: 0L) + adjustedRev,
                    profit = (prevVoucher?.profit ?: 0L) + adjustedProfit
                )
            }
        }

        val categoryStats = VoucherCategory.entries.map { cat ->
            val triple = catMap[cat] ?: Triple(0L, 0L, 0L)
            CategoryReportStat(
                category = cat,
                qtySold = triple.first,
                revenue = triple.second,
                profit = triple.third
            )
        }

        val topVouchers = voucherAgg.values
            .sortedByDescending { it.profit }
            .take(5)

        val chartBars = when (period) {
            ReportPeriod.HARIAN -> {
                // Group into 4-hour time buckets across the day: 00-04, 04-08, 08-12, 12-16, 16-20, 20-24
                val buckets = Array(6) { 0L to 0L }
                val cal = Calendar.getInstance()
                for (order in filtered) {
                    val date = order.createdAt?.toDate() ?: continue
                    cal.time = date
                    val hour = cal.get(Calendar.HOUR_OF_DAY)
                    val idx = (hour / 4).coerceIn(0, 5)
                    val prev = buckets[idx]
                    buckets[idx] = (prev.first + order.totalProfit) to (prev.second + order.totalAmount)
                }
                val labels = listOf("00-04", "04-08", "08-12", "12-16", "16-20", "20-24")
                labels.mapIndexed { idx, lbl ->
                    ChartBarPoint(lbl, buckets[idx].first, buckets[idx].second)
                }
            }
            ReportPeriod.BULANAN -> {
                // Group by day of month in 5-day or active day buckets, or show up to days of month
                val daysInMonth = try {
                    val parsed = SimpleDateFormat("yyyy-MM", Locale.US).parse(monthKey)
                    val cal = Calendar.getInstance().apply { if (parsed != null) time = parsed }
                    cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                } catch (_: Exception) {
                    30
                }
                val dayTotals = mutableMapOf<Int, Pair<Long, Long>>()
                for (order in filtered) {
                    val dayNum = order.orderDayKey.takeLast(2).toIntOrNull() ?: continue
                    val prev = dayTotals[dayNum] ?: (0L to 0L)
                    dayTotals[dayNum] = (prev.first + order.totalProfit) to (prev.second + order.totalAmount)
                }
                (1..daysInMonth).map { d ->
                    val pair = dayTotals[d] ?: (0L to 0L)
                    ChartBarPoint(d.toString(), pair.first, pair.second)
                }
            }
        }

        val periodLabel = when (period) {
            ReportPeriod.HARIAN -> FormatUtils.formatDayLabel(dayKey)
            ReportPeriod.BULANAN -> FormatUtils.formatMonthLabel(monthKey)
        }

        return ReportMetrics(
            period = period,
            periodLabel = periodLabel,
            totalRevenue = totalRevenue,
            totalCost = totalCost,
            totalProfit = totalProfit,
            marginPercent = marginPercent,
            orderCount = filtered.size,
            itemsSoldCount = itemsSoldCount,
            categoryStats = categoryStats,
            chartBars = chartBars,
            topVouchers = topVouchers,
            orders = filtered
        )
    }

    private companion object {
        const val TAG = "PosVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
