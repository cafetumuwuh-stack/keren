package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.finance.PosOperationsCalculator
import com.example.data.model.IngredientStockOpnameRecord
import com.example.data.model.PurchaseRequisitionEntity
import com.example.data.model.PurchaseRequisitionItem
import com.example.data.model.RequisitionStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.formatDateTime
import com.example.ui.components.formatRupiah
import com.example.ui.theme.CopperContainerDark
import com.example.ui.theme.CopperOnContainer
import com.example.ui.theme.CoralContainerDark
import com.example.ui.theme.CoralError
import com.example.ui.theme.CoralOnContainer
import com.example.ui.theme.GoldDarkText
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.InfoContainerDark
import com.example.ui.theme.InfoOnContainer
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SageContainerDark
import com.example.ui.theme.SageOnContainer

@Composable
fun ManagementApprovalsTab(
    requisitions: List<PurchaseRequisitionEntity>,
    ingredientOpnames: List<IngredientStockOpnameRecord>,
    onApprove: (reqId: String, adjustedItems: List<PurchaseRequisitionItem>?, note: String) -> Unit,
    onReject: (reqId: String, reasonNote: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val incomingRequests = remember(requisitions) {
        requisitions.filter { it.statusEnum() == RequisitionStatus.DIAJUKAN }
    }
    val decidedHistory = remember(requisitions) {
        requisitions.filter {
            it.statusEnum() in listOf(
                RequisitionStatus.DISETUJUI,
                RequisitionStatus.DITOLAK,
                RequisitionStatus.BARANG_DITERIMA
            )
        }
    }

    var adjustingReq by remember { mutableStateOf<PurchaseRequisitionEntity?>(null) }
    var rejectingReq by remember { mutableStateOf<PurchaseRequisitionEntity?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "POS Manajemen · Persetujuan",
                    style = MaterialTheme.typography.labelLarge,
                    color = GoldPrimary
                )
                Text(
                    text = "Pengajuan Masuk",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                )
            }
        }

        if (incomingRequests.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.CheckCircle,
                    title = "Belum Ada Pengajuan Masuk",
                    subtitle = "Pengajuan pembelian yang dikirim dari POS Gudang akan tampil di sini untuk disetujui, diubah qty, atau ditolak."
                )
            }
        } else {
            items(incomingRequests, key = { it.id }) { req ->
                val items = remember(req.itemsJson) { req.parsedItems() }
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.55f)),
                    modifier = Modifier.testTag("mgmt_req_card_${req.id}")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Pengajuan ${req.requestNumber} · dari Gudang",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            RequisitionStatusBadge(RequisitionStatus.DIAJUKAN)
                        }

                        items.forEach { item ->
                            Text(
                                text = "${item.ingredientName} · ${item.requestedPackQty} ${item.packLabel} · ${formatRupiah(item.lineEstimatedTotal(RequisitionStatus.DIAJUKAN))}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }

                        if (req.reason.isNotBlank() || req.sourceSummary.isNotBlank()) {
                            Text(
                                text = buildString {
                                    if (req.reason.isNotBlank()) append(req.reason)
                                    if (req.sourceSummary.isNotBlank() && !req.reason.contains(req.sourceSummary)) {
                                        if (isNotEmpty()) append(" ")
                                        append("Sumber: ${req.sourceSummary}.")
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Perkiraan Total (${req.submittedByName.ifBlank { "Gudang" }})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = formatRupiah(req.totalEstimatedCost),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = GoldPrimary
                            )
                        }

                        Spacer(modifier = Modifier.height(2.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onApprove(req.id, null, "") },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GoldPrimary,
                                    contentColor = GoldDarkText
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("mgmt_approve_btn_${req.id}")
                            ) {
                                Text("Setujui", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { adjustingReq = req },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("mgmt_adjust_btn_${req.id}")
                            ) {
                                Text("Ubah Qty", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { rejectingReq = req },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralError),
                                border = BorderStroke(1.dp, CoralError.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .weight(0.9f)
                                    .height(48.dp)
                                    .testTag("mgmt_reject_btn_${req.id}")
                            ) {
                                Text("Tolak", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // Explanatory footer banner matching PDF Page 3
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = InfoContainerDark,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = InfoOnContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Setelah disetujui: Gudang mencatat Stok Masuk saat barang datang, stok bahan bertambah, dan pembayarannya masuk Kas Keluar kategori Bahan Baku.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InfoOnContainer
                    )
                }
            }
        }

        if (decidedHistory.isNotEmpty()) {
            item {
                Text(
                    text = "Riwayat Keputusan Pengajuan (${decidedHistory.size})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
            }
            items(decidedHistory, key = { it.id }) { req ->
                val status = req.statusEnum()
                val items = remember(req.itemsJson) { req.parsedItems() }
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Pengajuan ${req.requestNumber} • ${req.decidedByName.ifBlank { "Manajemen" }}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            RequisitionStatusBadge(status)
                        }
                        items.forEach { item ->
                            val cost = if (status == RequisitionStatus.BARANG_DITERIMA && item.actualTotalPrice > 0L) {
                                item.actualTotalPrice
                            } else {
                                item.lineEstimatedTotal(status)
                            }
                            Text(
                                text = "${item.ingredientName} · ${item.activePackQty(status)} ${item.packLabel} · ${formatRupiah(cost)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (req.decisionNote.isNotBlank()) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = if (status == RequisitionStatus.DITOLAK) CoralContainerDark else SageContainerDark
                            ) {
                                Text(
                                    text = if (status == RequisitionStatus.DITOLAK) {
                                        "Alasan penolakan: ${req.decisionNote}"
                                    } else {
                                        "Catatan: ${req.decisionNote}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (status == RequisitionStatus.DITOLAK) CoralOnContainer else SageOnContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(8.dp)
                                )
                            }
                        }
                        Text(
                            text = formatDateTime(req.updatedAtMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (ingredientOpnames.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.FactCheck, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Audit Stock Opname Bahan (${ingredientOpnames.size})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
            items(ingredientOpnames.take(10), key = { it.id }) { rec ->
                val items = remember(rec.itemsJson) { rec.parsedItems() }
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Shift ${rec.shiftNumber} • ${rec.staffName} (${rec.staffRole})",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = if (rec.belowStandardCount > 0) CopperContainerDark else SageContainerDark
                            ) {
                                Text(
                                    text = if (rec.belowStandardCount > 0) "${rec.belowStandardCount} di bawah standar" else "Aman",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (rec.belowStandardCount > 0) CopperOnContainer else SageOnContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        items.filter { it.belowStandard || kotlin.math.abs(it.varianceQty) > 0.001 }
                            .take(4)
                            .forEach { itLine ->
                                Text(
                                    text = "• ${itLine.ingredientName}: Fisik ${formatQtyId(itLine.physicalStockQty)} ${itLine.unit} (Selisih ${formatSignedQtyId(itLine.varianceQty)} ${itLine.unit})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (itLine.belowStandard) CoralError else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        Text(
                            text = formatDateTime(rec.createdAtMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    adjustingReq?.let { req ->
        AdjustAndApproveDialog(
            req = req,
            onDismiss = { adjustingReq = null },
            onConfirmApprove = { adjustedItems, note ->
                onApprove(req.id, adjustedItems, note)
                adjustingReq = null
            }
        )
    }

    rejectingReq?.let { req ->
        RejectRequisitionDialog(
            req = req,
            onDismiss = { rejectingReq = null },
            onConfirmReject = { reason ->
                onReject(req.id, reason)
                rejectingReq = null
            }
        )
    }
}

@Composable
private fun AdjustAndApproveDialog(
    req: PurchaseRequisitionEntity,
    onDismiss: () -> Unit,
    onConfirmApprove: (List<PurchaseRequisitionItem>, String) -> Unit
) {
    val editableItems = remember(req.id) {
        mutableStateListOf<PurchaseRequisitionItem>().apply {
            addAll(req.parsedItems())
        }
    }
    var note by remember { mutableStateOf("") }
    val updatedTotal = PosOperationsCalculator.computeRequisitionEstimatedTotal(
        editableItems,
        RequisitionStatus.DISETUJUI
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ubah Qty & Setujui ${req.requestNumber}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                editableItems.forEachIndexed { idx, item ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = item.ingredientName,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        if (item.approvedPackQty > 1) {
                                            editableItems[idx] = item.copy(
                                                approvedPackQty = item.approvedPackQty - 1,
                                                qtyAdjustedByManagement = true
                                            )
                                        }
                                    },
                                    enabled = item.approvedPackQty > 1,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = "Kurangi")
                                }
                                Text(
                                    text = "${item.approvedPackQty} ${item.packLabel}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                IconButton(
                                    onClick = {
                                        editableItems[idx] = item.copy(
                                            approvedPackQty = item.approvedPackQty + 1,
                                            qtyAdjustedByManagement = true
                                        )
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Tambah")
                                }
                            }
                            Text(
                                text = formatRupiah(item.lineEstimatedTotal(RequisitionStatus.DISETUJUI)),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = GoldPrimary
                            )
                        }
                    }
                    if (idx < editableItems.lastIndex) HorizontalDivider()
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Catatan Penyesuaian (opsional)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Total Baru: ${formatRupiah(updatedTotal)}",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = GoldPrimary
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmApprove(editableItems.toList(), note.trim()) },
                modifier = Modifier.testTag("confirm_adjust_approve_btn")
            ) {
                Text("Setujui Qty Baru")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun RejectRequisitionDialog(
    req: PurchaseRequisitionEntity,
    onDismiss: () -> Unit,
    onConfirmReject: (String) -> Unit
) {
    var reason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tolak Pengajuan ${req.requestNumber}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Gudang akan menerima notifikasi beserta alasan penolakan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Alasan Penolakan (Wajib)") },
                    placeholder = { Text("Mis. stok masih cukup untuk 2 hari atau tunda belanja...") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reject_reason_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmReject(reason.trim()) },
                enabled = reason.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CoralError,
                    contentColor = GoldDarkText
                ),
                modifier = Modifier.testTag("confirm_reject_req_btn")
            ) {
                Text("Tolak Pengajuan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
