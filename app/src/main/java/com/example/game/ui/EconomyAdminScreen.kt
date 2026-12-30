package com.example.game.ui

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.game.BusinessNameHistory
import com.example.game.BusinessPoi
import com.example.game.LedgerEntry
import com.example.game.PropertyDoc
import com.example.game.UserProfile
import com.example.ui.components.BlueprintCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.FlagCrimson
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SignalGreen

@Composable
fun EconomyAdminScreen(
    currentUid: String,
    isAdmin: Boolean,
    profile: UserProfile?,
    properties: List<PropertyDoc> = emptyList(),
    businesses: List<BusinessPoi>,
    ledger: List<LedgerEntry>,
    nameHistory: List<BusinessNameHistory>,
    onBuyBusiness: (BusinessPoi) -> Unit,
    onPayRent: (BusinessPoi) -> Unit,
    onRenameBusiness: (BusinessPoi, String, String) -> Unit,
    onAdminUpdateProperty: (PropertyDoc, String, String, Long, Long, Boolean, Boolean, String) -> Unit = { _, _, _, _, _, _, _, _ -> }
) {
    var editingPoiId by remember { mutableStateOf<String?>(null) }
    var draftName by remember { mutableStateOf("") }
    var draftReason by remember { mutableStateOf("Telif/marka uyumu") }

    // Admin property editor state (only rendered when isAdmin == true)
    var adminEditingPropId by remember { mutableStateOf<String?>(null) }
    var admName by remember { mutableStateOf("") }
    var admCategory by remember { mutableStateOf("") }
    var admSalePrice by remember { mutableStateOf("") }
    var admWeeklyRent by remember { mutableStateOf("") }
    var admForSale by remember { mutableStateOf(true) }
    var admForRent by remember { mutableStateOf(true) }
    var admReason by remember { mutableStateOf("Telif/ekonomi güncellemesi") }
    var admValidationError by remember { mutableStateOf<String?>(null) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                BlueprintCard(
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                ) {
                    Text(
                        text = "Kira haftalık. Cebin boş kalmasın!",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "₺${profile?.walletBalance ?: 0}",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${profile?.deliveriesCompleted ?: 0} teslimat • Toplam kazanç: ₺${profile?.totalEarned ?: 0}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (isAdmin && properties.isNotEmpty()) {
                item {
                    SectionHeader(
                        badge = "ADMIN • TELİF & EKONOMİ",
                        title = "Admin Paneli (Canlı Tabela & Fiyat)",
                        subtitle = "İsim, kategori, satış/kira fiyatı ve açık-kapalı bayraklarını sahip/kiracı kilidini bozmadan güncelle."
                    )
                }

                items(properties, key = { "adm_${it.id}" }) { prop ->
                    val expanded = adminEditingPropId == prop.id
                    val bg = parseHexColor(prop.themeBgHex, MaterialTheme.colorScheme.surfaceVariant)
                    val fg = parseHexColor(prop.themeFgHex, MaterialTheme.colorScheme.primary)

                    BlueprintCard(
                        borderColor = if (expanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(bg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Outlined.AdminPanelSettings, null, tint = fg, modifier = Modifier.size(18.dp))
                                }
                                Column {
                                    Text(
                                        text = prop.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${prop.category} • ${if (prop.isHome) "Konut" else "İşletme"} • Sahip: ${if (prop.isOwned) prop.ownerName else "Belediye"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            StatusBadge(text = "v${prop.effectiveNameVersion}", color = MaterialTheme.colorScheme.primary)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Satış: ₺${prop.salePrice} (${if (prop.isForSale) "Açık" else "Kapalı"})",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (prop.isForSale) SignalGreen else FlagCrimson
                                )
                                Text(
                                    text = "Kira: ₺${prop.weeklyRent}/hf (${if (prop.isForRent) "Açık" else "Kapalı"})",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (prop.isForRent) SignalGreen else FlagCrimson
                                )
                                if (prop.isRented) {
                                    Text(
                                        text = "Kiracı kilidi: ${prop.tenantName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    if (expanded) {
                                        adminEditingPropId = null
                                        admValidationError = null
                                    } else {
                                        adminEditingPropId = prop.id
                                        admName = prop.displayName
                                        admCategory = prop.category
                                        admSalePrice = prop.salePrice.toString()
                                        admWeeklyRent = prop.weeklyRent.toString()
                                        admForSale = prop.isForSale
                                        admForRent = prop.isForRent
                                        admReason = "Telif/ekonomi güncellemesi"
                                        admValidationError = null
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("admin_edit_${prop.id}")
                            ) {
                                Icon(Icons.Outlined.Edit, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (expanded) "Vazgeç" else "Düzenle")
                            }
                        }

                        if (expanded) {
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = admName,
                                onValueChange = { admName = it.take(48) },
                                label = { Text("İşletme / Mülk Adı (displayName)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_name_${prop.id}")
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = admCategory,
                                onValueChange = { admCategory = it.take(36) },
                                label = { Text("Kategori (category)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_cat_${prop.id}")
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = admSalePrice,
                                    onValueChange = { admSalePrice = it.filter(Char::isDigit).take(7) },
                                    label = { Text("Satış Fiyatı (₺)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("admin_sale_${prop.id}")
                                )
                                OutlinedTextField(
                                    value = admWeeklyRent,
                                    onValueChange = { admWeeklyRent = it.filter(Char::isDigit).take(6) },
                                    label = { Text("Haftalık Kira (₺)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("admin_rent_${prop.id}")
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Satışa Açık (isForSale)", style = MaterialTheme.typography.bodySmall)
                                Switch(
                                    checked = admForSale,
                                    onCheckedChange = { admForSale = it },
                                    modifier = Modifier.testTag("admin_forsale_${prop.id}")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Kiralamaya Açık (isForRent)", style = MaterialTheme.typography.bodySmall)
                                Switch(
                                    checked = admForRent,
                                    onCheckedChange = { admForRent = it },
                                    modifier = Modifier.testTag("admin_forrent_${prop.id}")
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = admReason,
                                onValueChange = { admReason = it.take(75) },
                                label = { Text("Denetim Gerekçesi (businessNameHistory)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (admValidationError != null) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = admValidationError.orEmpty(),
                                    color = FlagCrimson,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    val sale = admSalePrice.toLongOrNull()
                                    val rent = admWeeklyRent.toLongOrNull()
                                    if (admName.trim().isEmpty()) {
                                        admValidationError = "Ad alanı boş olamaz."
                                    } else if (sale == null || sale < 0L || rent == null || rent < 0L) {
                                        admValidationError = "Geçerli satış/kira fiyatı girin."
                                    } else {
                                        admValidationError = null
                                        onAdminUpdateProperty(
                                            prop,
                                            admName.trim(),
                                            admCategory.trim().ifEmpty { prop.category },
                                            sale,
                                            rent,
                                            admForSale,
                                            admForRent,
                                            admReason.trim()
                                        )
                                        adminEditingPropId = null
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = SignalGreen, contentColor = Color(0xFF0B151E)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("admin_save_${prop.id}")
                            ) {
                                Text("Kaydet & Yayınla (v${prop.effectiveNameVersion + 1})", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            item {
                SectionHeader(
                    badge = if (isAdmin) "Admin Aktif • Canlı Tabela" else "Mülk & Tabela",
                    title = "Alaçam Dükkan Pazarı",
                    subtitle = "Satın aldığın dükkanın tabelasını APK derlemeden canlı haritada değiştirebilirsin."
                )
            }

            items(businesses, key = { it.id }) { poi ->
                val isMine = poi.ownerId == currentUid
                val unowned = poi.ownerId.isEmpty()
                val canRename = isAdmin || isMine
                val bg = parseHexColor(poi.themeBgHex, MaterialTheme.colorScheme.surfaceVariant)
                val fg = parseHexColor(poi.themeFgHex, MaterialTheme.colorScheme.primary)

                BlueprintCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(bg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.Storefront, null, tint = fg, modifier = Modifier.size(20.dp))
                            }
                            Column {
                                Text(
                                    text = poi.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${poi.street} • ${poi.ownerName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        StatusBadge(text = "v${poi.nameVersion}", color = MaterialTheme.colorScheme.secondary)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Fiyat: ₺${poi.buyPrice}", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text("Kira: ₺${poi.weeklyRent}/hf", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (unowned) {
                            Button(
                                onClick = { onBuyBusiness(poi) },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("buy_${poi.id}")
                            ) {
                                Icon(Icons.Outlined.ShoppingBag, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Satın Al")
                            }
                        }
                        if (isMine) {
                            OutlinedButton(
                                onClick = { onPayRent(poi) },
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("rent_${poi.id}")
                            ) {
                                Icon(Icons.Outlined.Payments, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Kira Öde", color = MaterialTheme.colorScheme.secondary)
                            }
                        }
                        if (canRename) {
                            OutlinedButton(
                                onClick = {
                                    editingPoiId = if (editingPoiId == poi.id) null else poi.id
                                    draftName = poi.displayName
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("edit_sign_${poi.id}")
                            ) {
                                Icon(Icons.Outlined.CloudSync, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Tabela")
                            }
                        }
                    }

                    if (editingPoiId == poi.id && canRename) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = draftName,
                            onValueChange = { draftName = it.take(40) },
                            label = { Text("Yeni Canlı Tabela Adı") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = draftReason,
                            onValueChange = { draftReason = it.take(64) },
                            label = { Text("Gerekçe (Denetim İzi)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                onRenameBusiness(poi, draftName, draftReason)
                                editingPoiId = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = SignalGreen, contentColor = Color(0xFF0B151E)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text("Canlı Tabelayı Yayınla (v${poi.nameVersion + 1})", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (nameHistory.isNotEmpty()) {
                item {
                    BlueprintCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.History, null, tint = MaterialTheme.colorScheme.primary)
                            Text("Son Tabela Değişiklikleri", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        nameHistory.take(5).forEach { h ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("${h.oldName} ➜ ${h.newName} (v${h.newVersion})", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                    Text("${h.changedByName} • ${h.reason}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }

            if (ledger.isNotEmpty()) {
                item {
                    BlueprintCard {
                        Text("Hesap Hareketleri (Ekonomi Defteri)", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        ledger.take(12).forEach { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.description, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        text = when (entry.txType) {
                                            "JOB_REWARD" -> "GÖREV ÖDÜLÜ"
                                            "JOB_PENALTY" -> "GÖREV CEZASI"
                                            "BUSINESS_INCOME" -> "İŞ BAŞI GELİRİ"
                                            "VEHICLE_PURCHASE" -> "ARAÇ ALIMI"
                                            "VEHICLE_FUEL" -> "YAKIT"
                                            "VEHICLE_REPAIR" -> "TAMİR"
                                            "RENT_INCOME" -> "KİRA GELİRİ"
                                            "RENT" -> "KİRA GİDERİ"
                                            "BUY_PROPERTY" -> "MÜLK ALIMI"
                                            "RELEASE_PROPERTY" -> "MÜLK DEVİR"
                                            "DELIVERY" -> "TESLİMAT"
                                            "MINIGAME_BUYIN" -> "MASA GİRİŞİ"
                                            "MINIGAME_PAYOUT" -> "MASA KAZANCI"
                                            "MINIGAME_WIN" -> "MASA KAZANCI"
                                            "MINIGAME_FEE" -> "MASA ÜCRETİ"
                                            "SIGNUP_BONUS" -> "BAŞLANGIÇ"
                                            else -> entry.txType
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                val positive = entry.deltaAmount >= 0
                                Text(
                                    text = if (positive) "+₺${entry.deltaAmount}" else "-₺${-entry.deltaAmount}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (positive) SignalGreen else FlagCrimson
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
