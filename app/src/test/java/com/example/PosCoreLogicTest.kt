package com.example

import com.example.model.OrderLineItem
import com.example.model.OrderRecord
import com.example.model.PaymentMethod
import com.example.model.Product
import com.example.model.StoreSettings
import com.example.model.VoucherCategory
import com.example.util.ReceiptPrinter
import com.example.util.VoucherImportParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PosCoreLogicTest {

    @Test
    fun `parser categorizes harian mingguan bulanan and extracts prices from pasted text`() {
        val raw = """
            Telkomsel 3GB 3 Hari | 8500 | 10500 | 9800 | 40
            XL Xtra 7GB 7 Hari Modal 18.000 Jual 20.500 Stok 25
            Axis Aigo 12GB 30 Hari = 29000 | 33000 | 15
        """.trimIndent()

        val drafts = VoucherImportParser.parse(raw, defaultMarginPercent = 10L, defaultLowStockThreshold = 10L)
        assertEquals(3, drafts.size)

        assertEquals(VoucherCategory.HARIAN, drafts[0].category)
        assertEquals("Telkomsel", drafts[0].provider)
        assertEquals(8500L, drafts[0].costPrice)
        assertEquals(10500L, drafts[0].sellPrice)
        assertEquals(9800L, drafts[0].wholesalePrice)
        assertEquals(40L, drafts[0].stock)

        assertEquals(VoucherCategory.MINGGUAN, drafts[1].category)
        assertEquals("XL", drafts[1].provider)
        assertEquals(18000L, drafts[1].costPrice)
        assertEquals(20500L, drafts[1].sellPrice)
        assertEquals(25L, drafts[1].stock)

        assertEquals(VoucherCategory.BULANAN, drafts[2].category)
        assertEquals("Axis", drafts[2].provider)
        assertEquals(29000L, drafts[2].costPrice)
        assertEquals(33000L, drafts[2].sellPrice)
    }

    @Test
    fun `parser handles HTML table from web source`() {
        val html = """
            <html><body><table>
              <tr><th>Produk</th><th>Modal</th><th>Jual</th><th>Stok</th></tr>
              <tr><td>Indosat Freedom 2GB 2H</td><td>5000</td><td>6500</td><td>50</td></tr>
              <tr><td>Tri Happy 10GB 1 Bulan</td><td>24000</td><td>28000</td><td>18</td></tr>
            </table></body></html>
        """.trimIndent()

        val drafts = VoucherImportParser.parse(html)
        assertEquals(2, drafts.size)
        assertEquals(VoucherCategory.HARIAN, drafts[0].category)
        assertEquals("Indosat", drafts[0].provider)
        assertEquals(VoucherCategory.BULANAN, drafts[1].category)
        assertEquals("Tri", drafts[1].provider)
    }

    @Test
    fun `parser handles JSON payload`() {
        val json = """
            [
              {"name": "Smartfren 5GB 7 Hari", "costPrice": 14000, "sellPrice": 16500, "stock": 12}
            ]
        """.trimIndent()

        val drafts = VoucherImportParser.parse(json)
        assertEquals(1, drafts.size)
        assertEquals(VoucherCategory.MINGGUAN, drafts[0].category)
        assertEquals("Smartfren", drafts[0].provider)
        assertEquals(14000L, drafts[0].costPrice)
        assertEquals(16500L, drafts[0].sellPrice)
        assertEquals(12L, drafts[0].stock)
    }

    @Test
    fun `wholesale tier activates when quantity meets wholesaleMinQty`() {
        val product = Product(
            id = "p1",
            name = "Telkomsel 3GB 3H",
            costPrice = 8500L,
            sellPrice = 10500L,
            wholesalePrice = 9500L,
            wholesaleMinQty = 10L,
            stock = 50L
        )
        assertEquals(10500L, product.effectiveUnitPrice(1))
        assertEquals(10500L, product.effectiveUnitPrice(9))
        assertEquals(9500L, product.effectiveUnitPrice(10))
        assertEquals(9500L, product.effectiveUnitPrice(25))
    }

    @Test
    fun `printed and plain text receipt strictly excludes profit and cost values`() {
        val order = OrderRecord(
            id = "ord1",
            receiptNumber = "GP-261209-120000",
            customerName = "Konter Maju",
            paymentMethod = PaymentMethod.TUNAI.name,
            items = listOf(
                OrderLineItem(
                    productId = "p1",
                    productName = "Telkomsel 3GB 3 Hari",
                    provider = "Telkomsel",
                    category = VoucherCategory.HARIAN.name,
                    quantity = 10L,
                    unitCost = 8123L,
                    unitPrice = 9800L,
                    wholesaleApplied = true,
                    lineSubtotal = 98000L,
                    lineProfit = 16770L
                )
            ),
            subtotal = 98000L,
            discount = 0L,
            totalAmount = 98000L,
            totalCost = 81230L,
            totalProfit = 16770L,
            paidAmount = 100000L,
            changeAmount = 2000L,
            totalItemsCount = 10L
        )
        val settings = StoreSettings(
            storeName = "Berkah Voucher Grosir",
            storePhone = "08123456789",
            storeAddress = "Jl. Raya Grosir No. 1",
            receiptFooter = "Terima kasih!"
        )

        val plain = ReceiptPrinter.formatReceiptPlainText(order, settings)
        val html = ReceiptPrinter.buildReceiptHtml(order, settings)

        // Customer fields MUST be present
        assertTrue(plain.contains("Berkah Voucher Grosir"))
        assertTrue(plain.contains("GP-261209-120000"))
        assertTrue(plain.contains("98.000"))
        assertTrue(html.contains("Berkah Voucher Grosir"))
        assertTrue(html.contains("98.000"))

        // Cost & Profit MUST NEVER appear on customer receipt
        assertFalse(plain.contains("16.770"))
        assertFalse(plain.contains("81.230"))
        assertFalse(plain.contains("8.123"))
        assertFalse(plain.contains("Laba", ignoreCase = true))
        assertFalse(plain.contains("Modal", ignoreCase = true))
        assertFalse(plain.contains("Profit", ignoreCase = true))

        assertFalse(html.contains("16.770"))
        assertFalse(html.contains("81.230"))
        assertFalse(html.contains("8.123"))
        assertFalse(html.contains("Laba", ignoreCase = true))
        assertFalse(html.contains("Modal", ignoreCase = true))
        assertFalse(html.contains("Profit", ignoreCase = true))
    }
}
