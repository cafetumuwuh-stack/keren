package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.finance.PosOperationsCalculator
import com.example.data.model.IngredientEntity
import com.example.data.model.PurchaseRequisitionEntity
import com.example.data.model.PurchaseRequisitionItem
import com.example.data.model.RequisitionStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.formatDateTime
import com.example.ui.components.formatRupiah
import com.example.ui.theme.CopperAmber
import com.example.ui.theme.CopperContainerDark
import com.example.ui.theme.CopperOnContainer
import com.example.ui.theme.CoralContainerDark
import com.example.ui.theme.CoralError
import com.example.ui.theme.CoralOnContainer
import com.example.ui.theme.GoldContainerDark
import com.example.ui.theme.GoldDarkText
import com.example.ui.theme.GoldOnContainer
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.InfoContainerDark
import com.example.ui.theme.InfoOnContainer
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SageContainerDark
import com.example.ui.theme.SageEmerald
import com.example.ui.theme.SageOnContainer
import kotlin.math.roundToLong

@Composable
fun WarehouseRequisitionTab(
    ingredients: List<IngredientEntity>,
    requisitions: List<PurchaseRequisitionEntity>,
    onSaveDraftItems: (reqId: String?, items: List<PurchaseRequisitionItem>, reasonNote: String?) -> Unit,
    onAddManualToDraft: (reqId: String?, ingredient: IngredientEntity, packQty: Int) -> Unit,
    onRemoveItemFromDraft: (reqId: String, ingredientId: String) -> Unit,
    onSubmitToManagement: (reqId: String, reason: String) -> Unit,
    onReceiveApprovedStock: (
        reqId: String,
        inputs: List<PosOperationsCalculator.ReceivedRequisitionInput>,
        supplierName: String,
        receiptNotes: String
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val drafts = remember(requisitions) { requisitions.filter { it.statusEnum() == RequisitionStatus.DRAFT } }
    val approvedAwaiting = remember(requisitions) { requisitions.filter { it.statusEnum() == RequisitionStatus.DISETUJUI } }
    val pendingManagement = remember(requisitions) { requisitions.filter { it.statusEnum() == RequisitionStatus.DIAJUKAN } }
    val historyRequisitions = remember(requisitions) {
        requisitions.filter {
            it.statusEnum() == RequisitionStatus.DITOLAK || it.statusEnum() == RequisitionStatus.BARANG_DITERIMA
        }
    }

    val activeStep = remember(drafts, pendingManagement, approvedAwaiting, historyRequisitions) {
        when {
            approvedAwaiting.isNotEmpty() -> 4
            pendingManagement.isNotEmpty() -> 3
            drafts.isNotEmpty() -> 2
            historyRequisitions.any { it.statusEnum() == RequisitionStatus.BARANG_DITERIMA } -> 4
            else -> 1
        }
    }

    var addManualTargetDraftId by remember { mutableStateOf<String?>(null) }
    var showAddManualDialog by remember { mutableStateOf(false) }
    var receivingRequisition by remember { mutableStateOf<PurchaseRequisitionEntity?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "POS Gudang",
                    style = MaterialTheme.typography.labelLarge,
                    color = GoldPrimary
                )
                Text(
                    text = "Pengajuan Pembelian",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                )
            }
        }

        // 4-step workflow indicator (matches PDF Page 2)
        item {
            RequisitionStepperCard(activeStep = activeStep)
        }

        // 1. Disetujui Manajemen -> Siap Catat Stok Masuk
        if (approvedAwaiting.isNotEmpty()) {
            item {
                Text(
                    text = "Disetujui · Catat Stok Masuk (${approvedAwaiting.size})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = SageEmerald
                )
            }
            items(approvedAwaiting, key = { it.id }) { req ->
                val items = remember(req.itemsJson) { req.parsedItems() }
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.5.dp, SageEmerald.copy(alpha = 0.6f))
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
                                text = "Pengajuan ${req.requestNumber}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            RequisitionStatusBadge(req.statusEnum())
                        }
                        if (req.decidedByName.isNotBlank()) {
                            Text(
                                text = "Disetujui oleh ${req.decidedByName}" +
                                    if (req.decisionNote.isNotBlank()) " • ${req.decisionNote}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = SageOnContainer
                            )
                        }
                        HorizontalDivider()
                        items.forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${item.ingredientName} · ${item.approvedPackQty} ${item.packLabel}",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    if (item.qtyAdjustedByManagement) {
                                        Text(
                                            text = "Qty disesuaikan Manajemen (dari ${item.requestedPackQty} kemasan)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = GoldPrimary
                                        )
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Perkiraan Total",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = formatRupiah(req.totalEstimatedCost),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = GoldPrimary
                            )
                        }
                        Button(
                            onClick = { receivingRequisition = req },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GoldPrimary,
                                contentColor = GoldDarkText
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("req_receive_stock_btn_${req.id}")
                        ) {
                            Icon(Icons.Default.LocalShipping, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Catat Stok Masuk", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 2. Draft Otomatis dari Stock Opname / Manual
        if (drafts.isEmpty()) {
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Belum Ada Draft Pengajuan",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Barang yang stok fisiknya di bawah standar pada Stock Opname otomatis masuk ke sini. Gudang juga dapat membuat draft manual kapan saja.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = {
                                addManualTargetDraftId = null
                                showAddManualDialog = true
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("req_add_manual_item_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tambah Barang Manual")
                        }
                    }
                }
            }
        } else {
            items(drafts, key = { it.id }) { draft ->
                DraftRequisitionCard(
                    draft = draft,
                    onUpdateItems = { updatedItems, reason ->
                        onSaveDraftItems(draft.id, updatedItems, reason)
                    },
                    onRemoveItem = { ingId ->
                        onRemoveItemFromDraft(draft.id, ingId)
                    },
                    onClickAddManual = {
                        addManualTargetDraftId = draft.id
                        showAddManualDialog = true
                    },
                    onSubmitToManagement = { reason ->
                        onSubmitToManagement(draft.id, reason)
                    }
                )
            }
        }

        // 3. Sedang Menunggu Persetujuan Manajemen
        if (pendingManagement.isNotEmpty()) {
            item {
                Text(
                    text = "Menunggu Persetujuan Manajemen (${pendingManagement.size})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = CopperAmber
                )
            }
            items(pendingManagement, key = { it.id }) { req ->
                SubmittedOrHistoryRequisitionCard(req = req)
            }
        }

        // 4. Riwayat Ditolak & Barang Diterima
        if (historyRequisitions.isNotEmpty()) {
            item {
                Text(
                    text = "Riwayat Pengajuan (${historyRequisitions.size})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
            }
            items(historyRequisitions, key = { it.id }) { req ->
                SubmittedOrHistoryRequisitionCard(req = req)
            }
        }
    }

    if (showAddManualDialog) {
        AddManualRequisitionItemDialog(
            ingredients = ingredients.filter { it.active },
            onDismiss = { showAddManualDialog = false },
            onConfirmAdd = { ing, packQty ->
                onAddManualToDraft(addManualTargetDraftId, ing, packQty)
                showAddManualDialog = false
            }
        )
    }

    receivingRequisition?.let { req ->
        ReceiveApprovedStockDialog(
            req = req,
            onDismiss = { receivingRequisition = null },
            onConfirmReceive = { inputs, supplier, notes ->
                onReceiveApprovedStock(req.id, inputs, supplier, notes)
                receivingRequisition = null
            }
        )
    }
}

@Composable
private fun RequisitionStepperCard(activeStep: Int) {
    val steps = listOf(
        1 to "Terdeteksi dari SO",
        2 to "Gudang ajukan",
        3 to "Manajemen setujui",
        4 to "Stok masuk"
    )
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(steps, key = { it.first }) { (num, label) ->
                val isCurrent = num == activeStep
                val isCompleted = num < activeStep
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isCurrent -> GoldPrimary
                                    isCompleted -> SageContainerDark
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = num.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = when {
                                isCurrent -> GoldDarkText
                                isCompleted -> SageOnContainer
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isCurrent) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun DraftRequisitionCard(
    draft: PurchaseRequisitionEntity,
    onUpdateItems: (List<PurchaseRequisitionItem>, String) -> Unit,
    onRemoveItem: (ingredientId: String) -> Unit,
    onClickAddManual: () -> Unit,
    onSubmitToManagement: (reason: String) -> Unit
) {
    val items = remember(draft.itemsJson) { draft.parsedItems() }
    var reasonText by remember(draft.id, draft.reason) { mutableStateOf(draft.reason) }
    val estimatedTotal = remember(items) {
        PosOperationsCalculator.computeRequisitionEstimatedTotal(items, RequisitionStatus.DRAFT)
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = draft.sourceSummary.ifBlank { "Draft Pengajuan Pembelian" },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                RequisitionStatusBadge(RequisitionStatus.DRAFT)
            }

            if (items.isEmpty()) {
                Text(
                    text = "Belum ada barang dalam draft. Tambahkan barang manual untuk mengajukan ke Manajemen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                items.forEachIndexed { index, item ->
                    if (index > 0) HorizontalDivider()
                    val isBelow = PosOperationsCalculator.evaluateIngredientOpnameBelowStandard(
                        item.physicalStockQty,
                        item.minStockQty
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.ingredientName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "Stok fisik: ${formatQtyId(item.physicalStockQty)} ${item.unit} • Minimum: ${formatQtyId(item.minStockQty)} ${item.unit}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isBelow) CoralError else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onRemoveItem(item.ingredientId) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("req_remove_item_${item.ingredientId}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Hapus ${item.ingredientName}",
                                    tint = CoralError
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        if (item.requestedPackQty > 1) {
                                            val updated = items.map {
                                                if (it.ingredientId == item.ingredientId) {
                                                    val q = (it.requestedPackQty - 1).coerceAtLeast(1)
                                                    it.copy(requestedPackQty = q, approvedPackQty = q)
                                                } else it
                                            }
                                            onUpdateItems(updated, reasonText)
                                        }
                                    },
                                    enabled = item.requestedPackQty > 1,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("req_qty_minus_${item.ingredientId}")
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = "Kurangi qty")
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "${item.requestedPackQty} ${item.packLabel}",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val updated = items.map {
                                            if (it.ingredientId == item.ingredientId) {
                                                val q = it.requestedPackQty + 1
                                                it.copy(requestedPackQty = q, approvedPackQty = q)
                                            } else it
                                        }
                                        onUpdateItems(updated, reasonText)
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("req_qty_plus_${item.ingredientId}")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Tambah qty")
                                }
                            }

                            Text(
                                text = formatRupiah(item.lineEstimatedTotal(RequisitionStatus.DRAFT)),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = GoldPrimary
                            )
                        }
                    }
                }
            }

            Text(
                text = "Gudang bisa menambah barang manual atau mengubah qty sebelum mengajukan.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = reasonText,
                onValueChange = { reasonText = it },
                label = { Text("Alasan & Sumber Pengajuan") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("req_reason_input")
            )

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Total Perkiraan",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatRupiah(estimatedTotal),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = GoldPrimary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onClickAddManual,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("req_add_manual_item_btn")
                    ) {
                        Text("Tambah Barang", maxLines = 1)
                    }
                    Button(
                        onClick = { onSubmitToManagement(reasonText.trim()) },
                        enabled = items.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GoldPrimary,
                            contentColor = GoldDarkText
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("req_submit_to_mgmt_btn")
                    ) {
                        Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ajukan", maxLines = 1, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SubmittedOrHistoryRequisitionCard(req: PurchaseRequisitionEntity) {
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
                    text = "Pengajuan ${req.requestNumber}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                RequisitionStatusBadge(status)
            }
            items.forEach { item ->
                val shownQty = item.activePackQty(status)
                val lineCost = if (status == RequisitionStatus.BARANG_DITERIMA && item.actualTotalPrice > 0L) {
                    item.actualTotalPrice
                } else {
                    item.lineEstimatedTotal(status)
                }
                Text(
                    text = "${item.ingredientName} · $shownQty ${item.packLabel} · ${formatRupiah(lineCost)}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (req.reason.isNotBlank()) {
                Text(
                    text = req.reason,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (status == RequisitionStatus.DITOLAK && req.decisionNote.isNotBlank()) {
                Surface(shape = MaterialTheme.shapes.small, color = CoralContainerDark) {
                    Text(
                        text = "Alasan penolakan (${req.decidedByName}): ${req.decisionNote}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = CoralOnContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp)
                    )
                }
            }
            if (status == RequisitionStatus.BARANG_DITERIMA) {
                Surface(shape = MaterialTheme.shapes.small, color = SageContainerDark) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SageOnContainer, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Diterima (${req.supplierName}) • Aktual ${formatRupiah(req.totalActualCost)} tercatat di Kas Keluar Bahan Baku",
                            style = MaterialTheme.typography.labelSmall,
                            color = SageOnContainer
                        )
                    }
                }
            }
            Text(
                text = "Diperbarui ${formatDateTime(req.updatedAtMillis)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun RequisitionStatusBadge(status: RequisitionStatus) {
    val (bg, fg) = when (status) {
        RequisitionStatus.DRAFT -> GoldContainerDark to GoldOnContainer
        RequisitionStatus.DIAJUKAN -> CopperContainerDark to CopperOnContainer
        RequisitionStatus.DISETUJUI -> InfoContainerDark to InfoOnContainer
        RequisitionStatus.DITOLAK -> CoralContainerDark to CoralOnContainer
        RequisitionStatus.BARANG_DITERIMA -> SageContainerDark to SageOnContainer
    }
    Surface(shape = MaterialTheme.shapes.small, color = bg) {
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddManualRequisitionItemDialog(
    ingredients: List<IngredientEntity>,
    onDismiss: () -> Unit,
    onConfirmAdd: (IngredientEntity, Int) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var selectedIngredient by remember(ingredients) { mutableStateOf(ingredients.firstOrNull()) }
    var packQty by remember { mutableIntStateOf(1) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Barang ke Pengajuan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (ingredients.isEmpty()) {
                    Text(
                        text = "Belum ada bahan aktif di master gudang.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    ExposedDropdownMenuBox(
                        expanded = expanded,
                        onExpandedChange = { expanded = !expanded }
                    ) {
                        OutlinedTextField(
                            value = selectedIngredient?.name.orEmpty(),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Pilih Bahan") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false }
                        ) {
                            ingredients.forEach { ing ->
                                DropdownMenuItem(
                                    text = {
                                        Text("${ing.name} (Stok ${formatQtyId(ing.stockQty)} ${ing.unit})")
                                    },
                                    onClick = {
                                        selectedIngredient = ing
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }

                    selectedIngredient?.let { ing ->
                        Text(
                            text = "Kemasan: ${ing.formattedPackLabel()} • Perkiraan ${formatRupiah(ing.resolvedEstimatedPackPrice())}/kemasan",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Jumlah kemasan:", style = MaterialTheme.typography.bodyMedium)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { if (packQty > 1) packQty-- },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = "Kurangi")
                                }
                                Text(
                                    text = "$packQty",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                IconButton(
                                    onClick = { packQty++ },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Tambah")
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { selectedIngredient?.let { onConfirmAdd(it, packQty) } },
                enabled = selectedIngredient != null,
                modifier = Modifier.testTag("confirm_add_manual_req_item_btn")
            ) {
                Text("Tambahkan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun ReceiveApprovedStockDialog(
    req: PurchaseRequisitionEntity,
    onDismiss: () -> Unit,
    onConfirmReceive: (
        inputs: List<PosOperationsCalculator.ReceivedRequisitionInput>,
        supplierName: String,
        receiptNotes: String
    ) -> Unit
) {
    val items = remember(req.itemsJson) { req.parsedItems() }
    val qtyTextMap = remember(req.id) {
        mutableStateMapOf<String, String>().apply {
            items.forEach { item ->
                put(item.ingredientId, item.activeBaseQty(RequisitionStatus.DISETUJUI).roundToLong().toString())
            }
        }
    }
    val costTextMap = remember(req.id) {
        mutableStateMapOf<String, String>().apply {
            items.forEach { item ->
                put(item.ingredientId, item.lineEstimatedTotal(RequisitionStatus.DISETUJUI).toString())
            }
        }
    }
    var supplierName by remember { mutableStateOf("Supplier Tumuwuh") }
    var receiptNotes by remember { mutableStateOf("") }

    val totalActualCost = items.sumOf { costTextMap[it.ingredientId]?.toLongOrNull() ?: 0L }
    val allValid = items.isNotEmpty() && items.all {
        (qtyTextMap[it.ingredientId]?.replace(',', '.')?.toDoubleOrNull() ?: 0.0) > 0.0 &&
            (costTextMap[it.ingredientId]?.toLongOrNull() ?: 0L) >= 0L
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Inventory2, contentDescription = null, tint = GoldPrimary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Catat Stok Masuk ${req.requestNumber}")
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(shape = MaterialTheme.shapes.small, color = InfoContainerDark) {
                    Text(
                        text = "Stok bahan & harga beli rata-rata diperbarui, dan total pembayaran ${formatRupiah(totalActualCost)} otomatis masuk Kas Keluar kategori Bahan Baku.",
                        style = MaterialTheme.typography.labelSmall,
                        color = InfoOnContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                items.forEach { item ->
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "${item.ingredientName} (Disetujui: ${item.approvedPackQty} ${item.packLabel})",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            OutlinedTextField(
                                value = qtyTextMap[item.ingredientId].orEmpty(),
                                onValueChange = { raw ->
                                    qtyTextMap[item.ingredientId] = raw.filter { it.isDigit() || it == '.' || it == ',' }
                                },
                                label = { Text("Qty Aktual Masuk (${item.unit})") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = costTextMap[item.ingredientId].orEmpty(),
                                onValueChange = { raw ->
                                    costTextMap[item.ingredientId] = raw.filter(Char::isDigit)
                                },
                                label = { Text("Harga Beli Aktual Total (Rp)") },
                                prefix = { Text("Rp ") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = supplierName,
                    onValueChange = { supplierName = it },
                    label = { Text("Nama Supplier") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = receiptNotes,
                    onValueChange = { receiptNotes = it },
                    label = { Text("Catatan Penerimaan (opsional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val inputs = items.map { item ->
                        PosOperationsCalculator.ReceivedRequisitionInput(
                            ingredientId = item.ingredientId,
                            actualBaseQty = qtyTextMap[item.ingredientId]
                                ?.replace(',', '.')
                                ?.toDoubleOrNull()
                                ?: item.activeBaseQty(RequisitionStatus.DISETUJUI),
                            actualTotalCost = costTextMap[item.ingredientId]
                                ?.toLongOrNull()
                                ?: item.lineEstimatedTotal(RequisitionStatus.DISETUJUI)
                        )
                    }
                    onConfirmReceive(inputs, supplierName.trim(), receiptNotes.trim())
                },
                enabled = allValid && supplierName.isNotBlank(),
                modifier = Modifier.testTag("confirm_receive_approved_stock_btn")
            ) {
                Text("Simpan Stok Masuk")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
