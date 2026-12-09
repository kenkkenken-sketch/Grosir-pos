package com.example.util

import android.content.Context
import android.content.Intent
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.model.OrderRecord
import com.example.model.StoreSettings

object ReceiptPrinter {

    /**
     * Generates a 32-column customer receipt string.
     * STRICTLY EXCLUDES cost price (modal/HPP), profit (laba), and margin.
     */
    fun formatReceiptPlainText(order: OrderRecord, settings: StoreSettings): String {
        val sb = StringBuilder()
        val width = 32
        val divider = "-".repeat(width)

        fun center(text: String): String {
            val t = text.take(width)
            val pad = ((width - t.length) / 2).coerceAtLeast(0)
            return " ".repeat(pad) + t
        }

        fun twoCol(left: String, right: String): String {
            val l = left.take(width - right.length - 1).coerceAtLeast("")
            val spaces = (width - l.length - right.length).coerceAtLeast(1)
            return l + " ".repeat(spaces) + right
        }

        sb.appendLine(center(settings.storeName.ifBlank { "Toko Voucher Grosir" }))
        if (settings.storeAddress.isNotBlank()) {
            sb.appendLine(center(settings.storeAddress))
        }
        if (settings.storePhone.isNotBlank()) {
            sb.appendLine(center("Telp/WA: ${settings.storePhone}"))
        }
        sb.appendLine(divider)
        sb.appendLine(twoCol("No:", order.receiptNumber))
        sb.appendLine(twoCol("Tgl:", FormatUtils.formatReceiptDateTime(order.createdAt)))
        if (order.customerName.isNotBlank()) {
            sb.appendLine(twoCol("Pembeli:", order.customerName))
        }
        sb.appendLine(twoCol("Bayar:", order.paymentMethodEnum.label))
        sb.appendLine(divider)

        for (item in order.items) {
            sb.appendLine(item.productName.take(width))
            val qtyPrice = "${item.quantity} x ${FormatUtils.formatRupiah(item.unitPrice)}"
            val sub = FormatUtils.formatRupiah(item.lineSubtotal)
            sb.appendLine(twoCol("  $qtyPrice", sub))
        }

        sb.appendLine(divider)
        sb.appendLine(twoCol("Subtotal", FormatUtils.formatRupiah(order.subtotal)))
        if (order.discount > 0L) {
            sb.appendLine(twoCol("Diskon", "-${FormatUtils.formatRupiah(order.discount)}"))
        }
        sb.appendLine(twoCol("TOTAL", FormatUtils.formatRupiah(order.totalAmount)))
        sb.appendLine(twoCol("Dibayar", FormatUtils.formatRupiah(order.paidAmount)))
        sb.appendLine(twoCol("Kembali", FormatUtils.formatRupiah(order.changeAmount)))
        sb.appendLine(divider)
        val footer = settings.receiptFooter.ifBlank { "Terima kasih telah berbelanja!" }
        sb.appendLine(center(footer))
        return sb.toString()
    }

    /**
     * Generates clean HTML for Android PrintManager (thermal/PDF/system printers).
     * STRICTLY EXCLUDES cost price, profit, and margin.
     */
    fun buildReceiptHtml(order: OrderRecord, settings: StoreSettings): String {
        val rowsHtml = buildString {
            for (item in order.items) {
                append(
                    """
                    <div class="item-name">${escapeHtml(item.productName)}</div>
                    <div class="row sub">
                        <span>${item.quantity} x ${escapeHtml(FormatUtils.formatRupiah(item.unitPrice))}</span>
                        <span>${escapeHtml(FormatUtils.formatRupiah(item.lineSubtotal))}</span>
                    </div>
                    """.trimIndent()
                )
            }
        }

        val discountHtml = if (order.discount > 0L) {
            """<div class="row"><span>Diskon</span><span>-${escapeHtml(FormatUtils.formatRupiah(order.discount))}</span></div>"""
        } else ""

        val customerHtml = if (order.customerName.isNotBlank()) {
            """<div class="row"><span>Pembeli</span><span>${escapeHtml(order.customerName)}</span></div>"""
        } else ""

        val addressHtml = if (settings.storeAddress.isNotBlank()) {
            """<div class="center small">${escapeHtml(settings.storeAddress)}</div>"""
        } else ""

        val phoneHtml = if (settings.storePhone.isNotBlank()) {
            """<div class="center small">Telp/WA: ${escapeHtml(settings.storePhone)}</div>"""
        } else ""

        val footerText = settings.receiptFooter.ifBlank { "Terima kasih telah berbelanja!" }

        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8" />
              <style>
                body { font-family: monospace; width: 280px; margin: 0 auto; color: #111; font-size: 12px; padding: 8px; }
                .center { text-align: center; }
                .title { font-size: 15px; font-weight: bold; margin-bottom: 2px; }
                .small { font-size: 11px; color: #444; }
                .hr { border-top: 1px dashed #333; margin: 8px 0; }
                .row { display: flex; justify-content: space-between; margin: 3px 0; }
                .item-name { font-weight: bold; margin-top: 5px; }
                .sub { padding-left: 8px; color: #222; }
                .total { font-size: 14px; font-weight: bold; }
              </style>
            </head>
            <body>
              <div class="center title">${escapeHtml(settings.storeName.ifBlank { "Toko Voucher Grosir" })}</div>
              $addressHtml
              $phoneHtml
              <div class="hr"></div>
              <div class="row"><span>No. Struk</span><span>${escapeHtml(order.receiptNumber)}</span></div>
              <div class="row"><span>Tanggal</span><span>${escapeHtml(FormatUtils.formatReceiptDateTime(order.createdAt))}</span></div>
              $customerHtml
              <div class="row"><span>Metode</span><span>${escapeHtml(order.paymentMethodEnum.label)}</span></div>
              <div class="hr"></div>
              $rowsHtml
              <div class="hr"></div>
              <div class="row"><span>Subtotal</span><span>${escapeHtml(FormatUtils.formatRupiah(order.subtotal))}</span></div>
              $discountHtml
              <div class="row total"><span>TOTAL</span><span>${escapeHtml(FormatUtils.formatRupiah(order.totalAmount))}</span></div>
              <div class="row"><span>Dibayar</span><span>${escapeHtml(FormatUtils.formatRupiah(order.paidAmount))}</span></div>
              <div class="row"><span>Kembali</span><span>${escapeHtml(FormatUtils.formatRupiah(order.changeAmount))}</span></div>
              <div class="hr"></div>
              <div class="center small">${escapeHtml(footerText)}</div>
            </body>
            </html>
        """.trimIndent()
    }

    fun printReceiptWithAndroidPrintManager(
        context: Context,
        order: OrderRecord,
        settings: StoreSettings
    ) {
        val webView = WebView(context)
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = false

            override fun onPageFinished(view: WebView, url: String) {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                    ?: return
                val jobName = "Struk-${order.receiptNumber}"
                val adapter = view.createPrintDocumentAdapter(jobName)
                printManager.print(jobName, adapter, PrintAttributes.Builder().build())
            }
        }
        val html = buildReceiptHtml(order, settings)
        webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
    }

    fun shareReceiptText(context: Context, order: OrderRecord, settings: StoreSettings) {
        val receiptText = formatReceiptPlainText(order, settings)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Struk ${order.receiptNumber}")
            putExtra(Intent.EXTRA_TEXT, receiptText)
        }
        val chooser = Intent.createChooser(intent, "Bagikan / Cetak Struk")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    private fun String.coerceAtLeast(fallback: String): String = this.ifEmpty { fallback }

    private fun escapeHtml(input: String): String = input
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;")
}
