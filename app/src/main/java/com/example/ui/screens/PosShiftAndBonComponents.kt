package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CashMovementType
import com.example.data.model.PosOrderStatus
import com.example.data.model.PosPaymentMethod
import com.example.data.model.PosTransactionEntity
import com.example.data.model.ShiftCashMovementEntity
import com.example.data.model.ShiftSessionEntity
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

@Composable
fun ShiftGateCard(
    staffName: String,
    onOpenShift: (shiftNumber: Int, openingCash: Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedShift by remember { mutableIntStateOf(2) }
    var openingCashText by remember { mutableStateOf("200000") }
    val presets = listOf(100_000L, 150_000L, 200_000L, 300_000L)
    val openingCash = openingCashText.toLongOrNull() ?: 0L

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Tumuwuh • NiagaFlow POS",
                    style = MaterialTheme.typography.labelMedium,
                    color = GoldPrimary
                )
                Text(
                    text = "Buka Shift",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "Halo $staffName, pilih shift dan hitung uang di laci sebelum mulai jualan.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf(1, 2, 3).forEach { s ->
                    val isSelected = selectedShift == s
                    Surface(
                        onClick = { selectedShift = s },
                        shape = MaterialTheme.shapes.medium,
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) GoldPrimary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp)
                            .testTag("open_shift_pick_$s")
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Shift $s",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isSelected) GoldOnContainer else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Modal kas awal (uang di laci)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = openingCashText,
                        onValueChange = { openingCashText = it.filter(Char::isDigit) },
                        label = { Text("Nominal Modal Awal (Rp)") },
                        prefix = { Text("Rp ") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("opening_cash_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presets.forEach { nominal ->
                            val selected = openingCash == nominal
                            FilterChip(
                                selected = selected,
                                onClick = { openingCashText = nominal.toString() },
                                label = {
                                    Text(
                                        text = "${nominal / 1000}.000",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("opening_cash_preset_$nominal")
                            )
                        }
                    }
                }
            }
        }

        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = GoldContainerDark.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = GoldPrimary
                    )
                    Text(
                        text = "Penjualan terkunci sampai shift dibuka. Saat tutup shift, sistem menghitung kas seharusnya dan selisih kas otomatis.",
                        style = MaterialTheme.typography.bodySmall,
                        color = GoldOnContainer
                    )
                }
            }
        }

        item {
            Button(
                onClick = { onOpenShift(selectedShift, openingCash) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = GoldPrimary,
                    contentColor = GoldDarkText
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("confirm_open_shift_button")
            ) {
                Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Buka Shift $selectedShift (${formatRupiah(openingCash)})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PosBonTab(
    activeShift: ShiftSessionEntity?,
    openBons: List<PosTransactionEntity>,
    onSettleBon: (txId: String, method: PosPaymentMethod, payAmount: Long, cashTendered: Long) -> Unit,
    onViewReceipt: (PosTransactionEntity) -> Unit,
    onOpenShiftClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var settlingTx by remember { mutableStateOf<PosTransactionEntity?>(null) }
    val totalReceivable = remember(openBons) { openBons.sumOf { it.remainingBon } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = CopperContainerDark),
                border = BorderStroke(1.dp, CopperAmber.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Piutang Bon Berjalan",
                            style = MaterialTheme.typography.labelMedium,
                            color = CopperOnContainer
                        )
                        Text(
                            text = formatRupiah(totalReceivable),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = GoldPrimary
                        )
                        Text(
                            text = "${openBons.size} bon belum lunas • Uang masuk kas saat dilunasi",
                            style = MaterialTheme.typography.bodySmall,
                            color = CopperOnContainer.copy(alpha = 0.85f)
                        )
                    }
                    if (activeShift == null) {
                        OutlinedButton(onClick = onOpenShiftClick) {
                            Text("Buka Shift")
                        }
                    }
                }
            }
        }

        if (openBons.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.CheckCircle,
                    title = "Tidak Ada Bon Belum Lunas",
                    subtitle = "Transaksi yang disimpan sebagai Bayar Nanti akan muncul di sini."
                )
            }
        } else {
            items(openBons, key = { it.id }) { tx ->
                val ageDays = tx.bonAgeDays()
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, CopperAmber.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tx.customerName.ifBlank { "Pelanggan Bon" },
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${tx.receiptNo} • ${formatDateTime(tx.createdAtMillis)} • Umur $ageDays hari",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = CopperContainerDark
                            ) {
                                Text(
                                    text = "BELUM LUNAS",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = CopperOnContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text(
                            text = tx.parsedItems().joinToString(", ") { "${it.qty}x ${it.menuName}" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Sisa Tagihan: ${formatRupiah(tx.remainingBon)}",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = GoldPrimary
                                )
                                if (tx.paidAmount > 0L) {
                                    Text(
                                        text = "Sudah dicicil ${formatRupiah(tx.paidAmount)} dari ${formatRupiah(tx.total)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SageEmerald
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onViewReceipt(tx) },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Struk")
                                }
                                Button(
                                    onClick = { settlingTx = tx },
                                    enabled = activeShift != null,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("settle_bon_btn_${tx.id}")
                                ) {
                                    Text("Lunasi")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    settlingTx?.let { target ->
        SettleBonDialog(
            tx = target,
            onDismiss = { settlingTx = null },
            onConfirm = { method, payAmount, cashTendered ->
                onSettleBon(target.id, method, payAmount, cashTendered)
                settlingTx = null
            }
        )
    }
}

@Composable
private fun SettleBonDialog(
    tx: PosTransactionEntity,
    onDismiss: () -> Unit,
    onConfirm: (method: PosPaymentMethod, payAmount: Long, cashTendered: Long) -> Unit
) {
    var selectedMethod by remember { mutableStateOf(PosPaymentMethod.CASH) }
    var payAmountText by remember { mutableStateOf(tx.remainingBon.toString()) }
    var cashTenderedText by remember { mutableStateOf(tx.remainingBon.toString()) }

    val payAmount = (payAmountText.toLongOrNull() ?: 0L).coerceIn(0L, tx.remainingBon)
    val cashTendered = cashTenderedText.toLongOrNull() ?: payAmount
    val change = if (selectedMethod == PosPaymentMethod.CASH) (cashTendered - payAmount).coerceAtLeast(0L) else 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pelunasan Bon • ${tx.customerName}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${tx.receiptNo} • Sisa tagihan ${formatRupiah(tx.remainingBon)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(PosPaymentMethod.CASH, PosPaymentMethod.QRIS, PosPaymentMethod.DEBIT).forEach { m ->
                        FilterChip(
                            selected = selectedMethod == m,
                            onClick = { selectedMethod = m },
                            label = { Text(m.label) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                OutlinedTextField(
                    value = payAmountText,
                    onValueChange = {
                        val digits = it.filter(Char::isDigit)
                        payAmountText = digits
                        if (selectedMethod == PosPaymentMethod.CASH) {
                            cashTenderedText = digits
                        }
                    },
                    label = { Text("Nominal Dibayar (Penuh atau Cicilan)") },
                    prefix = { Text("Rp ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (selectedMethod == PosPaymentMethod.CASH) {
                    OutlinedTextField(
                        value = cashTenderedText,
                        onValueChange = { cashTenderedText = it.filter(Char::isDigit) },
                        label = { Text("Uang Tunai Diterima") },
                        prefix = { Text("Rp ") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Kembalian: ${formatRupiah(change)}",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = SageEmerald
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedMethod, payAmount, cashTendered) },
                enabled = payAmount > 0L && (selectedMethod != PosPaymentMethod.CASH || cashTendered >= payAmount),
                modifier = Modifier.testTag("confirm_settle_bon_button")
            ) {
                Text("Konfirmasi Bayar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PosKasTab(
    activeShift: ShiftSessionEntity?,
    cashMovements: List<ShiftCashMovementEntity>,
    onRecordMovement: (type: CashMovementType, category: String, amount: Long, notes: String) -> Unit,
    onOpenShiftClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedType by remember { mutableStateOf(CashMovementType.KELUAR) }
    val outCategories = listOf("Fee & Komisi", "Bahan Baku", "Lain-lain")
    val inCategories = listOf("Modal tambahan", "Lain-lain")
    val categories = if (selectedType == CashMovementType.KELUAR) outCategories else inCategories
    var selectedCategory by remember { mutableStateOf(categories.first()) }
    var amountText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    val shiftMovements = remember(cashMovements, activeShift) {
        if (activeShift != null) cashMovements.filter { it.shiftId == activeShift.id }
        else cashMovements.take(20)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (activeShift == null) {
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = CopperContainerDark),
                    border = BorderStroke(1.dp, CopperAmber.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Buka Shift dulu untuk mencatat Kas Masuk / Keluar.",
                            style = MaterialTheme.typography.bodySmall,
                            color = CopperOnContainer,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = onOpenShiftClick) { Text("Buka Shift") }
                    }
                }
            }
        }

        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Catat Kas Shift",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedType == CashMovementType.KELUAR,
                            onClick = {
                                selectedType = CashMovementType.KELUAR
                                selectedCategory = outCategories.first()
                            },
                            label = { Text("Kas Keluar") },
                            leadingIcon = { Icon(Icons.Default.RemoveCircleOutline, null, Modifier.size(16.dp)) },
                            modifier = Modifier.weight(1f).testTag("kas_type_keluar")
                        )
                        FilterChip(
                            selected = selectedType == CashMovementType.MASUK,
                            onClick = {
                                selectedType = CashMovementType.MASUK
                                selectedCategory = inCategories.first()
                            },
                            label = { Text("Kas Masuk") },
                            leadingIcon = { Icon(Icons.Default.AddCircleOutline, null, Modifier.size(16.dp)) },
                            modifier = Modifier.weight(1f).testTag("kas_type_masuk")
                        )
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        categories.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it.filter(Char::isDigit) },
                        label = { Text("Nominal (Rp)") },
                        prefix = { Text("Rp ") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("kas_amount_input")
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Catatan wajib (mis. Beli es batu / Tambahan receh)") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("kas_notes_input")
                    )
                    val parsedAmount = amountText.toLongOrNull() ?: 0L
                    Button(
                        onClick = {
                            onRecordMovement(selectedType, selectedCategory, parsedAmount, notes)
                            amountText = ""
                            notes = ""
                        },
                        enabled = activeShift != null && parsedAmount > 0L && notes.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("save_kas_movement_button")
                    ) {
                        Text(
                            text = "Simpan ${selectedType.label}",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = if (activeShift != null) "Catatan Kas Shift ${activeShift.shiftNumber} (${shiftMovements.size})" else "Riwayat Kas Shift Terbaru",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
        }

        if (shiftMovements.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.AccountBalanceWallet,
                    title = "Belum Ada Catatan Kas",
                    subtitle = "Semua Kas Masuk (modal receh) dan Kas Keluar (Fee, Bahan, Lain-lain) tercatat di sini."
                )
            }
        } else {
            items(shiftMovements, key = { it.id }) { mov ->
                val isMasuk = mov.typeEnum() == CashMovementType.MASUK
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = if (isMasuk) SageContainerDark else CoralContainerDark
                                ) {
                                    Text(
                                        text = mov.category,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isMasuk) SageOnContainer else CoralOnContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = "Shift ${mov.shiftNumber}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(mov.notes, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "${mov.staffName} • ${formatDateTime(mov.recordedAtMillis)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${if (isMasuk) "+" else "-"}${formatRupiah(mov.amount)}",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (isMasuk) SageEmerald else CoralError
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PosShiftAndHistoryTab(
    activeShift: ShiftSessionEntity?,
    shiftSessions: List<ShiftSessionEntity>,
    posTransactions: List<PosTransactionEntity>,
    currentStaffId: String,
    isManagement: Boolean,
    showCloseDialog: Boolean,
    pendingLogoutAfterClose: Boolean,
    onOpenCloseDialog: () -> Unit,
    onDismissCloseDialog: () -> Unit,
    onOpenShift: (shiftNumber: Int, openingCash: Long) -> Unit,
    onCloseShift: (shiftId: String, physicalCash: Long, notes: String) -> Unit,
    onViewReceiptCopy: (PosTransactionEntity) -> Unit,
    onVoidTransaction: (txId: String, pin: String, reason: String) -> Unit,
    requireSoBeforeCloseShift: Boolean = false,
    hasSubmittedSoForCurrentShift: Boolean = true,
    onNavigateToSoTab: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val soBlockingClose = requireSoBeforeCloseShift && !hasSubmittedSoForCurrentShift
    var voidTargetTx by remember { mutableStateOf<PosTransactionEntity?>(null) }

    val shiftTxs = remember(posTransactions, activeShift, currentStaffId, isManagement) {
        when {
            activeShift != null -> posTransactions.filter { it.shiftId == activeShift.id }
            isManagement -> posTransactions.take(40)
            else -> posTransactions.filter { it.cashierId.equals(currentStaffId, ignoreCase = true) }.take(25)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (activeShift == null) {
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Belum Ada Shift Terbuka",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Buka shift dari tab Kasir atau langsung di bawah untuk mulai menerima transaksi.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            item {
                ShiftGateCard(
                    staffName = currentStaffId,
                    onOpenShift = onOpenShift,
                    modifier = Modifier.height(470.dp)
                )
            }
        } else {
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.5.dp, SageEmerald.copy(alpha = 0.55f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Surface(shape = MaterialTheme.shapes.small, color = SageContainerDark) {
                                    Text(
                                        text = "Shift ${activeShift.shiftNumber} • Terbuka",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = SageOnContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${activeShift.userName} • Dibuka ${formatDateTime(activeShift.openedAtMillis)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${activeShift.transactionCount} trx",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = GoldPrimary
                            )
                        }

                        HorizontalDivider()

                        ShiftMoneyLine("Modal kas awal", activeShift.openingCash)
                        ShiftMoneyLine("(+) Penjualan Cash", activeShift.cashSalesTotal)
                        ShiftMoneyLine("(+) Pelunasan Bon Cash", activeShift.bonCashCollectedTotal)
                        ShiftMoneyLine("(+) Kas Masuk", activeShift.cashInTotal)
                        ShiftMoneyLine("(−) Kas Keluar", -activeShift.cashOutTotal)
                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Kas Seharusnya di Laci",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = formatRupiah(activeShift.kasSeharusnya),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = GoldPrimary
                            )
                        }

                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = InfoContainerDark.copy(alpha = 0.65f)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Cocokkan Mutasi Bank (Non-Tunai)",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = InfoOnContainer
                                )
                                Text(
                                    text = "QRIS: ${formatRupiah(activeShift.qrisSalesTotal)} • Debit: ${formatRupiah(activeShift.debitSalesTotal)} • Pelunasan Non-Tunai: ${formatRupiah(activeShift.bonNonCashCollectedTotal)} • Online: ${formatRupiah(activeShift.onlineSalesTotal)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InfoOnContainer
                                )
                            }
                        }

                        if (soBlockingClose) {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = CopperContainerDark
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Manajemen mewajibkan Stock Opname (SO) bahan sebelum Tutup Shift.",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = CopperOnContainer
                                    )
                                    OutlinedButton(
                                        onClick = onNavigateToSoTab,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("shift_go_to_so_button")
                                    ) {
                                        Text("Isi Stock Opname Sekarang")
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = onOpenCloseDialog,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CoralError,
                                contentColor = GoldDarkText
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("open_close_shift_dialog_button")
                        ) {
                            Icon(Icons.Default.Lock, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Tutup Shift & Hitung Selisih Kas", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Riwayat Transaksi (${shiftTxs.size})",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
        }

        if (shiftTxs.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.ReceiptLong,
                    title = "Belum Ada Transaksi POS",
                    subtitle = "Transaksi yang selesai atau disimpan sebagai Bon akan tampil di sini."
                )
            }
        } else {
            items(shiftTxs, key = { it.id }) { tx ->
                val status = tx.statusEnum()
                val parentShiftClosed = shiftSessions.firstOrNull { it.id == tx.shiftId }?.isOpen == false
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.dp,
                        when (status) {
                            PosOrderStatus.LUNAS -> SageEmerald.copy(alpha = 0.35f)
                            PosOrderStatus.BON -> CopperAmber.copy(alpha = 0.45f)
                            PosOrderStatus.VOID -> CoralError.copy(alpha = 0.45f)
                        }
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${tx.receiptNo} • ${tx.primaryMethodEnum().label}",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Text(
                                    text = "${formatDateTime(tx.createdAtMillis)} • ${tx.cashierName} (Shift ${tx.shiftNumber})" +
                                        if (tx.customerName.isNotBlank()) " • ${tx.customerName}" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = formatRupiah(tx.total),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (status == PosOrderStatus.VOID) CoralError else GoldPrimary
                                )
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = when (status) {
                                        PosOrderStatus.LUNAS -> SageContainerDark
                                        PosOrderStatus.BON -> CopperContainerDark
                                        PosOrderStatus.VOID -> CoralContainerDark
                                    }
                                ) {
                                    Text(
                                        text = status.label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = when (status) {
                                            PosOrderStatus.LUNAS -> SageOnContainer
                                            PosOrderStatus.BON -> CopperOnContainer
                                            PosOrderStatus.VOID -> CoralOnContainer
                                        },
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = tx.parsedItems().joinToString(", ") { "${it.qty}x ${it.menuName}" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (status == PosOrderStatus.VOID && tx.voidReason.isNotBlank()) {
                            Text(
                                text = "Alasan Void: ${tx.voidReason} (${tx.voidedBy})",
                                style = MaterialTheme.typography.labelSmall,
                                color = CoralError
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onViewReceiptCopy(tx) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("reprint_receipt_${tx.id}")
                            ) {
                                Icon(Icons.Default.ReceiptLong, null, Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Cetak Ulang (SALINAN)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (status != PosOrderStatus.VOID && (!parentShiftClosed || isManagement)) {
                                OutlinedButton(
                                    onClick = { voidTargetTx = tx },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralError),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("void_tx_button_${tx.id}")
                                ) {
                                    Icon(Icons.Default.Block, null, Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Void")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCloseDialog && activeShift != null) {
        CloseShiftReconcileDialog(
            shift = activeShift,
            pendingLogoutAfterClose = pendingLogoutAfterClose,
            soBlockingClose = soBlockingClose,
            onNavigateToSoTab = {
                onDismissCloseDialog()
                onNavigateToSoTab()
            },
            onDismiss = onDismissCloseDialog,
            onConfirmClose = { physical, notes ->
                onCloseShift(activeShift.id, physical, notes)
            }
        )
    }

    voidTargetTx?.let { target ->
        VoidTransactionPinDialog(
            tx = target,
            onDismiss = { voidTargetTx = null },
            onConfirmVoid = { pin, reason ->
                onVoidTransaction(target.id, pin, reason)
                voidTargetTx = null
            }
        )
    }
}

@Composable
private fun ShiftMoneyLine(label: String, amount: Long) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = formatRupiah(amount),
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.SemiBold
            ),
            color = if (amount < 0L) CoralError else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun CloseShiftReconcileDialog(
    shift: ShiftSessionEntity,
    pendingLogoutAfterClose: Boolean,
    soBlockingClose: Boolean,
    onNavigateToSoTab: () -> Unit,
    onDismiss: () -> Unit,
    onConfirmClose: (physicalCash: Long, notes: String) -> Unit
) {
    val expected = shift.kasSeharusnya
    var physicalText by remember { mutableStateOf(expected.toString()) }
    var notes by remember { mutableStateOf("") }

    val physical = physicalText.toLongOrNull() ?: 0L
    val variance = physical - expected
    val noteRequiredAndMissing = variance != 0L && notes.isBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tutup Shift ${shift.shiftNumber}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (soBlockingClose) {
                    Surface(shape = MaterialTheme.shapes.small, color = CoralContainerDark) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Stock Opname (SO) shift ini belum dikirim. Kirim hasil SO terlebih dahulu sebelum menutup shift.",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = CoralOnContainer
                            )
                            OutlinedButton(
                                onClick = onNavigateToSoTab,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("dialog_go_to_so_button")
                            ) {
                                Text("Buka Tab SO Sekarang")
                            }
                        }
                    }
                }
                Text(
                    text = "Kas seharusnya di laci: ${formatRupiah(expected)}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                    color = GoldPrimary
                )
                Text(
                    text = "Rekap QRIS + Debit (cek mutasi bank): ${formatRupiah(shift.qrisDebitBankTotal)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = InfoOnContainer
                )
                OutlinedTextField(
                    value = physicalText,
                    onValueChange = { physicalText = it.filter(Char::isDigit) },
                    label = { Text("Hitung Uang Fisik di Laci (Rp)") },
                    prefix = { Text("Rp ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("close_shift_physical_input")
                )
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = if (variance == 0L) SageContainerDark else CoralContainerDark
                ) {
                    Text(
                        text = if (variance == 0L) "Selisih Kas: Rp0 (Sesuai)" else "Selisih Kas: ${formatRupiah(variance)}",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (variance == 0L) SageOnContainer else CoralOnContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp)
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = {
                        Text(if (variance != 0L) "Catatan Selisih (WAJIB diisi)" else "Catatan Shift (opsional)")
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("close_shift_notes_input")
                )
                Text(
                    text = if (pendingLogoutAfterClose) {
                        "Setelah shift ditutup, transaksi terkunci, laporan masuk Manajemen, dan akun otomatis keluar."
                    } else {
                        "Setelah ditutup, transaksi pada shift ini terkunci dan masuk laporan Manajemen."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (pendingLogoutAfterClose) GoldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmClose(physical, notes) },
                enabled = !soBlockingClose && physicalText.isNotBlank() && !noteRequiredAndMissing,
                modifier = Modifier.testTag("confirm_close_shift_button")
            ) {
                Text(if (pendingLogoutAfterClose) "Tutup Shift & Keluar" else "Kunci & Tutup Shift")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
fun VoidTransactionPinDialog(
    tx: PosTransactionEntity,
    onDismiss: () -> Unit,
    onConfirmVoid: (pin: String, reason: String) -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Void Transaksi ${tx.receiptNo}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Total ${formatRupiah(tx.total)} • Membutuhkan PIN Manajemen (default: 2026). Stok bahan baku akan dikembalikan otomatis.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it.filter(Char::isDigit).take(8) },
                    label = { Text("PIN Manajemen") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("void_pin_input")
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Alasan Void (Wajib)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("void_reason_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmVoid(pin, reason) },
                enabled = pin.length >= 4 && reason.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = CoralError, contentColor = GoldDarkText),
                modifier = Modifier.testTag("confirm_void_button")
            ) {
                Text("Void Sekarang")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
