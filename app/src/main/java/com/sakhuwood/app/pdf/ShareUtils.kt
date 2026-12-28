package com.sakhuwood.app.pdf

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object ShareUtils {

    private fun getPdfUri(context: Context, pdfFile: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)

    /** Checks which WhatsApp package is installed (Personal or Business). */
    private fun findWhatsAppPackage(context: Context): String? {
        val pm = context.packageManager
        for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
            try {
                pm.getPackageInfo(pkg, 0)
                return pkg
            } catch (_: PackageManager.NameNotFoundException) {
                // try next
            }
        }
        return null
    }

    /** Formats an Indian phone number into WhatsApp JID format, e.g. 919876543210@s.whatsapp.net. */
    private fun formatWhatsAppJid(phone: String): String? {
        val digits = phone.filter { it.isDigit() }
        if (digits.length < 10) return null
        val normalized = when {
            digits.length == 10 -> "91$digits"
            digits.length == 11 && digits.startsWith("0") -> "91${digits.drop(1)}"
            else -> digits
        }
        return "$normalized@s.whatsapp.net"
    }

    /**
     * Shares the generated A4 PDF directly to WhatsApp (attaching the actual PDF file!).
     * If a customer phone number is provided, tries targeting their chat directly.
     * Falls back gracefully to the Android share chooser if WhatsApp is unavailable.
     */
    fun sharePdfOnWhatsApp(
        context: Context,
        pdfFile: File,
        captionText: String,
        customerPhone: String = "",
    ): String {
        val uri = getPdfUri(context, pdfFile)
        val waPackage = findWhatsAppPackage(context)

        if (waPackage != null) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                setPackage(waPackage)
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, captionText)
                clipData = ClipData.newUri(context.contentResolver, pdfFile.name, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                formatWhatsAppJid(customerPhone)?.let { putExtra("jid", it) }
            }
            try {
                context.startActivity(intent)
                return "Opening WhatsApp with PDF"
            } catch (_: Exception) {
                // Fallback without jid
                try {
                    intent.removeExtra("jid")
                    context.startActivity(intent)
                    return "Opening WhatsApp with PDF"
                } catch (_: Exception) {
                    // Fallback to generic share sheet
                }
            }
        }

        sharePdfGeneric(context, pdfFile, captionText)
        return "Choose WhatsApp to share PDF"
    }

    /** Opens Android system share sheet with the PDF attached. */
    fun sharePdfGeneric(context: Context, pdfFile: File, captionText: String = "") {
        val uri = getPdfUri(context, pdfFile)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            if (captionText.isNotBlank()) putExtra(Intent.EXTRA_TEXT, captionText)
            clipData = ClipData.newUri(context.contentResolver, pdfFile.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, "Share Quotation PDF").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    }

    /** Opens Android system share sheet with an exported catalogue JSON file attached. */
    fun shareJsonFile(context: Context, jsonFile: File, captionText: String = "Sakhu Wood Design Catalogue") {
        val uri = getPdfUri(context, jsonFile)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            if (captionText.isNotBlank()) putExtra(Intent.EXTRA_TEXT, captionText)
            clipData = ClipData.newUri(context.contentResolver, jsonFile.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, "Share Catalogue File").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    }

    /** Sends formatted text quotation straight to WhatsApp. */
    fun shareTextOnWhatsApp(context: Context, text: String, customerPhone: String = "") {
        val digits = customerPhone.filter { it.isDigit() }
        val normalized = if (digits.length == 10) "91$digits" else digits
        val url = if (normalized.length >= 10) {
            "https://wa.me/$normalized?text=${Uri.encode(text)}"
        } else {
            "https://wa.me/?text=${Uri.encode(text)}"
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        context.startActivity(intent)
    }

    /** Copies text to system clipboard. */
    fun copyToClipboard(context: Context, label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    /** Opens the Android Print Manager with the generated PDF. */
    fun printPdf(context: Context, pdfFile: File, jobName: String = "Sakhu Wood Quotation") {
        val pm = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?,
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback,
            ) {
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        pm.print(jobName, adapter, PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build())
    }
}
