package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.DepartmentInfo
import com.example.data.EverniaCatalog
import com.example.data.ToolInfo
import com.example.ui.theme.everniaBounceClick
import com.example.ui.viewmodel.EverniaViewModel

@Composable
fun SearchScreen(
    viewModel: EverniaViewModel,
    onBack: () -> Unit,
    onOpenTool: (ToolInfo) -> Unit,
    onOpenDepartment: (DepartmentInfo) -> Unit,
    onAskKumal: (String) -> Unit,
) {
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("All") }

    val matchingDepts = EverniaCatalog.departments.filter {
        (filter == "All" || filter == "Departments") &&
            (query.isBlank() || it.name.contains(query, ignoreCase = true) || it.subtitle.contains(query, ignoreCase = true))
    }
    val allAvailableTools = EverniaCatalog.allTools + prefs.customTools.map { it.toToolInfo() }
    val matchingTools = allAvailableTools.filter {
        (filter == "All" || filter == "Tools") &&
            (query.isNotBlank() && (it.name.contains(query, ignoreCase = true) || it.description.contains(query, ignoreCase = true)))
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search tools, market, weather, topics…") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("global_search_input"),
            )
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("All", "Tools", "Departments").forEach { f ->
                FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(f) })
            }
        }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (query.isNotBlank()) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).everniaBounceClick(pressedScale = 0.96f) {
                            viewModel.recordRecentSearch(query)
                            onAskKumal(query)
                        },
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Ask Kumal Chat: \"$query\"", style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            } else if (prefs.recentSearches.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Recent Searches", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            prefs.recentSearches.forEach { term ->
                                AssistChip(onClick = { query = term }, label = { Text(term) })
                            }
                        }
                    }
                }
            }

            items(matchingTools, key = { "tool_${it.id}" }) { tool ->
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).everniaBounceClick(pressedScale = 0.96f) {
                    viewModel.recordRecentSearch(query)
                    onOpenTool(tool)
                }) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("TOOL", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text(tool.name, style = MaterialTheme.typography.titleSmall)
                        Text(tool.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            items(matchingDepts, key = { "dept_${it.id}" }) { dept ->
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).everniaBounceClick(pressedScale = 0.96f) { onOpenDepartment(dept) }) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(dept.shortName.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text(dept.name, style = MaterialTheme.typography.titleSmall)
                        Text(dept.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
