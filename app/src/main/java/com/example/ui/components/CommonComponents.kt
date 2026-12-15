package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ProcurementStatus
import com.example.data.model.ProductEntity
import com.example.ui.theme.CopperAmber
import com.example.ui.theme.CopperContainerDark
import com.example.ui.theme.CopperOnContainer
import com.example.ui.theme.CoralContainerDark
import com.example.ui.theme.CoralError
import com.example.ui.theme.CoralOnContainer
import com.example.ui.theme.GoldContainerDark
import com.example.ui.theme.GoldOnContainer
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.InfoContainerDark
import com.example.ui.theme.InfoOnContainer
import com.example.ui.theme.InfoSteel
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SageContainerDark
import com.example.ui.theme.SageEmerald
import com.example.ui.theme.SageOnContainer
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val idrFormatter: NumberFormat by lazy {
    NumberFormat.getCurrencyInstance(Locale.forLanguageTag("id-ID")).apply {
        maximumFractionDigits = 0
    }
}

private val dateTimeFmt by lazy {
    SimpleDateFormat("dd MMM, HH:mm", Locale.forLanguageTag("id-ID"))
}

fun formatRupiah(amount: Long): String = idrFormatter.format(amount)

fun formatCompactRupiah(amount: Long): String {
    val sign = if (amount < 0L) "-" else ""
    val absVal = kotlin.math.abs(amount)
    return when {
        absVal >= 1_000_000_000L -> String.format(Locale.US, "%sRp%.1fM", sign, absVal / 1_000_000_000.0)
        absVal >= 1_000_000L -> String.format(Locale.US, "%sRp%.1fjt", sign, absVal / 1_000_000.0)
        absVal >= 1_000L -> String.format(Locale.US, "%sRp%.0frb", sign, absVal / 1_000.0)
        else -> "${sign}Rp$absVal"
    }
}

fun formatDateTime(millis: Long): String = dateTimeFmt.format(Date(millis))

@Composable
fun MetricKpiCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    containerColor: Color = MaterialTheme.colorScheme.surface
) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.25f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = accentColor.copy(alpha = 0.16f)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier
                            .padding(6.dp)
                            .size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SyncStatusPill(
    isOnline: Boolean,
    pendingCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = when {
        !isOnline -> CopperContainerDark
        pendingCount > 0 -> GoldContainerDark
        else -> SageContainerDark
    }
    val fg = when {
        !isOnline -> CopperOnContainer
        pendingCount > 0 -> GoldOnContainer
        else -> SageOnContainer
    }
    val icon = when {
        !isOnline -> Icons.Default.CloudOff
        pendingCount > 0 -> Icons.Default.Sync
        else -> Icons.Default.CloudDone
    }
    val label = when {
        !isOnline && pendingCount > 0 -> "Offline ($pendingCount antre)"
        !isOnline -> "Mode Offline"
        pendingCount > 0 -> "Sinkron ($pendingCount)"
        else -> "Online"
    }

    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.25f)),
        modifier = modifier.testTag("sync_status_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = fg, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = fg)
        }
    }
}

@Composable
fun LowStockAlertBanner(
    lowStockProducts: List<ProductEntity>,
    needsNotificationPermission: Boolean,
    onRequestPermission: () -> Unit,
    onActionClick: (() -> Unit)?,
    actionLabel: String = "Lihat Gudang",
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = lowStockProducts.isNotEmpty(),
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        Card(
            modifier = modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = CopperContainerDark),
            border = BorderStroke(1.dp, CopperAmber.copy(alpha = 0.55f))
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = "Peringatan Stok Menipis",
                        tint = GoldBrightTint(CopperAmber),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${lowStockProducts.size} Stok Kritis / Menipis",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = CopperOnContainer,
                        modifier = Modifier.weight(1f)
                    )
                    if (onActionClick != null) {
                        TextButton(
                            onClick = onActionClick,
                            colors = ButtonDefaults.textButtonColors(contentColor = GoldPrimary),
                            modifier = Modifier.testTag("low_stock_banner_action")
                        ) {
                            Text(actionLabel, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Text(
                    text = lowStockProducts.take(3).joinToString(" • ") {
                        "${it.name} (${it.stock}/${it.minStock})"
                    } + if (lowStockProducts.size > 3) " +${lowStockProducts.size - 3} lainnya" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = CopperOnContainer.copy(alpha = 0.9f)
                )
                if (needsNotificationPermission) {
                    Spacer(modifier = Modifier.height(6.dp))
                    TextButton(
                        onClick = onRequestPermission,
                        modifier = Modifier.testTag("enable_notifications_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Aktifkan Notifikasi Sistem Android")
                    }
                }
            }
        }
    }
}

private fun GoldBrightTint(c: Color) = c

@Composable
fun ProcurementStatusChip(status: ProcurementStatus) {
    val (bg, fg, border) = when (status) {
        ProcurementStatus.MENUNGGU_APPROVAL -> Triple(CopperContainerDark, CopperOnContainer, CopperAmber)
        ProcurementStatus.DISETUJUI -> Triple(GoldContainerDark, GoldOnContainer, GoldPrimary)
        ProcurementStatus.BELANJA_PROSES -> Triple(InfoContainerDark, InfoOnContainer, InfoSteel)
        ProcurementStatus.DALAM_PENGIRIMAN -> Triple(InfoContainerDark, InfoOnContainer, InfoSteel)
        ProcurementStatus.DITERIMA -> Triple(SageContainerDark, SageOnContainer, SageEmerald)
        ProcurementStatus.DITOLAK -> Triple(CoralContainerDark, CoralOnContainer, CoralError)
    }
    Surface(
        shape = MaterialTheme.shapes.small,
        color = bg,
        border = BorderStroke(1.dp, border.copy(alpha = 0.45f))
    ) {
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(12.dp)
                        .size(28.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
