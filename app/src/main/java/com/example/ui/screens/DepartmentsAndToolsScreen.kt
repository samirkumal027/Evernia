package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.app.EverniaStrings
import com.example.app.LocalIsCheckingNetwork
import com.example.app.LocalIsOnline
import com.example.app.LocalRetryNetwork
import com.example.app.OfflineNoticeCard
import com.example.data.DepartmentInfo
import com.example.data.EverniaCatalog
import com.example.data.ToolInfo
import com.example.ui.components.departmentIcon
import com.example.ui.theme.EverniaAnimatedReveal
import com.example.ui.theme.EverniaMotion
import com.example.ui.theme.LocalEverniaThemeExtras
import com.example.ui.theme.everniaBounceClick
import com.example.ui.theme.everniaCardBorder
import com.example.ui.viewmodel.EverniaViewModel

@Composable
fun AllDepartmentsScreen(
    viewModel: EverniaViewModel,
    strings: EverniaStrings,
    onSelectDepartment: (DepartmentInfo) -> Unit,
    onSelectTool: (ToolInfo) -> Unit,
) {
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    var showAddSheet by remember { mutableStateOf(false) }
    var viewAllAZ by remember { mutableStateOf(false) }

    val featuredTools = remember {
        listOf("clock_alarm", "music_studio", "daily_newspaper", "ai_coder", "photo_solver", "formula_vault", "qr_gen", "currency", "translator")
            .mapNotNull { id -> EverniaCatalog.allTools.firstOrNull { it.id == id } }
    }
    val customTools = remember(prefs.customTools) {
        prefs.customTools.map { it.toToolInfo() }.sortedBy { it.name.lowercase(java.util.Locale.ROOT) }
    }
    val groupedAllTools = remember(customTools) {
        (EverniaCatalog.allTools + customTools)
            .sortedBy { it.name.lowercase(java.util.Locale.ROOT) }
            .groupBy { it.name.trim().firstOrNull()?.uppercaseChar()?.let { ch -> if (ch in 'A'..'Z') ch else '#' } ?: '#' }
            .toSortedMap()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header: "Tools" — clean, open, zero fixed count!
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = strings.navTools,
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = strings.toolsSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Button(
                    onClick = { showAddSheet = true },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("add_custom_tool_button"),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.addTool, maxLines = 1)
                }
            }
        }

        // Featured Useful Tool Examples
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = strings.quickExamples,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    featuredTools.forEach { tool ->
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = everniaCardBorder(1.dp),
                            modifier = Modifier
                                .width(168.dp)
                                .clip(MaterialTheme.shapes.large)
                                .everniaBounceClick(pressedScale = 0.94f) { onSelectTool(tool) },
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = tool.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = tool.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        // User-added Custom Tools
        if (customTools.isNotEmpty()) {
            item {
                Text(
                    text = strings.yourAddedTools,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            items(customTools, key = { it.id }) { tool ->
                ToolRowCard(
                    tool = tool,
                    onOpen = { onSelectTool(tool) },
                    onDelete = { viewModel.deleteCustomTool(tool.id) },
                )
            }
        }

        // View Switcher: Categories (A–Z) vs All Tools (A–Z)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (viewAllAZ) "All Tools (A–Z)" else strings.allDepartments,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !viewAllAZ,
                        onClick = { viewAllAZ = false },
                        label = { Text("Categories (A–Z)") },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("tools_filter_categories"),
                    )
                    FilterChip(
                        selected = viewAllAZ,
                        onClick = { viewAllAZ = true },
                        label = { Text("All Tools (A–Z)") },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("tools_filter_az"),
                    )
                }
            }
        }
        if (viewAllAZ) {
            groupedAllTools.forEach { (letter, toolsForLetter) ->
                item(key = "az_header_$letter") {
                    Text(
                        text = letter.toString(),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp, start = 4.dp),
                    )
                }
                items(toolsForLetter, key = { "az_${it.id}" }) { tool ->
                    ToolRowCard(
                        tool = tool,
                        onOpen = { onSelectTool(tool) },
                        onDelete = if (tool.isCustom) ({ viewModel.deleteCustomTool(tool.id) }) else null,
                    )
                }
            }
        } else {
            items(EverniaCatalog.departments, key = { it.id }) { dept ->
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = everniaCardBorder(1.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .everniaBounceClick(pressedScale = 0.96f) { onSelectDepartment(dept) }
                        .testTag("dept_row_${dept.id}"),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(MaterialTheme.shapes.medium)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                departmentIcon(dept.iconKey),
                                contentDescription = dept.name,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = dept.name,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = dept.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        AddCustomToolSheet(
            initialDeptId = "everyday_tools",
            onDismiss = { showAddSheet = false },
            onSave = { name, desc, deptId, actionType, target ->
                viewModel.addCustomTool(name, desc, deptId, actionType, target)
                showAddSheet = false
            },
        )
    }
}

@Composable
fun DepartmentDetailScreen(
    department: DepartmentInfo,
    viewModel: EverniaViewModel,
    strings: EverniaStrings,
    onBack: () -> Unit,
    onOpenTool: (ToolInfo) -> Unit,
) {
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    var showAddSheet by remember { mutableStateOf(false) }

    val combinedTools = remember(department.id, prefs.customTools) {
        val customForDept = prefs.customTools.filter { it.deptId == department.id }.map { it.toToolInfo() }
        (department.tools + customForDept).sortedBy { it.name.lowercase(java.util.Locale.ROOT) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(MaterialTheme.shapes.small)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = departmentIcon(department.iconKey),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = department.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                IconButton(
                    onClick = { showAddSheet = true },
                    modifier = Modifier.testTag("dept_add_tool_button"),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = strings.addTool, tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    text = department.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(combinedTools, key = { it.id }) { tool ->
                ToolRowCard(
                    tool = tool,
                    onOpen = { onOpenTool(tool) },
                    onDelete = if (tool.isCustom) ({ viewModel.deleteCustomTool(tool.id) }) else null,
                )
            }
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = everniaCardBorder(1.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(MaterialTheme.shapes.large)
                        .everniaBounceClick(pressedScale = 0.96f) { showAddSheet = true },
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${strings.addTool} to ${department.shortName}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        AddCustomToolSheet(
            initialDeptId = department.id,
            onDismiss = { showAddSheet = false },
            onSave = { name, desc, deptId, actionType, target ->
                viewModel.addCustomTool(name, desc, deptId, actionType, target)
                showAddSheet = false
            },
        )
    }
}

@Composable
private fun ToolRowCard(
    tool: ToolInfo,
    onOpen: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = everniaCardBorder(1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .everniaBounceClick(pressedScale = 0.96f) { onOpen() }
            .testTag("tool_item_${tool.id}"),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (tool.isCustom) {
                    Text(
                        text = "CUSTOM TOOL",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(
                    text = tool.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = tool.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Remove custom tool", tint = MaterialTheme.colorScheme.error)
                }
            } else {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Open ${tool.name}",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddCustomToolSheet(
    initialDeptId: String,
    onDismiss: () -> Unit,
    onSave: (name: String, description: String, deptId: String, actionType: String, targetValue: String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var deptId by remember { mutableStateOf(initialDeptId) }
    var actionType by remember { mutableStateOf("url") }
    var targetValue by remember { mutableStateOf("") }

    val canSave = name.isNotBlank() && (actionType == "note" || targetValue.isNotBlank())

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Add a New Tool", style = MaterialTheme.typography.titleLarge)
            Text(
                "Create a shortcut for any website, custom AI prompt, or note workspace inside EVERNIA WORLD.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(80) },
                label = { Text("Tool Name") },
                placeholder = { Text("e.g., Currency News, Study Helper") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("new_tool_name_input"),
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it.take(200) },
                label = { Text("Short Description (Optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Text("Tool Type", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = actionType == "url",
                    onClick = { actionType = "url" },
                    label = { Text("Web Link") },
                    leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(16.dp)) },
                )
                FilterChip(
                    selected = actionType == "ai_prompt",
                    onClick = { actionType = "ai_prompt" },
                    label = { Text("AI Prompt") },
                    leadingIcon = { Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
                )
                FilterChip(
                    selected = actionType == "note",
                    onClick = { actionType = "note" },
                    label = { Text("Notes Shortcut") },
                    leadingIcon = { Icon(Icons.Filled.EditNote, contentDescription = null, modifier = Modifier.size(16.dp)) },
                )
            }

            if (actionType == "url") {
                OutlinedTextField(
                    value = targetValue,
                    onValueChange = { targetValue = it.take(800) },
                    label = { Text("Website URL") },
                    placeholder = { Text("https://example.com") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("new_tool_target_input"),
                )
            } else if (actionType == "ai_prompt") {
                OutlinedTextField(
                    value = targetValue,
                    onValueChange = { targetValue = it.take(1200) },
                    label = { Text("AI Prompt / Instruction") },
                    placeholder = { Text("e.g., Help me write a concise summary in Nepali.") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("new_tool_target_input"),
                )
            }

            Text("Section", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                EverniaCatalog.departments.forEach { dept ->
                    FilterChip(
                        selected = deptId == dept.id,
                        onClick = { deptId = dept.id },
                        label = { Text(dept.shortName) },
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = { onSave(name, description, deptId, actionType, targetValue) },
                enabled = canSave,
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("save_new_tool_button"),
                shape = MaterialTheme.shapes.medium,
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Save Tool")
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
fun ToolRunnerScreen(
    tool: ToolInfo,
    viewModel: EverniaViewModel,
    strings: EverniaStrings,
    isGuest: Boolean,
    onBack: () -> Unit,
    onOpenChat: (String?) -> Unit,
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("tool_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(tool.name, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(tool.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        val mode = tool.mode
        val isOnline = LocalIsOnline.current
        val isCheckingNetwork = LocalIsCheckingNetwork.current
        val onRetryNetwork = LocalRetryNetwork.current
        val requiresInternetBanner = mode in setOf(
            "currency",
            "weather",
            "quiz",
            "flashcards",
            "translator",
            "essay_studio",
            "ai_image_gen",
            "poster_studio",
            "poster_studio:business",
            "market",
            "community",
            "chat",
        ) || mode.startsWith("ai_prompt:") ||
            mode.startsWith("custom_ai:") ||
            mode.startsWith("custom_url:") ||
            mode.startsWith("discover")

        if (!isOnline && requiresInternetBanner) {
            OfflineNoticeCard(
                featureName = tool.name,
                isChecking = isCheckingNetwork,
                onRetry = onRetryNetwork,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }

        val reducedMotion = LocalEverniaThemeExtras.current.reducedMotion
        AnimatedContent(
            targetState = tool,
            contentKey = { it.id },
            transitionSpec = { EverniaMotion.screenOpenTransform(forward = true, reducedMotion = reducedMotion) },
            label = "tool_runner_content",
            modifier = Modifier.weight(1f).fillMaxWidth().animateContentSize(),
        ) { activeTool ->
            val mode = activeTool.mode
            when {
            mode == "clock_alarm" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { ClockAlarmTool() }
            mode == "music_studio" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { MusicStudioTool() }
            mode == "calculator" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { StandardCalculatorTool() }
            mode == "age_calc" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { AgeAndDateCalculatorTool() }
            mode == "pct_calc" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { PercentageCalculatorTool() }
            mode == "unit_conv" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { UnitConverterTool() }
            mode == "currency" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { CurrencyConverterTool(viewModel) }
            mode == "word_counter" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { WordCounterTool() }
            mode == "password_gen" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { PasswordGeneratorTool() }
            mode == "random_gen" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { RandomNumberTool() }
            mode == "qr_gen" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { QrStudioTool() }
            mode == "grade_calc" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { GradeCalculatorTool() }
            mode == "bill_splitter" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { BillSplitterTool() }
            mode == "profit_calc" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { ProfitMarginTool() }
            mode == "image_studio" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { ImageStudioTool() }
            mode == "poster_studio" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                CreativePosterStudioTool(viewModel = viewModel, initialTab = 0, presetMode = "poster")
            }
            mode == "poster_studio:business" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                CreativePosterStudioTool(viewModel = viewModel, initialTab = 0, presetMode = "business")
            }
            mode == "password_vault" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { SecureVaultTool() }
            mode == "graph_lab" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { GraphLabTool() }
            mode == "math_proof_lab" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { MathProofLabTool() }
            mode == "study_schedule" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { StudyScheduleTool() }
            mode == "essay_studio" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { EssayStudioTool(viewModel) }
            mode == "ai_image_gen" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                CreativePosterStudioTool(viewModel = viewModel, initialTab = 0, presetMode = "poster")
            }
            mode == "formula_vault" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                FormulaVaultTool(onExplainWithAi = onOpenChat)
            }
            mode == "pomodoro" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                PomodoroStudyTimerTool()
            }
            mode == "speed_math" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                SpeedMathArenaTool()
            }
            mode == "travel_schedule" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                TravelScheduleScreen()
            }
            mode == "tts" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { TextToSpeechTool() }
            mode == "wellness" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { WellnessGuideTool() }
            mode == "breathing" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { BreathingTimerTool() }
            mode == "compass_level" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { CompassLevelTool() }
            mode == "decision_tools" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { DecisionToolsSuite() }
            mode == "electricity_bill" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { ElectricityBillTool() }
            mode == "emergency_sos" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { EmergencySosTool() }
            mode == "emi_sip_calc" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { EmiSipCalculatorTool() }
            mode == "flashlight" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { FlashlightTool() }
            mode == "fuel_calc" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { FuelCostCalculatorTool() }
            mode == "land_converter" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { LandConverterTool() }
            mode == "qr_scanner" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { QrImageScannerTool() }
            mode == "tip_vat_calc" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { TipVatCalculatorTool() }
            mode == "typing_test" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { TypingSpeedTestTool() }
            mode == "aspect_ratio" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { AspectRatioTool() }
            mode == "body_metrics" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { BodyMetricsTool() }
            mode == "color_studio" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { ColorStudioTool() }
            mode == "ci_fd_calc" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { CompoundInterestTool() }
            mode == "fraction_calc" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { FractionRatioTool() }
            mode == "json_formatter" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { JsonFormatterTool() }
            mode == "morse_cipher" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { MorseCipherTool() }
            mode == "tally_counter" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { MultiCounterTallyTool() }
            mode == "base_converter" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { BaseConverterTool() }
            mode == "periodic_table" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { PeriodicTableTool() }
            mode == "roman_numeral" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { RomanNumeralTool() }
            mode == "sleep_cycle" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { SleepCycleCalculatorTool() }
            mode == "text_diff" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { TextDiffTool() }
            mode == "timezone_calc" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { TimeZoneMeetingTool() }
            mode == "unit_price" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { UnitPriceCompareTool() }
            mode == "quiz" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { AiQuizTool(viewModel) }
            mode == "flashcards" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { AiFlashcardsTool(viewModel) }
            mode == "translator" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { AiTranslatorTool(viewModel) }
            mode == "money_ledger" -> MoneyLedgerTool(viewModel, isGuest)
            mode == "notes" -> NotesManagerTool(viewModel, isGuest)
            mode.startsWith("tasks:") -> TasksManagerTool(viewModel, isGuest, mode.removePrefix("tasks:"))
            mode.startsWith("ai_prompt:") -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                AiPromptStudioTool(viewModel, mode.removePrefix("ai_prompt:"))
            }
            mode.startsWith("custom_ai:") -> {
                val prompt = mode.removePrefix("custom_ai:")
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = everniaCardBorder(1.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Custom AI Prompt", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            Text(prompt, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Button(
                        onClick = { onOpenChat(prompt) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Run in Kumal Chat")
                    }
                }
            }
            mode.startsWith("custom_url:") -> {
                val url = mode.removePrefix("custom_url:")
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = everniaCardBorder(1.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(activeTool.name, style = MaterialTheme.typography.titleMedium)
                            Text(url, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Button(
                        onClick = {
                            com.example.app.SmartLinkOpener.openPreferNativeApp(context, url)
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Open App / Website")
                    }
                }
            }
            mode.startsWith("discover") -> DiscoverDirectoryTool(
                filterCategory = mode.substringAfter(":", ""),
                onOpenUrl = { url -> com.example.app.SmartLinkOpener.openPreferNativeApp(context, url) },
            )
            mode == "trivia" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { TriviaArenaTool() }
            mode == "weather" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { WeatherTool(viewModel) }
            mode == "daily_news" -> DailyNewspaperScreen(onAskKumalToSummarize = onOpenChat)
            mode == "market" -> MarketplaceScreen(viewModel, strings, isGuest)
            mode == "community" -> CommunityFeedTool(viewModel, isGuest)
            mode == "chat" -> onOpenChat(null)
            else -> {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text("Select a tool above.", style = MaterialTheme.typography.bodyLarge)
                }
            }
            }
        }
    }
}
