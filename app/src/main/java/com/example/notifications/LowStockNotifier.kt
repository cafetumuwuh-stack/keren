package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.ProductEntity
import com.example.data.model.PurchaseRequisitionEntity
import com.example.data.model.RequisitionStatus

object LowStockNotifier {

    const val CHANNEL_ID = "niagaflow_low_stock_channel"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = context.getString(R.string.notif_channel_low_stock_name)
            val descriptionText = context.getString(R.string.notif_channel_low_stock_desc)
            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
                description = descriptionText
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun notifyLowStock(context: Context, products: List<ProductEntity>) {
        if (products.isEmpty()) return
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return

        val title = if (products.size == 1) {
            "Stok Menipis: ${products.first().name}"
        } else {
            "${products.size} Barang Mencapai Batas Stok Minimum"
        }

        val body = products.joinToString(", ") {
            "${it.name} (sisa ${it.stock} ${it.unit})"
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(
                (products.first().id.hashCode() and 0x7FFFFFFF).coerceAtLeast(1001),
                notification
            )
        } catch (_: SecurityException) {
            // Permission was revoked at runtime; safely ignored because in-app alert banner remains active.
        }
    }

    fun notifyNewPurchaseRequisition(context: Context, req: PurchaseRequisitionEntity) {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return
        val itemsCount = req.parsedItems().size
        val title = "Pengajuan Pembelian Baru ${req.requestNumber}"
        val body = "${req.submittedByName.ifBlank { "Gudang" }} mengajukan $itemsCount bahan (${req.sourceSummary.ifBlank { "POS Gudang" }})."
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(
                ("REQ_NEW_${req.id}".hashCode() and 0x7FFFFFFF).coerceAtLeast(2001),
                notification
            )
        } catch (_: SecurityException) {
            // Safe ignore
        }
    }

    fun notifyRequisitionDecision(context: Context, req: PurchaseRequisitionEntity) {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return
        val approved = req.statusEnum() == RequisitionStatus.DISETUJUI
        val title = if (approved) {
            "Pengajuan ${req.requestNumber} Disetujui Manajemen"
        } else {
            "Pengajuan ${req.requestNumber} Ditolak Manajemen"
        }
        val body = if (approved) {
            "Silakan catat Stok Masuk saat barang datang ke gudang."
        } else {
            "Alasan: ${req.decisionNote.ifBlank { "Perlu penyesuaian" }}"
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(
                ("REQ_DEC_${req.id}".hashCode() and 0x7FFFFFFF).coerceAtLeast(3001),
                notification
            )
        } catch (_: SecurityException) {
            // Safe ignore
        }
    }
}
