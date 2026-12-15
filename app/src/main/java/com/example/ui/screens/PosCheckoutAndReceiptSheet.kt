package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.finance.PosOperationsCalculator
import com.example.data.model.DiscountPresetEntity
import com.example.data.model.OnlinePlatform
import com.example.data.model.PosCartLine
import com.example.data.model.PosOrderStatus
import com.example.data.model.PosPaymentMethod
import com.example.data.model.PosTransactionEntity
import com.example.data.model.StorePosSettingsEntity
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
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SageContainerDark
import com.example.ui.theme.SageEmerald
import com.example.ui.theme.SageOnContainer

@Composable
fun PosCartSummaryPanel(
    cartLines: List<PosCartLine>,
    customerName: String,
    onCustomerNameChange: (String) -> Unit,
    onUpdateQty: (menuId: String, delta: Int) -> Unit,
    onUpdateNote: (menuId: String, note: String) -> Unit,
    onClearCart: () -> Unit,
    onOpenPayment: (initialMethod: PosPaymentMethod) -> Unit,
    modifier: Modifier = Modifier
) {
    var noteEditingLine by remember { mutableStateOf<PosCartLine?>(null) }
    val subtotal = cartLines.sumOf { it.lineSubtotal }

    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.4f))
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
                Text(
                    text = "Keranjang (${cartLines.sumOf { it.qty }})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                if (cartLines.isNotEmpty()) {
                    TextButton(onClick = onClearCart) {
                        Icon(Icons.Default.DeleteOutline, null, Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Kosongkan")
                    }
                }
            }

            OutlinedTextField(
                value = customerName,
                onValueChange = onCustomerNameChange,
                label = { Text("Nama pelanggan / Meja (wajib jika Bon)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pos_customer_name_input")
            )

            if (cartLines.isEmpty()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Ketuk menu untuk menambahkan pesanan ke keranjang.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(cartLines, key = { it.menuItem.id }) { line ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = line.menuItem.name,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (line.note.isNotBlank()) "Catatan: ${line.note}" else formatRupiah(line.menuItem.price),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (line.note.isNotBlank()) GoldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { noteEditingLine = line },
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Icon(Icons.Default.EditNote, contentDescription = "Catatan item", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = { onUpdateQty(line.menuItem.id, -1) },
                                            modifier = Modifier
                                                .size(40.dp)
                                                .testTag("cart_dec_${line.menuItem.id}")
                                        ) {
                                            Icon(Icons.Default.Remove, contentDescription = "Kurangi", modifier = Modifier.size(18.dp))
                                        }
                                        Text(
                                            text = "${line.qty}",
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            modifier = Modifier.padding(horizontal = 4.dp)
                                        )
                                        IconButton(
                                            onClick = { onUpdateQty(line.menuItem.id, 1) },
                                            modifier = Modifier
                                                .size(40.dp)
                                                .testTag("cart_inc_${line.menuItem.id}")
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = "Tambah", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    Text(
                                        text = formatRupiah(line.lineSubtotal),
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = GoldPrimary,
                                        modifier = Modifier.padding(start = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Total", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                Text(
                    text = formatRupiah(subtotal),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = GoldPrimary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onOpenPayment(PosPaymentMethod.BON) },
                    enabled = cartLines.isNotEmpty(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CopperAmber),
                    border = BorderStroke(1.dp, CopperAmber.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("pos_bayar_nanti_button")
                ) {
                    Text("Bayar Nanti", fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Button(
                    onClick = { onOpenPayment(PosPaymentMethod.CASH) },
                    enabled = cartLines.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GoldPrimary,
                        contentColor = GoldDarkText
                    ),
                    modifier = Modifier
                        .weight(1.3f)
                        .height(50.dp)
                        .testTag("pos_bayar_button")
                ) {
                    Icon(Icons.Default.Payments, null, Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Bayar", fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }

    noteEditingLine?.let { line ->
        var noteText by remember(line.menuItem.id) { mutableStateOf(line.note) }
        AlertDialog(
            onDismissRequest = { noteEditingLine = null },
            title = { Text("Catatan • ${line.menuItem.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Less sugar", "Extra ice", "No ice", "Panas").forEach { q ->
                            FilterChip(
                                selected = noteText.equals(q, true),
                                onClick = { noteText = q },
                                label = { Text(q) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = { Text("Catatan khusus") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateNote(line.menuItem.id, noteText)
                    noteEditingLine = null
                }) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { noteEditingLine = null }) { Text("Batal") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PosPaymentDialog(
    cartLines: List<PosCartLine>,
    initialMethod: PosPaymentMethod,
    initialCustomerName: String,
    settings: StorePosSettingsEntity,
    onDismiss: () -> Unit,
    onSubmitCheckout: (
        customerName: String,
        discountLabel: String,
        discountAmount: Long,
        discountRequiresPin: Boolean,
        managementPinInput: String,
        paymentMethod: PosPaymentMethod,
        cashTendered: Long,
        splitCashAmount: Long,
        onlinePlatform: String,
        onlineCommissionPct: Double
    ) -> Unit
) {
    val subtotal = remember(cartLines) { cartLines.sumOf { it.lineSubtotal } }
    val presets = remember(settings) { settings.parsedDiscounts() }
    var selectedPreset by remember { mutableStateOf<DiscountPresetEntity?>(null) }
    var managementPin by remember { mutableStateOf("") }

    val discountAmount = PosOperationsCalculator.computeDiscountAmount(subtotal, selectedPreset)
    val discountRequiresPin = PosOperationsCalculator.discountRequiresManagementPin(
        subtotal = subtotal,
        preset = selectedPreset,
        maxCashierDiscountPercent = settings.maxCashierDiscountPercent
    )
    val total = (subtotal - discountAmount).coerceAtLeast(0L)

    var method by remember { mutableStateOf(initialMethod) }
    var customerName by remember { mutableStateOf(initialCustomerName) }
    var cashTenderedText by remember(total) { mutableStateOf(total.toString()) }
    var splitCashText by remember(total) { mutableStateOf((total / 2L).toString()) }
    var selectedPlatform by remember { mutableStateOf(OnlinePlatform.GOFOOD) }

    val quickNominals = remember(total) { PosOperationsCalculator.buildQuickCashNominals(total) }
    val cashTendered = cashTenderedText.toLongOrNull() ?: 0L
    val change = (cashTendered - total).coerceAtLeast(0L)
    val splitCash = (splitCashText.toLongOrNull() ?: 0L).coerceIn(0L, total)
    val splitQris = (total - splitCash).coerceAtLeast(0L)

    val commissionPct = when (selectedPlatform) {
        OnlinePlatform.GOFOOD -> settings.gofoodCommissionPct
        OnlinePlatform.GRABFOOD -> settings.grabfoodCommissionPct
        OnlinePlatform.SHOPEEFOOD -> settings.shopeefoodCommissionPct
    }

    val canSubmit = when {
        discountRequiresPin && managementPin.length < 4 -> false
        method == PosPaymentMethod.CASH -> cashTendered >= total
        method == PosPaymentMethod.BON -> customerName.isNotBlank()
        method == PosPaymentMethod.SPLIT -> splitCash in 1L until total
        else -> true
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pembayaran POS") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text("Total tagihan", style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = formatRupiah(total),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = GoldPrimary
                        )
                        if (discountAmount > 0L) {
                            Text(
                                text = "Subtotal ${formatRupiah(subtotal)} • Diskon ${selectedPreset?.label} (-${formatRupiah(discountAmount)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = SageEmerald
                            )
                        }
                    }
                }

                Text("Pilih Metode Bayar", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PosPaymentMethod.entries.forEach { m ->
                        FilterChip(
                            selected = method == m,
                            onClick = { method = m },
                            label = { Text(m.label) },
                            modifier = Modifier.testTag("pay_method_${m.name.lowercase()}")
                        )
                    }
                }

                when (method) {
                    PosPaymentMethod.CASH -> {
                        OutlinedTextField(
                            value = cashTenderedText,
                            onValueChange = { cashTenderedText = it.filter(Char::isDigit) },
                            label = { Text("Uang diterima") },
                            prefix = { Text("Rp ") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pay_cash_tendered_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = cashTendered == total,
                                onClick = { cashTenderedText = total.toString() },
                                label = { Text("Uang pas") },
                                modifier = Modifier.weight(1f)
                            )
                            quickNominals.forEach { nom ->
                                FilterChip(
                                    selected = cashTendered == nom,
                                    onClick = { cashTenderedText = nom.toString() },
                                    label = {
                                        Text(
                                            text = "${nom / 1000}.000",
                                            fontFamily = JetBrainsMonoFamily
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = if (cashTendered >= total) SageContainerDark else CoralContainerDark
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (cashTendered >= total) "Kembalian" else "Kurang",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (cashTendered >= total) SageOnContainer else CoralOnContainer
                                )
                                Text(
                                    text = formatRupiah(if (cashTendered >= total) change else total - cashTendered),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (cashTendered >= total) SageOnContainer else CoralOnContainer
                                )
                            }
                        }
                    }
                    PosPaymentMethod.ONLINE -> {
                        Text("Platform Online & Komisi", style = MaterialTheme.typography.labelMedium)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OnlinePlatform.entries.forEach { plat ->
                                FilterChip(
                                    selected = selectedPlatform == plat,
                                    onClick = { selectedPlatform = plat },
                                    label = { Text(plat.label) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Text(
                            text = "Komisi ${selectedPlatform.label}: ${commissionPct}% (${formatRupiah((total * commissionPct / 100.0).toLong())})",
                            style = MaterialTheme.typography.bodySmall,
                            color = CopperAmber
                        )
                    }
                    PosPaymentMethod.SPLIT -> {
                        OutlinedTextField(
                            value = splitCashText,
                            onValueChange = { splitCashText = it.filter(Char::isDigit) },
                            label = { Text("Sebagian Cash (Rp)") },
                            prefix = { Text("Rp ") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "Sisa via QRIS otomatis: ${formatRupiah(splitQris)}",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = GoldPrimary
                        )
                    }
                    PosPaymentMethod.BON -> {
                        OutlinedTextField(
                            value = customerName,
                            onValueChange = { customerName = it },
                            label = { Text("Nama Pelanggan (Wajib)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pay_bon_customer_input")
                        )
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = CopperContainerDark.copy(alpha = 0.7f)
                        ) {
                            Text(
                                text = "Bayar Nanti: masuk tab Bon sebagai piutang. Stok bahan tetap berkurang sekarang; kas bertambah saat dilunasi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = CopperOnContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    else -> {
                        Text(
                            text = "Pembayaran ${method.label} dicatat ke mutasi bank shift aktif.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (presets.isNotEmpty()) {
                    HorizontalDivider()
                    Text("Diskon Manajemen (opsional)", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = selectedPreset == null,
                            onClick = { selectedPreset = null },
                            label = { Text("Tanpa Diskon") }
                        )
                        presets.forEach { preset ->
                            FilterChip(
                                selected = selectedPreset?.id == preset.id,
                                onClick = { selectedPreset = preset },
                                label = { Text(preset.label) }
                            )
                        }
                    }
                    if (discountRequiresPin) {
                        OutlinedTextField(
                            value = managementPin,
                            onValueChange = { managementPin = it.filter(Char::isDigit).take(8) },
                            label = { Text("PIN Manajemen untuk Diskon Besar (default 2026)") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmitCheckout(
                        customerName,
                        selectedPreset?.label.orEmpty(),
                        discountAmount,
                        discountRequiresPin,
                        managementPin,
                        method,
                        cashTendered,
                        splitCash,
                        selectedPlatform.label,
                        commissionPct
                    )
                },
                enabled = canSubmit,
                colors = ButtonDefaults.buttonColors(
                    containerColor = GoldPrimary,
                    contentColor = GoldDarkText
                ),
                modifier = Modifier.testTag("confirm_pos_checkout_button")
            ) {
                Text(
                    text = if (method == PosPaymentMethod.BON) "Simpan Sebagai Bon" else "Selesaikan Pembayaran",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
fun PosReceiptDialog(
    tx: PosTransactionEntity,
    settings: StorePosSettingsEntity,
    isCopy: Boolean,
    onPrint: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit
) {
    val items = remember(tx.itemsJson) { tx.parsedItems() }
    val status = tx.statusEnum()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Struk Transaksi")
                if (isCopy) {
                    Surface(shape = MaterialTheme.shapes.small, color = GoldContainerDark) {
                        Text(
                            text = "SALINAN",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = GoldOnContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        },
        text = {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = settings.receiptHeader,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = settings.receiptSubHeader,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (isCopy) {
                        Text(
                            text = "*** SALINAN ***",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = GoldPrimary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    ReceiptRow("No", tx.receiptNo)
                    ReceiptRow("Tanggal", formatDateTime(tx.createdAtMillis))
                    ReceiptRow("Kasir", "${tx.cashierName} · Shift ${tx.shiftNumber}")
                    if (tx.customerName.isNotBlank()) {
                        ReceiptRow("Pelanggan", tx.customerName)
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    items.forEach { item ->
                        ReceiptRow("${item.qty} ${item.menuName}", formatRupiah(item.lineSubtotal))
                        if (item.note.isNotBlank()) {
                            Text(
                                text = "  (${item.note})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    if (tx.discountAmount > 0L) {
                        ReceiptRow("Subtotal", formatRupiah(tx.subtotal))
                        ReceiptRow("Diskon (${tx.discountLabel})", "-${formatRupiah(tx.discountAmount)}")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("TOTAL", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        Text(
                            text = formatRupiah(tx.total),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = GoldPrimary
                        )
                    }
                    val methodDisplay = if (tx.onlinePlatform.isNotBlank()) {
                        "${tx.primaryMethodEnum().label} (${tx.onlinePlatform})"
                    } else tx.primaryMethodEnum().label
                    ReceiptRow("Metode", methodDisplay)
                    if (tx.cashTendered > 0L) {
                        ReceiptRow("Tunai", formatRupiah(tx.cashTendered))
                        ReceiptRow("Kembali", formatRupiah(tx.cashChange))
                    }
                    if (tx.remainingBon > 0L) {
                        ReceiptRow("Sisa Bon", formatRupiah(tx.remainingBon))
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = status.label,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = when (status) {
                            PosOrderStatus.LUNAS -> SageEmerald
                            PosOrderStatus.BON -> CopperAmber
                            PosOrderStatus.VOID -> CoralError
                        },
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = settings.receiptFooter,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onPrint,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("receipt_print_button")
                    ) {
                        Icon(Icons.Default.Print, null, Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Cetak")
                    }
                    OutlinedButton(
                        onClick = onShare,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("receipt_share_button")
                    ) {
                        Icon(Icons.Default.Share, null, Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Bagikan")
                    }
                }
                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("receipt_new_tx_button")
                ) {
                    Text(if (isCopy) "Tutup Salinan" else "Transaksi Baru", fontWeight = FontWeight.Bold)
                }
            }
        }
    )
}

@Composable
private fun ReceiptRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily)
        )
    }
}
