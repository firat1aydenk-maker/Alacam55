package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.CodeSnippetsRepository
import com.example.model.CodeSnippetTab
import com.example.model.RoadmapMilestone
import com.example.ui.BlueprintUiState
import com.example.ui.components.BlueprintCard
import com.example.ui.components.MonospacePanel
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SignalGreen

@Composable
fun RoadmapCodeScreen(
    uiState: BlueprintUiState,
    onToggleMilestone: (String) -> Unit,
    onSelectCodeTab: (CodeSnippetTab) -> Unit,
    onCopyText: (String, String) -> Unit
) {
    val completedCount = uiState.roadmap.count { it.isCompleted }
    val totalCount = uiState.roadmap.size.coerceAtLeast(1)
    val progress by animateFloatAsState(
        targetValue = completedCount.toFloat() / totalCount.toFloat(),
        label = "roadmapProgress"
    )
    val selectedSnippet = CodeSnippetsRepository.snippets
        .firstOrNull { it.tab == uiState.selectedCodeTab }
        ?: CodeSnippetsRepository.snippets.first()

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                SectionHeader(
                    badge = "Fazlı Teslim Planı",
                    title = "MVP → Pilot → Tam Alaçam",
                    subtitle = "Adımları işaretleyerek teslim ilerlemesini takip edin; ilk üretim kodu iskeletlerini kopyalayın."
                )
            }

            item {
                BlueprintCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Proje İlerlemesi",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$completedCount / $totalCount tamamlandı",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress.coerceAtLeast(0.02f))
                                .height(10.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(SignalGreen)
                        )
                    }
                }
            }

            items(uiState.roadmap, key = { it.id }) { milestone ->
                MilestoneCard(
                    milestone = milestone,
                    onToggle = { onToggleMilestone(milestone.id) }
                )
            }

            item {
                SectionHeader(
                    badge = "Başlangıç Kodları",
                    title = "DTO & Arayüz İskeletleri",
                    subtitle = "JSON manifest, PostgreSQL DDL, Unity C# netcode/HUD ve Node/TS oda sözleşmesi."
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(CodeSnippetTab.entries) { tab ->
                        FilterChip(
                            selected = tab == uiState.selectedCodeTab,
                            onClick = { onSelectCodeTab(tab) },
                            label = {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("code_tab_${tab.name.lowercase()}")
                        )
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = selectedSnippet.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    MonospacePanel(
                        title = selectedSnippet.title,
                        badge = selectedSnippet.tab.language,
                        content = selectedSnippet.code,
                        onCopy = { onCopyText(selectedSnippet.title, it) },
                        copyTestTag = "copy_code_snippet_btn"
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun MilestoneCard(
    milestone: RoadmapMilestone,
    onToggle: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle() }
            .testTag("milestone_${milestone.id}"),
        shape = MaterialTheme.shapes.large,
        color = if (milestone.isCompleted) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            1.dp,
            if (milestone.isCompleted) SignalGreen.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Checkbox(
                checked = milestone.isCompleted,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(
                    checkedColor = SignalGreen,
                    uncheckedColor = MaterialTheme.colorScheme.outline
                )
            )
            Column(modifier = Modifier.weight(1f).padding(top = 4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusBadge(
                        text = milestone.phase,
                        color = if (milestone.isCompleted) SignalGreen else MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = milestone.weekRange,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = milestone.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (milestone.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = milestone.deliverables,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Çıkış kriteri: ${milestone.exitCriteria}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
