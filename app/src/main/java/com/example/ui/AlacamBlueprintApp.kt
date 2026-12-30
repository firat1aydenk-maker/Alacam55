package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.AppTab
import com.example.ui.screens.ArchitectureScreen
import com.example.ui.screens.DataSignsScreen
import com.example.ui.screens.RoadmapCodeScreen
import com.example.ui.screens.UrpPerfScreen
import com.example.ui.screens.VpsScaleScreen
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch

@Composable
fun AlacamBlueprintApp(
    viewModel: BlueprintViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val urpMetrics = remember(
        uiState.deviceTier,
        uiState.dynamicShadows,
        uiState.aoiRadiusMeters,
        uiState.visibleCrowds,
        uiState.astcEnabled
    ) {
        viewModel.calculateUrpBudget(uiState)
    }
    val vpsMetrics = remember(uiState.simulatedCcu) {
        viewModel.calculateVpsMetrics(uiState.simulatedCcu)
    }

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val copyToClipboard: (String, String) -> Unit = { label, text ->
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
        scope.launch {
            snackbarHostState.showSnackbar("$label panoya kopyalandı")
        }
    }

    // Back press on secondary tabs returns to Architecture home tab
    BackHandler(enabled = uiState.selectedTab != AppTab.ARCHITECTURE) {
        viewModel.selectTab(AppTab.ARCHITECTURE)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                AlacamTopBar(selectedTab = uiState.selectedTab)
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 4.dp
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = uiState.selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon(selected),
                                        contentDescription = tab.label,
                                        modifier = Modifier.size(22.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.shortLabel(),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primary,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.weight(1f))
                        AppTab.entries.forEach { tab ->
                            val selected = uiState.selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon(selected),
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.shortLabel()) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag("rail_${tab.route}")
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                AnimatedContent(
                    targetState = uiState.selectedTab,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "tabTransition",
                    modifier = Modifier.weight(1f)
                ) { tab ->
                    when (tab) {
                        AppTab.ARCHITECTURE -> ArchitectureScreen(
                            uiState = uiState,
                            onSelectPacketField = viewModel::selectPacketField,
                            onCopyText = copyToClipboard
                        )

                        AppTab.DATA_SIGNS -> DataSignsScreen(
                            uiState = uiState,
                            onSelectPoi = viewModel::selectPoi,
                            onDraftNameChange = viewModel::updateDraftSignName,
                            onDraftReasonChange = viewModel::updateDraftReason,
                            onPublishSign = {
                                if (viewModel.publishSignUpdate()) {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Tabela güncellendi • Redis cache temizlendi")
                                    }
                                }
                            }
                        )

                        AppTab.URP_PERF -> UrpPerfScreen(
                            uiState = uiState,
                            metrics = urpMetrics,
                            onSelectTier = viewModel::selectDeviceTier,
                            onToggleShadows = viewModel::toggleDynamicShadows,
                            onAoiRadiusChange = viewModel::updateAoiRadius,
                            onCrowdCountChange = viewModel::updateVisibleCrowds,
                            onToggleAstc = viewModel::toggleAstc
                        )

                        AppTab.VPS_SCALE -> VpsScaleScreen(
                            simulatedCcu = uiState.simulatedCcu,
                            metrics = vpsMetrics,
                            onCcuChange = viewModel::updateSimulatedCcu
                        )

                        AppTab.ROADMAP_CODE -> RoadmapCodeScreen(
                            uiState = uiState,
                            onToggleMilestone = viewModel::toggleMilestone,
                            onSelectCodeTab = viewModel::selectCodeTab,
                            onCopyText = copyToClipboard
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AlacamTopBar(selectedTab: AppTab) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.primary)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "55",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column {
                    Text(
                        text = "ALAÇAM 55 MİMARİ",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = selectedTab.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "URP • 500 CCU",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}

private fun AppTab.icon(selected: Boolean): ImageVector = when (this) {
    AppTab.ARCHITECTURE -> if (selected) Icons.Filled.AccountTree else Icons.Outlined.AccountTree
    AppTab.DATA_SIGNS -> if (selected) Icons.Filled.Storefront else Icons.Outlined.Storefront
    AppTab.URP_PERF -> if (selected) Icons.Filled.Speed else Icons.Outlined.Speed
    AppTab.VPS_SCALE -> if (selected) Icons.Filled.Dns else Icons.Outlined.Dns
    AppTab.ROADMAP_CODE -> if (selected) Icons.Filled.Code else Icons.Outlined.Code
}

private fun AppTab.shortLabel(): String = when (this) {
    AppTab.ARCHITECTURE -> "Mimari"
    AppTab.DATA_SIGNS -> "Tabela"
    AppTab.URP_PERF -> "URP 60"
    AppTab.VPS_SCALE -> "VPS"
    AppTab.ROADMAP_CODE -> "Kod"
}
