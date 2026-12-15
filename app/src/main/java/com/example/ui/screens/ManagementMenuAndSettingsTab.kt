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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.finance.PosOperationsCalculator
import com.example.data.model.BusinessUnit
import com.example.data.model.IngredientEntity
import com.example.data.model.MasterMenuItemEntity
import com.example.data.model.MenuRecipeLineEntity
import com.example.data.model.MenuSegment
import com.example.data.model.PosCategory
import com.example.data.model.StorePosSettingsEntity
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.formatRupiah
import com.example.ui.theme.CopperContainerDark
import com.example.ui.theme.CopperOnContainer
import com.example.ui.theme.CoralContainerDark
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
import java.util.Locale
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManagementMenuAndSettingsTab(
    masterMenu: List<MasterMenuItemEntity>,
    ingredients: List<IngredientEntity>,
    menuRecipes: List<MenuRecipeLineEntity>,
    posSettings: StorePosSettingsEntity,
    onSaveMenuWithRecipes: (MasterMenuItemEntity, List<MenuRecipeLineEntity>) -> Unit,
    onToggleMenuActive: (menuId: String, active: Boolean) -> Unit,
    onSavePosSettings: (StorePosSettingsEntity, newPin: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    var search by remember { mutableStateOf("") }
    var unitFilter by remember { mutableStateOf<BusinessUnit?>(null) }
    var showInactive by remember { mutableStateOf(true) }
    var editingMenu by remember { mutableStateOf<MasterMenuItemEntity?>(null) }
    var showCreateMenuDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    val recipesByMenuId = remember(menuRecipes) { menuRecipes.groupBy { it.menuId } }
    val ingredientsById = remember(ingredients) { ingredients.associateBy { it.id } }

    val filteredMenus = remember(masterMenu, search, unitFilter, showInactive) {
        masterMenu.filter { item ->
            val matchUnit = unitFilter == null || BusinessUnit.fromRaw(item.resolvedBusinessUnit()) == unitFilter
            val matchActive = showInactive || item.active
            val matchQ = search.isBlank() || item.name.contains(search, ignoreCase = true)
            matchUnit && matchActive && matchQ
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Quick Form Header & Settings Trigger
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Kelola Barang, Menu & Resep (BOM)", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Tambah barang Bar, Billiard, atau GOR (FR-B1). Barang terjual tidak dihapus (nonaktif saja).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showCreateMenuDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GoldPrimary,
                                contentColor = GoldDarkText
                            ),
                            modifier = Modifier
                                .weight(1.2f)
                                .height(48.dp)
                                .testTag("mgmt_add_menu_button")
                        ) {
                            Icon(Icons.Default.Add, null, Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tambah Barang", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { showSettingsDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("mgmt_pos_settings_button")
                        ) {
                            Icon(Icons.Default.Settings, null, Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("PIN & Shift", maxLines = 1)
                        }
                    }
                }
            }
        }

        // Search & Filters
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Cari barang / menu Tumuwuh...") },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = unitFilter == null,
                            onClick = { unitFilter = null },
                            label = { Text("Semua") }
                        )
                        BusinessUnit.entries.forEach { u ->
                            FilterChip(
                                selected = unitFilter == u,
                                onClick = { unitFilter = u },
                                label = { Text(u.label) }
                            )
                        }
                    }
                    FilterChip(
                        selected = showInactive,
                        onClick = { showInactive = !showInactive },
                        label = { Text("Nonaktif") }
                    )
                }
            }
        }

        if (filteredMenus.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.MenuBook,
                    title = "Belum Ada Barang Cocok",
                    subtitle = "Tekan Tambah Barang untuk membuat item Bar, Billiard, atau GOR."
                )
            }
        } else {
            items(filteredMenus, key = { it.id }) { menu ->
                val (hppUnit, hppMissing) = PosOperationsCalculator.computeMenuUnitHpp(menu, recipesByMenuId, ingredientsById)
                val hppLong = hppUnit.roundToLong()
                val marginPct = if (menu.price > 0L) ((menu.price - hppLong).toDouble() / menu.price.toDouble()) * 100.0 else 0.0
                val recipeCount = recipesByMenuId[menu.id].orEmpty().size
                val unit = BusinessUnit.fromRaw(menu.resolvedBusinessUnit())

                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(
                        containerColor = if (menu.active) MaterialTheme.colorScheme.surface
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (menu.active) MaterialTheme.colorScheme.outlineVariant else CoralContainerDark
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
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = when (unit) {
                                            BusinessUnit.BAR -> GoldContainerDark
                                            BusinessUnit.GOR -> SageContainerDark
                                            BusinessUnit.BILLIARD -> InfoContainerDark
                                        }
                                    ) {
                                        Text(
                                            text = "${unit.label} · ${menu.resolvedPosCategory()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = when (unit) {
                                                BusinessUnit.BAR -> GoldOnContainer
                                                BusinessUnit.GOR -> SageOnContainer
                                                BusinessUnit.BILLIARD -> InfoOnContainer
                                            },
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (!menu.active) {
                                        Surface(shape = MaterialTheme.shapes.small, color = CoralContainerDark) {
                                            Text(
                                                text = "Nonaktif",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CoralOnContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = menu.name,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { editingMenu = menu },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("edit_menu_${menu.id}")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit ${menu.name}")
                                }
                                Switch(
                                    checked = menu.active,
                                    onCheckedChange = { onToggleMenuActive(menu.id, it) },
                                    modifier = Modifier.testTag("toggle_menu_${menu.id}")
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Harga: ${formatRupiah(menu.price)}",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = GoldPrimary
                            )
                            Text(
                                text = when {
                                    unit != BusinessUnit.BAR -> if (hppLong > 0L) "Biaya: ${formatRupiah(hppLong)}" else "Tanpa stok (HPP Rp0)"
                                    hppMissing && recipeCount == 0 -> "Resep belum diisi"
                                    hppMissing -> "HPP ≈ ${formatRupiah(hppLong)} (sebagian belum lengkap)"
                                    else -> "HPP ${formatRupiah(hppLong)} (${String.format(Locale.US, "%.0f", marginPct)}%)"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (hppMissing && unit == BusinessUnit.BAR) CopperOnContainer else SageEmerald
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateMenuDialog) {
        MenuAndRecipeEditorDialog(
            initial = null,
            initialRecipes = emptyList(),
            ingredients = ingredients,
            onDismiss = { showCreateMenuDialog = false },
            onSave = { menu, lines ->
                onSaveMenuWithRecipes(menu, lines)
                showCreateMenuDialog = false
            }
        )
    }

    editingMenu?.let { target ->
        MenuAndRecipeEditorDialog(
            initial = target,
            initialRecipes = recipesByMenuId[target.id].orEmpty(),
            ingredients = ingredients,
            onDismiss = { editingMenu = null },
            onSave = { menu, lines ->
                onSaveMenuWithRecipes(menu, lines)
                editingMenu = null
            }
        )
    }

    if (showSettingsDialog) {
        PosSettingsAndPinDialog(
            current = posSettings,
            onDismiss = { showSettingsDialog = false },
            onSave = { updated, newPin ->
                onSavePosSettings(updated, newPin)
                showSettingsDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun MenuAndRecipeEditorDialog(
    initial: MasterMenuItemEntity?,
    initialRecipes: List<MenuRecipeLineEntity>,
    ingredients: List<IngredientEntity>,
    onDismiss: () -> Unit,
    onSave: (MasterMenuItemEntity, List<MenuRecipeLineEntity>) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var priceText by remember { mutableStateOf((initial?.price ?: 25_000L).toString()) }
    var unit by remember { mutableStateOf(BusinessUnit.fromRaw(initial?.resolvedBusinessUnit())) }
    var posCategory by remember { mutableStateOf(PosCategory.fromRaw(initial?.resolvedPosCategory())) }
    var manualHppText by remember { mutableStateOf((initial?.manualHpp ?: 0L).toString()) }
    var active by remember { mutableStateOf(initial?.active ?: true) }

    val recipeDraft = remember {
        mutableStateListOf<MenuRecipeLineEntity>().apply { addAll(initialRecipes) }
    }
    var selectedIngredient by remember { mutableStateOf(ingredients.firstOrNull()) }
    var ingExpanded by remember { mutableStateOf(false) }
    var dosageText by remember { mutableStateOf("100") }

    val ingredientsById = remember(ingredients) { ingredients.associateBy { it.id } }
    val priceVal = priceText.toLongOrNull() ?: 0L
    val manualHppVal = manualHppText.toLongOrNull() ?: 0L
    val computedRecipeHpp = remember(recipeDraft.toList(), ingredientsById, unit, manualHppVal) {
        if (unit != BusinessUnit.BAR) manualHppVal.toDouble()
        else recipeDraft.sumOf { line ->
            val ing = ingredientsById[line.ingredientId]
            line.dosage * (ing?.costPerUnit ?: 0.0)
        }
    }
    val marginPct = if (priceVal > 0L) ((priceVal - computedRecipeHpp) / priceVal.toDouble()) * 100.0 else 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Tambah Barang Baru" else "Ubah Barang • ${initial.name}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Barang / Paket *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("menu_editor_name")
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it.filter(Char::isDigit) },
                    label = { Text("Harga Jual (Rp) *") },
                    prefix = { Text("Rp ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("menu_editor_price")
                )

                Text("Unit Usaha (FR-B1)", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BusinessUnit.entries.forEach { u ->
                        FilterChip(
                            selected = unit == u,
                            onClick = {
                                unit = u
                                posCategory = when (u) {
                                    BusinessUnit.BAR -> if (posCategory == PosCategory.TAMBAHAN) PosCategory.TAMBAHAN else PosCategory.MINUMAN
                                    BusinessUnit.BILLIARD -> PosCategory.BILLIARD
                                    BusinessUnit.GOR -> PosCategory.GOR
                                }
                            },
                            label = { Text(u.label) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("menu_unit_${u.name.lowercase()}")
                        )
                    }
                }

                if (unit == BusinessUnit.BAR) {
                    Text("Kategori Kasir (Bar)", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(PosCategory.MINUMAN, PosCategory.TAMBAHAN).forEach { cat ->
                            FilterChip(
                                selected = posCategory == cat,
                                onClick = { posCategory = cat },
                                label = { Text(cat.label) }
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text(
                        text = "Resep (BOM) — HPP Otomatis: ${formatRupiah(computedRecipeHpp.roundToLong())} (Margin ${String.format(Locale.US, "%.1f", marginPct)}%)",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = SageEmerald
                    )

                    if (ingredients.isNotEmpty()) {
                        ExposedDropdownMenuBox(
                            expanded = ingExpanded,
                            onExpandedChange = { ingExpanded = !ingExpanded }
                        ) {
                            OutlinedTextField(
                                value = selectedIngredient?.let { "${it.name} (${it.unit})" } ?: "Pilih bahan",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Pilih Bahan") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = ingExpanded) },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = ingExpanded,
                                onDismissRequest = { ingExpanded = false }
                            ) {
                                ingredients.forEach { ing ->
                                    DropdownMenuItem(
                                        text = { Text("${ing.name} (${ing.unit})") },
                                        onClick = {
                                            selectedIngredient = ing
                                            ingExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = dosageText,
                                onValueChange = { dosageText = it.filter(Char::isDigit) },
                                label = { Text("Takaran (${selectedIngredient?.unit ?: "ml"})") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            FilledTonalButton(
                                onClick = {
                                    val ing = selectedIngredient ?: return@FilledTonalButton
                                    val dose = dosageText.toDoubleOrNull() ?: 0.0
                                    if (dose > 0.0) {
                                        val idx = recipeDraft.indexOfFirst { it.ingredientId == ing.id }
                                        val newLine = MenuRecipeLineEntity(
                                            menuId = initial?.id ?: "",
                                            menuName = name.trim(),
                                            ingredientId = ing.id,
                                            ingredientName = ing.name,
                                            ingredientUnit = ing.unit,
                                            dosage = dose
                                        )
                                        if (idx >= 0) recipeDraft[idx] = newLine else recipeDraft.add(newLine)
                                    }
                                },
                                modifier = Modifier.height(52.dp)
                            ) {
                                Text("+ Bahan")
                            }
                        }
                    }

                    recipeDraft.forEachIndexed { idx, line ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${line.ingredientName}: ${line.dosage.toInt()} ${line.ingredientUnit}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { recipeDraft.removeAt(idx) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus bahan", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = manualHppText,
                        onValueChange = { manualHppText = it.filter(Char::isDigit) },
                        label = { Text("HPP Manual Opsional (default Rp0)") },
                        prefix = { Text("Rp ") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Unit ${unit.label} tidak mengurangi stok bahan gudang otomatis.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (initial != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (initial.everSold) "Aktif (pernah terjual — tidak bisa dihapus)" else "Barang Aktif di Kasir",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Switch(checked = active, onCheckedChange = { active = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val seg = when (unit) {
                        BusinessUnit.BAR -> MenuSegment.MINUMAN.name
                        BusinessUnit.BILLIARD -> MenuSegment.BILLIARD.name
                        BusinessUnit.GOR -> MenuSegment.GOR.name
                    }
                    val menu = MasterMenuItemEntity(
                        id = initial?.id ?: "",
                        name = name.trim(),
                        segment = seg,
                        businessUnit = unit.name,
                        posCategory = posCategory.label,
                        price = priceVal,
                        manualHpp = if (unit == BusinessUnit.BAR) 0L else manualHppVal,
                        active = active,
                        everSold = initial?.everSold ?: false
                    )
                    val lines = if (unit == BusinessUnit.BAR) recipeDraft.toList() else emptyList()
                    onSave(menu, lines)
                },
                enabled = name.isNotBlank() && priceVal > 0L,
                modifier = Modifier.testTag("save_menu_editor_button")
            ) {
                Text("Simpan Barang")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun PosSettingsAndPinDialog(
    current: StorePosSettingsEntity,
    onDismiss: () -> Unit,
    onSave: (StorePosSettingsEntity, newPin: String?) -> Unit
) {
    var blockOutOfStock by remember { mutableStateOf(current.blockOutOfStock) }
    var requireSoBeforeCloseShift by remember { mutableStateOf(current.requireSoBeforeCloseShift) }
    var maxDiscText by remember { mutableStateOf(current.maxCashierDiscountPercent.toInt().toString()) }
    var s12AllowanceText by remember { mutableStateOf(current.shift12Allowance.toString()) }
    var s3AllowanceText by remember { mutableStateOf(current.shift3Allowance.toString()) }
    var gofoodCommText by remember { mutableStateOf(current.gofoodCommissionPct.toInt().toString()) }
    var grabfoodCommText by remember { mutableStateOf(current.grabfoodCommissionPct.toInt().toString()) }
    var newPin by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Lock, null, tint = GoldPrimary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Pengaturan POS & PIN Manajemen")
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Blokir jual jika bahan habis", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Switch(checked = blockOutOfStock, onCheckedChange = { blockOutOfStock = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Wajibkan Stock Opname (SO) sebelum Tutup Shift",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = requireSoBeforeCloseShift,
                        onCheckedChange = { requireSoBeforeCloseShift = it },
                        modifier = Modifier.testTag("toggle_require_so_before_close")
                    )
                }
                OutlinedTextField(
                    value = maxDiscText,
                    onValueChange = { maxDiscText = it.filter(Char::isDigit) },
                    label = { Text("Batas Diskon Kasir Tanpa PIN (%)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = s12AllowanceText,
                        onValueChange = { s12AllowanceText = it.filter(Char::isDigit) },
                        label = { Text("Tarif Shift 1 & 2 (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = s3AllowanceText,
                        onValueChange = { s3AllowanceText = it.filter(Char::isDigit) },
                        label = { Text("Tarif Shift 3 (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = gofoodCommText,
                        onValueChange = { gofoodCommText = it.filter(Char::isDigit) },
                        label = { Text("Komisi GoFood (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = grabfoodCommText,
                        onValueChange = { grabfoodCommText = it.filter(Char::isDigit) },
                        label = { Text("Komisi GrabFood (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { newPin = it.filter(Char::isDigit).take(8) },
                    label = { Text("Ubah PIN Manajemen (min 4 angka, default 2026)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val updated = current.copy(
                        blockOutOfStock = blockOutOfStock,
                        requireSoBeforeCloseShift = requireSoBeforeCloseShift,
                        maxCashierDiscountPercent = (maxDiscText.toDoubleOrNull() ?: 10.0).coerceIn(0.0, 100.0),
                        shift12Allowance = s12AllowanceText.toLongOrNull() ?: current.shift12Allowance,
                        shift3Allowance = s3AllowanceText.toLongOrNull() ?: current.shift3Allowance,
                        gofoodCommissionPct = gofoodCommText.toDoubleOrNull() ?: current.gofoodCommissionPct,
                        grabfoodCommissionPct = grabfoodCommText.toDoubleOrNull() ?: current.grabfoodCommissionPct
                    )
                    onSave(updated, newPin.takeIf { it.length >= 4 })
                },
                enabled = newPin.isEmpty() || newPin.length >= 4,
                modifier = Modifier.testTag("save_pos_settings_button")
            ) {
                Text("Simpan Pengaturan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
