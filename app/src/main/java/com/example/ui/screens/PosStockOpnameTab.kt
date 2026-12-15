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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.finance.PosOperationsCalculator
import com.example.data.model.IngredientEntity
import com.example.data.model.IngredientStockOpnameRecord
import com.example.data.model.ShiftSessionEntity
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.formatDateTime
import com.example.ui.theme.CopperAmber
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
import com.example.ui.theme.SageEmerald
import com.example.ui.theme.SageOnContainer
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

@Composable
fun PosStockOpnameTab(
    activeShift: ShiftSessionEntity?,
    currentStaffName: String,
    ingredients: List<IngredientEntity>,
    ingredientOpnames: List<IngredientStockOpnameRecord>,
    requireSoBeforeCloseShift: Boolean,
    hasSubmittedSoForCurrentShift: Boolean,
    onSubmitOpname: (countsByIngredientId: Map<String, Double>, notes: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeIngredients = remember(ingredients) {
        ingredients.filter { it.active }.sortedBy { it.name.lowercase(Locale("id", "ID")) }
    }
    var searchQuery by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    // Input text per ingredientId; refreshes cleanly whenever stock changes after SO submit
    val inputByIngredientId = remember { mutableStateMapOf<String, String>() }
    val latestOpnameId = ingredientOpnames.firstOrNull()?.id.orEmpty()

    LaunchedEffect(activeIngredients, latestOpnameId) {
        val activeIds = activeIngredients.map { it.id }.toSet()
        inputByIngredientId.keys.toList().forEach { id ->
            if (id !in activeIds) inputByIngredientId.remove(id)
        }
        activeIngredients.forEach { ing ->
            if (!inputByIngredientId.containsKey(ing.id)) {
                inputByIngredientId[ing.id] = formatPlainNumberInput(ing.stockQty)
            }
        }
    }

    LaunchedEffect(latestOpnameId) {
        if (latestOpnameId.isNotBlank()) {
            activeIngredients.forEach { ing ->
                inputByIngredientId[ing.id] = formatPlainNumberInput(ing.stockQty)
            }
        }
    }

    val parsedCounts = remember(activeIngredients, inputByIngredientId.toMap()) {
        activeIngredients.associate { ing ->
            val raw = inputByIngredientId[ing.id].orEmpty()
            val parsed = raw.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: ing.stockQty
            ing.id to parsed
        }
    }

    val belowStandardCount = remember(activeIngredients, parsedCounts) {
        activeIngredients.count { ing ->
            val physical = parsedCounts[ing.id] ?: ing.stockQty
            PosOperationsCalculator.evaluateIngredientOpnameBelowStandard(physical, ing.minStockQty)
        }
    }

    val filteredIngredients = remember(activeIngredients, searchQuery) {
        if (searchQuery.isBlank()) activeIngredients
        else activeIngredients.filter { it.name.contains(searchQuery, ignoreCase = true) }
    }

    val recentOpnames = remember(ingredientOpnames) { ingredientOpnames.take(5) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Stock Opname",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    if (activeShift != null) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = if (hasSubmittedSoForCurrentShift) SageContainerDark else if (requireSoBeforeCloseShift) CopperContainerDark else InfoContainerDark
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (hasSubmittedSoForCurrentShift) Icons.Default.CheckCircle else Icons.Default.FactCheck,
                                    contentDescription = null,
                                    tint = if (hasSubmittedSoForCurrentShift) SageOnContainer else if (requireSoBeforeCloseShift) CopperOnContainer else InfoOnContainer,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = when {
                                        hasSubmittedSoForCurrentShift -> "Shift ${activeShift.shiftNumber} • SO Terkirim"
                                        requireSoBeforeCloseShift -> "Shift ${activeShift.shiftNumber} • Wajib SO"
                                        else -> "Shift ${activeShift.shiftNumber} • $currentStaffName"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (hasSubmittedSoForCurrentShift) SageOnContainer else if (requireSoBeforeCloseShift) CopperOnContainer else InfoOnContainer
                                )
                            }
                        }
                    } else {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = InfoContainerDark
                        ) {
                            Text(
                                text = "Boleh diisi kapan saja",
                                style = MaterialTheme.typography.labelSmall,
                                color = InfoOnContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "Hitung bahan di gudang bar, isi stok fisik tiap barang.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (activeIngredients.size > 4) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari bahan baku...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("so_search_input")
                )
            }
        }

        if (filteredIngredients.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.FactCheck,
                    title = "Belum Ada Bahan Aktif",
                    subtitle = "Bahan baku dari POS Gudang akan tampil di sini untuk dihitung stok fisiknya."
                )
            }
        } else {
            items(filteredIngredients, key = { it.id }) { ing ->
                val textValue = inputByIngredientId[ing.id] ?: formatPlainNumberInput(ing.stockQty)
                val physicalQty = parsedCounts[ing.id] ?: ing.stockQty
                val diff = physicalQty - ing.stockQty
                val isBelowStandard = PosOperationsCalculator.evaluateIngredientOpnameBelowStandard(
                    physicalQty = physicalQty,
                    minStockQty = ing.minStockQty
                )

                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isBelowStandard) CoralError.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.testTag("so_item_card_${ing.id}")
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
                                text = ing.name,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = if (isBelowStandard) CoralContainerDark else SageContainerDark
                            ) {
                                Text(
                                    text = if (isBelowStandard) "Di bawah standar" else "Aman",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (isBelowStandard) CoralOnContainer else SageOnContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Text(
                            text = "Sistem ${formatQtyId(ing.stockQty)} ${ing.unit} · Standar minimum ${formatQtyId(ing.minStockQty)} ${ing.unit}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Stok fisik",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = textValue,
                                onValueChange = { raw ->
                                    val filtered = raw.filter { it.isDigit() || it == '.' || it == ',' }
                                    inputByIngredientId[ing.id] = filtered
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                suffix = {
                                    Text(
                                        text = ing.unit,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                textStyle = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("so_physical_input_${ing.id}")
                            )
                            Text(
                                text = "Selisih ${formatSignedQtyId(diff)} ${ing.unit}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = when {
                                    isBelowStandard || diff < -0.001 -> CoralError
                                    diff > 0.001 -> SageEmerald
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }
        }

        if (activeIngredients.isNotEmpty()) {
            item {
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan Stock Opname (opsional)") },
                    placeholder = { Text("Mis. kondisi kemasan, susu tersisa 1 karton...") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("so_notes_input")
                )
            }

            if (belowStandardCount > 0) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = CoralContainerDark,
                        border = BorderStroke(1.dp, CoralError.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = CoralOnContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "$belowStandardCount barang di bawah standar akan otomatis masuk POS Gudang",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = CoralOnContainer
                            )
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        onSubmitOpname(parsedCounts, notes.trim())
                        notes = ""
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GoldPrimary,
                        contentColor = GoldDarkText
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("submit_so_button")
                ) {
                    Icon(Icons.Default.FactCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Kirim Hasil SO", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                }
            }
        }

        if (recentOpnames.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Riwayat Pengiriman SO (${recentOpnames.size})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
            }
            items(recentOpnames, key = { it.id }) { rec ->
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
                                text = "Shift ${rec.shiftNumber} • ${rec.staffName}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = if (rec.belowStandardCount > 0) CopperContainerDark else SageContainerDark
                            ) {
                                Text(
                                    text = if (rec.belowStandardCount > 0) "${rec.belowStandardCount} di bawah standar" else "Semua aman",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (rec.belowStandardCount > 0) CopperOnContainer else SageOnContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "${formatDateTime(rec.createdAtMillis)} • ${rec.totalItems} bahan diperiksa",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (rec.notes.isNotBlank()) {
                            Text(
                                text = "Catatan: ${rec.notes}",
                                style = MaterialTheme.typography.labelSmall,
                                color = CopperAmber
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatPlainNumberInput(value: Double): String {
    val rounded = value.roundToLong()
    return if (abs(value - rounded.toDouble()) < 0.001) {
        rounded.toString()
    } else {
        String.format(Locale.US, "%.1f", value)
    }
}

internal fun formatQtyId(qty: Double): String {
    val nf = NumberFormat.getNumberInstance(Locale("id", "ID")).apply {
        maximumFractionDigits = 1
        minimumFractionDigits = 0
    }
    return nf.format(qty)
}

internal fun formatSignedQtyId(diff: Double): String {
    if (abs(diff) < 0.001) return "0"
    val absFormatted = formatQtyId(abs(diff))
    return if (diff < 0) "-$absFormatted" else "+$absFormatted"
}
