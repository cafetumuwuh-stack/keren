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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.finance.PosOperationsCalculator
import com.example.data.model.BusinessUnit
import com.example.data.model.IngredientEntity
import com.example.data.model.MasterMenuItemEntity
import com.example.data.model.MenuRecipeLineEntity
import com.example.data.model.StockMutationEntity
import com.example.data.model.StockMutationType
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
import com.example.ui.theme.GoldOnContainer
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.InfoContainerDark
import com.example.ui.theme.InfoOnContainer
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SageContainerDark
import com.example.ui.theme.SageEmerald
import com.example.ui.theme.SageOnContainer
import java.util.Locale
import kotlin.math.roundToLong

@Composable
fun WarehouseIngredientsTab(
    ingredients: List<IngredientEntity>,
    stockMutations: List<StockMutationEntity>,
    onSaveIngredient: (IngredientEntity) -> Unit,
    onRecordStockIn: (ingredientId: String, supplier: String, addedQty: Double, totalPrice: Long, notes: String) -> Unit,
    onRecordOpname: (ingredientId: String, physicalQty: Double, applyAdjustment: Boolean, notes: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var search by remember { mutableStateOf("") }
    var showLowOnly by remember { mutableStateOf(false) }
    var mutationFilter by remember { mutableStateOf<StockMutationType?>(null) }
    var showAddIngredient by remember { mutableStateOf(false) }
    var editingIngredient by remember { mutableStateOf<IngredientEntity?>(null) }
    var stockInTarget by remember { mutableStateOf<IngredientEntity?>(null) }
    var opnameTarget by remember { mutableStateOf<IngredientEntity?>(null) }

    val lowStockIngs = remember(ingredients) { ingredients.filter { it.isLowStock } }
    val filteredIngredients = remember(ingredients, search, showLowOnly) {
        ingredients.filter { ing ->
            val matchLow = !showLowOnly || ing.isLowStock
            val matchQ = search.isBlank() || ing.name.contains(search, ignoreCase = true) ||
                ing.category.contains(search, ignoreCase = true)
            matchLow && matchQ
        }
    }
    val filteredMutations = remember(stockMutations, mutationFilter) {
        if (mutationFilter == null) stockMutations.take(30)
        else stockMutations.filter { it.typeEnum() == mutationFilter }.take(30)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (lowStockIngs.isNotEmpty()) {
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = CopperContainerDark.copy(alpha = 0.75f)),
                    border = BorderStroke(1.dp, CopperAmber.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Warning, null, tint = CopperAmber)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${lowStockIngs.size} Bahan Baku Menipis / Habis",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = CopperOnContainer
                            )
                            Text(
                                text = lowStockIngs.take(3).joinToString { "${it.name} (${it.stockQty.toInt()} ${it.unit})" },
                                style = MaterialTheme.typography.bodySmall,
                                color = CopperOnContainer.copy(alpha = 0.9f)
                            )
                        }
                        TextButton(onClick = { showLowOnly = !showLowOnly }) {
                            Text(if (showLowOnly) "Semua" else "Filter")
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Cari bahan baku (susu, kopi, matcha...)") },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ingredient_search_input")
                )
                FilledTonalButton(
                    onClick = { showAddIngredient = true },
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("add_ingredient_button")
                ) {
                    Icon(Icons.Default.Add, null, Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Bahan")
                }
            }
        }

        if (filteredIngredients.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.LocalCafe,
                    title = "Belum Ada Bahan Ditemukan",
                    subtitle = "Tambahkan master bahan (ml/g/pcs) untuk menghitung estimasi cup & HPP resep otomatis."
                )
            }
        } else {
            items(filteredIngredients, key = { it.id }) { ing ->
                val ratio = if (ing.minStockQty > 0.0) {
                    (ing.stockQty / (ing.minStockQty * 3.0)).toFloat().coerceIn(0f, 1f)
                } else 0.7f
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.dp,
                        when {
                            ing.isOutOfStock -> CoralError
                            ing.isLowStock -> CopperAmber
                            else -> MaterialTheme.colorScheme.outlineVariant
                        }
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = ing.name,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = when {
                                            ing.isOutOfStock -> CoralContainerDark
                                            ing.isLowStock -> CopperContainerDark
                                            else -> SageContainerDark
                                        }
                                    ) {
                                        Text(
                                            text = when {
                                                ing.isOutOfStock -> "Habis"
                                                ing.isLowStock -> "Menipis"
                                                else -> "Aman"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = when {
                                                ing.isOutOfStock -> CoralOnContainer
                                                ing.isLowStock -> CopperOnContainer
                                                else -> SageOnContainer
                                            },
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "${ing.category} • Rata-rata ${formatCostPerUnit(ing.costPerUnit, ing.unit)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { editingIngredient = ing },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("edit_ing_${ing.id}")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit ${ing.name}")
                            }
                        }

                        LinearProgressIndicator(
                            progress = { ratio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp),
                            color = when {
                                ing.isOutOfStock -> CoralError
                                ing.isLowStock -> CopperAmber
                                else -> SageEmerald
                            },
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Stok: ${ing.stockQty.toInt()} ${ing.unit} (Min: ${ing.minStockQty.toInt()})",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            ing.estimatedCups?.let { cups ->
                                Text(
                                    text = "≈ $cups cup",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = GoldPrimary
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = { stockInTarget = ing },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("stock_in_btn_${ing.id}")
                            ) {
                                Icon(Icons.Default.AddShoppingCart, null, Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Stok Masuk")
                            }
                            OutlinedButton(
                                onClick = { opnameTarget = ing },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("opname_ing_btn_${ing.id}")
                            ) {
                                Icon(Icons.Default.FactCheck, null, Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Opname")
                            }
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.History, null, tint = GoldPrimary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Mutasi Stok Bahan (${filteredMutations.size})", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = mutationFilter == null,
                        onClick = { mutationFilter = null },
                        label = { Text("Semua") }
                    )
                }
                items(StockMutationType.entries) { type ->
                    FilterChip(
                        selected = mutationFilter == type,
                        onClick = { mutationFilter = type },
                        label = { Text(type.name) }
                    )
                }
            }
        }

        if (filteredMutations.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.History,
                    title = "Belum Ada Mutasi Stok Bahan",
                    subtitle = "Penjualan POS (JUAL), Stok Masuk (MASUK), Opname, dan Void akan tercatat otomatis di sini."
                )
            }
        } else {
            items(filteredMutations, key = { it.id }) { mut ->
                val isPositive = mut.qtyDelta >= 0.0
                val (bg, fg) = when (mut.typeEnum()) {
                    StockMutationType.MASUK -> SageContainerDark to SageOnContainer
                    StockMutationType.JUAL -> InfoContainerDark to InfoOnContainer
                    StockMutationType.OPNAME -> CopperContainerDark to CopperOnContainer
                    StockMutationType.VOID -> GoldContainerDark to GoldOnContainer
                }
                Card(
                    shape = MaterialTheme.shapes.small,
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
                                Surface(shape = MaterialTheme.shapes.small, color = bg) {
                                    Text(
                                        text = mut.type,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = fg,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = mut.ingredientName,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "${mut.notes.ifBlank { mut.referenceId }} • ${formatDateTime(mut.createdAtMillis)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "${if (isPositive) "+" else ""}${mut.qtyDelta.toInt()} ${mut.unit}",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (isPositive) SageEmerald else CoralError
                        )
                    }
                }
            }
        }
    }

    if (showAddIngredient) {
        IngredientEditorDialog(
            initial = null,
            onDismiss = { showAddIngredient = false },
            onSave = { ing ->
                onSaveIngredient(ing)
                showAddIngredient = false
            }
        )
    }

    editingIngredient?.let { target ->
        IngredientEditorDialog(
            initial = target,
            onDismiss = { editingIngredient = null },
            onSave = { ing ->
                onSaveIngredient(ing)
                editingIngredient = null
            }
        )
    }

    stockInTarget?.let { target ->
        IngredientStockInDialog(
            ingredient = target,
            onDismiss = { stockInTarget = null },
            onConfirm = { supplier, addedQty, totalPrice, notes ->
                onRecordStockIn(target.id, supplier, addedQty, totalPrice, notes)
                stockInTarget = null
            }
        )
    }

    opnameTarget?.let { target ->
        IngredientOpnameDialog(
            ingredient = target,
            onDismiss = { opnameTarget = null },
            onConfirm = { physicalQty, applyAdj, notes ->
                onRecordOpname(target.id, physicalQty, applyAdj, notes)
                opnameTarget = null
            }
        )
    }
}

@Composable
fun WarehouseReadOnlyRecipeTab(
    masterMenu: List<MasterMenuItemEntity>,
    recipes: List<MenuRecipeLineEntity>,
    ingredients: List<IngredientEntity>,
    modifier: Modifier = Modifier
) {
    var search by remember { mutableStateOf("") }
    val ingredientsById = remember(ingredients) { ingredients.associateBy { it.id } }
    val recipesByMenuId = remember(recipes) { recipes.groupBy { it.menuId } }

    val barMenus = remember(masterMenu, search) {
        masterMenu.filter { item ->
            item.active &&
                BusinessUnit.fromRaw(item.resolvedBusinessUnit()) == BusinessUnit.BAR &&
                (search.isBlank() || item.name.contains(search, ignoreCase = true))
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = InfoContainerDark.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, InfoOnContainer.copy(alpha = 0.25f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.MenuBook, null, tint = InfoOnContainer)
                    Text(
                        text = "Mode Baca Saja (BOM): Pergudangan dapat melihat takaran resep & ketersediaan bahan per menu Bar. Perubahan resep dan harga hanya dilakukan Manajemen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InfoOnContainer
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Cari menu Bar untuk lihat takaran resep...") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (barMenus.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.MenuBook,
                    title = "Menu Bar Tidak Ditemukan",
                    subtitle = "Belum ada menu Bar aktif yang cocok dengan pencarian."
                )
            }
        } else {
            items(barMenus, key = { it.id }) { menu ->
                val lines = recipesByMenuId[menu.id].orEmpty()
                val avail = PosOperationsCalculator.evaluateMenuStockAvailability(menu, recipesByMenuId, ingredientsById)
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = menu.name,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.weight(1f)
                            )
                            avail.estimatedMaxPortions?.let { maxP ->
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = if (maxP <= 0) CoralContainerDark else SageContainerDark
                                ) {
                                    Text(
                                        text = if (maxP <= 0) "Bahan habis" else "Cukup $maxP cup",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (maxP <= 0) CoralOnContainer else SageOnContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        if (lines.isEmpty()) {
                            Text(
                                text = "Resep BOM belum disetel oleh Manajemen.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            HorizontalDivider()
                            lines.forEach { line ->
                                val ing = ingredientsById[line.ingredientId]
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "• ${line.ingredientName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${line.dosage.toInt()} ${line.ingredientUnit}" +
                                            (ing?.let { " (stok: ${it.stockQty.toInt()})" } ?: ""),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IngredientEditorDialog(
    initial: IngredientEntity?,
    onDismiss: () -> Unit,
    onSave: (IngredientEntity) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var unit by remember { mutableStateOf(initial?.unit ?: "ml") }
    var category by remember { mutableStateOf(initial?.category ?: "Bahan Bar") }
    var packSizeText by remember { mutableStateOf((initial?.packSizeQty ?: 1000.0).toInt().toString()) }
    var packPriceText by remember { mutableStateOf((initial?.packPrice ?: 20_000L).toString()) }
    var stockQtyText by remember { mutableStateOf((initial?.stockQty ?: 5000.0).toInt().toString()) }
    var minStockText by remember { mutableStateOf((initial?.minStockQty ?: 1000.0).toInt().toString()) }
    var cupDoseText by remember { mutableStateOf((initial?.cupDose ?: 100.0).toInt().toString()) }

    val packSize = (packSizeText.toDoubleOrNull() ?: 1.0).coerceAtLeast(1.0)
    val packPrice = packPriceText.toLongOrNull() ?: 0L
    val computedUnitCost = packPrice.toDouble() / packSize

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Tambah Bahan Baku" else "Edit ${initial.name}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Bahan (mis. Susu UHT Full Cream)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Satuan Pemakaian", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("ml", "g", "pcs").forEach { u ->
                        FilterChip(
                            selected = unit == u,
                            onClick = { unit = u },
                            label = { Text(u) }
                        )
                    }
                }
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Kategori Gudang") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = packSizeText,
                        onValueChange = { packSizeText = it.filter(Char::isDigit) },
                        label = { Text("Isi Kemasan ($unit)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = packPriceText,
                        onValueChange = { packPriceText = it.filter(Char::isDigit) },
                        label = { Text("Harga Kemasan (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    text = "Harga rata-rata per $unit: ${formatCostPerUnit(computedUnitCost, unit)}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                    color = GoldPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = stockQtyText,
                        onValueChange = { stockQtyText = it.filter(Char::isDigit) },
                        label = { Text("Stok Saat Ini ($unit)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minStockText,
                        onValueChange = { minStockText = it.filter(Char::isDigit) },
                        label = { Text("Stok Minimum ($unit)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = cupDoseText,
                    onValueChange = { cupDoseText = it.filter(Char::isDigit) },
                    label = { Text("Takaran Referensi per Cup ($unit)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val ing = IngredientEntity(
                        id = initial?.id ?: "",
                        name = name.trim(),
                        unit = unit,
                        packSizeQty = packSize,
                        packPrice = packPrice,
                        costPerUnit = initial?.costPerUnit?.takeIf { it > 0.0 && initial.packPrice == packPrice && initial.packSizeQty == packSize }
                            ?: computedUnitCost,
                        stockQty = stockQtyText.toDoubleOrNull() ?: 0.0,
                        minStockQty = minStockText.toDoubleOrNull() ?: 100.0,
                        cupDose = cupDoseText.toDoubleOrNull() ?: 0.0,
                        category = category.trim().ifBlank { "Bahan Bar" },
                        active = true
                    )
                    onSave(ing)
                },
                enabled = name.isNotBlank()
            ) {
                Text("Simpan Bahan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun IngredientStockInDialog(
    ingredient: IngredientEntity,
    onDismiss: () -> Unit,
    onConfirm: (supplier: String, addedQty: Double, totalPrice: Long, notes: String) -> Unit
) {
    var supplier by remember { mutableStateOf("Supplier Utama Tumuwuh") }
    var addedQtyText by remember { mutableStateOf(ingredient.packSizeQty.toInt().coerceAtLeast(1).toString()) }
    var totalPriceText by remember { mutableStateOf(ingredient.packPrice.coerceAtLeast(0L).toString()) }
    var notes by remember { mutableStateOf("Restock gudang") }

    val addedQty = addedQtyText.toDoubleOrNull() ?: 0.0
    val totalPrice = totalPriceText.toLongOrNull() ?: 0L
    val nextAvgCost = PosOperationsCalculator.computeWeightedAverageCost(
        currentStockQty = ingredient.stockQty,
        currentCostPerUnit = ingredient.costPerUnit,
        addedQty = addedQty,
        addedTotalPrice = totalPrice
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Stok Masuk • ${ingredient.name}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Stok sekarang: ${ingredient.stockQty.toInt()} ${ingredient.unit} (${formatCostPerUnit(ingredient.costPerUnit, ingredient.unit)})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = supplier,
                    onValueChange = { supplier = it },
                    label = { Text("Nama Supplier") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = addedQtyText,
                    onValueChange = { addedQtyText = it.filter(Char::isDigit) },
                    label = { Text("Jumlah Masuk (${ingredient.unit})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = totalPriceText,
                    onValueChange = { totalPriceText = it.filter(Char::isDigit) },
                    label = { Text("Total Harga Beli (Rp)") },
                    prefix = { Text("Rp ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = SageContainerDark.copy(alpha = 0.65f)
                ) {
                    Text(
                        text = "Stok baru: ${(ingredient.stockQty + addedQty).toInt()} ${ingredient.unit}\nHarga rata-rata baru: ${formatCostPerUnit(nextAvgCost, ingredient.unit)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SageOnContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp)
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(supplier, addedQty, totalPrice, notes) },
                enabled = addedQty > 0.0 && supplier.isNotBlank(),
                modifier = Modifier.testTag("confirm_ingredient_stock_in")
            ) {
                Text("Simpan Stok Masuk")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun IngredientOpnameDialog(
    ingredient: IngredientEntity,
    onDismiss: () -> Unit,
    onConfirm: (physicalQty: Double, applyAdjustment: Boolean, notes: String) -> Unit
) {
    var physicalText by remember { mutableStateOf(ingredient.stockQty.toInt().toString()) }
    var applyAdj by remember { mutableStateOf(true) }
    var notes by remember { mutableStateOf("Stock opname rutin") }

    val physical = physicalText.toDoubleOrNull() ?: ingredient.stockQty
    val delta = physical - ingredient.stockQty
    val lossValue = (delta * ingredient.costPerUnit).roundToLong()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Opname Bahan • ${ingredient.name}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Stok Sistem: ${ingredient.stockQty.toInt()} ${ingredient.unit}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily)
                )
                OutlinedTextField(
                    value = physicalText,
                    onValueChange = { physicalText = it.filter(Char::isDigit) },
                    label = { Text("Stok Fisik (${ingredient.unit})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = when {
                        delta < 0 -> CoralContainerDark
                        delta > 0 -> SageContainerDark
                        else -> CopperContainerDark
                    }
                ) {
                    Text(
                        text = "Selisih: ${if (delta > 0) "+" else ""}${delta.toInt()} ${ingredient.unit} (${formatRupiah(lossValue)})",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = when {
                            delta < 0 -> CoralOnContainer
                            delta > 0 -> SageOnContainer
                            else -> CopperOnContainer
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp)
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan Selisih") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = applyAdj, onCheckedChange = { applyAdj = it })
                    Text("Sesuaikan stok sistem ke hasil hitung fisik", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(physical, applyAdj, notes) },
                modifier = Modifier.testTag("confirm_ingredient_opname")
            ) {
                Text("Simpan Opname")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

private fun formatCostPerUnit(cost: Double, unit: String): String =
    "Rp${String.format(Locale.US, "%.1f", cost)}/$unit"
