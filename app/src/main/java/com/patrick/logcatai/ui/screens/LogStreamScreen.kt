package com.patrick.logcatai.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffold
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.navigation.rememberListDetailPaneScaffoldNavigator
import androidx.compose.material3.adaptive.layout.PaneAdaptedValue
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.metrics.performance.PerformanceMetricsState
import com.patrick.logcatai.data.model.LogEntry
import com.patrick.logcatai.data.model.LogPriority
import com.patrick.logcatai.ui.viewmodel.LogStreamViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun LogStreamScreen(
    viewModel: LogStreamViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val view = LocalView.current
    var showFilterSheet by remember { mutableStateOf(false) }

    // JankStats Context
    val metricsStateHolder = remember(view) {
        PerformanceMetricsState.getHolderForHierarchy(view)
    }

    LaunchedEffect(scrollState.isScrollInProgress) {
        if (scrollState.isScrollInProgress) {
            metricsStateHolder.state?.putState("LogList", "Scrolling")
        } else {
            metricsStateHolder.state?.removeState("LogList")
        }
    }
    
    val navigator = rememberListDetailPaneScaffoldNavigator<LogEntry>()

    // Sync selection with navigator
    LaunchedEffect(uiState.selectedLog) {
        if (uiState.selectedLog != null) {
            navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, uiState.selectedLog)
        } else {
            navigator.navigateTo(ListDetailPaneScaffoldRole.List)
        }
    }

    // Sync navigator back press with selection
    val isDetailVisible = navigator.scaffoldValue[ListDetailPaneScaffoldRole.Detail] == PaneAdaptedValue.Expanded
    val isListVisible = navigator.scaffoldValue[ListDetailPaneScaffoldRole.List] == PaneAdaptedValue.Expanded
    
    BackHandler(enabled = isDetailVisible) {
        viewModel.selectLog(null)
    }

    // Recording animation
    val infiniteTransition = rememberInfiniteTransition(label = "recording")
    val recordingAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "recording_alpha"
    )

    // Launcher for exporting logs
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        uri?.let {
            scope.launch {
                try {
                    context.contentResolver.openOutputStream(it)?.use { outputStream ->
                        val logsText = if (uiState.isRecording) {
                            viewModel.getRecordedLogsText()
                        } else {
                            viewModel.getAllLogsText()
                        }
                        outputStream.write(logsText.toByteArray())
                    }
                } catch (e: Exception) {
                    // Handle export error
                }
            }
        }
    }

    // Auto-scroll to bottom if we are already near the bottom
    LaunchedEffect(uiState.logs.size) {
        val lastVisibleItemIndex = scrollState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
        val isNearBottom = lastVisibleItemIndex >= uiState.logs.size - 5
        
        if (isNearBottom && !scrollState.isScrollInProgress) {
            scrollState.animateScrollToItem((uiState.logs.size - 1).coerceAtLeast(0))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Logcat AI", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    if (isDetailVisible && !isListVisible) {
                        IconButton(onClick = { viewModel.selectLog(null) }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    if (uiState.isRecording) {
                        IconButton(onClick = { viewModel.toggleRecording() }) {
                            Icon(
                                Icons.Default.RadioButtonChecked,
                                contentDescription = "Stop Recording",
                                tint = Color.Red.copy(alpha = recordingAlpha)
                            )
                        }
                    } else {
                        IconButton(onClick = { viewModel.toggleRecording() }) {
                            Icon(Icons.Default.FiberManualRecord, contentDescription = "Start Recording")
                        }
                    }
                    IconButton(onClick = {
                        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                        exportLauncher.launch("logcat_$timestamp.txt")
                    }) {
                        Icon(Icons.Default.Save, contentDescription = "Export Logs")
                    }
                    IconButton(onClick = {
                        val logsText = if (uiState.isRecording) viewModel.getRecordedLogsText() else viewModel.getAllLogsText()
                        val sendIntent: android.content.Intent = android.content.Intent().apply {
                            action = android.content.Intent.ACTION_SEND
                            putExtra(android.content.Intent.EXTRA_TEXT, logsText)
                            type = "text/plain"
                        }
                        val shareIntent = android.content.Intent.createChooser(sendIntent, null)
                        context.startActivity(shareIntent)
                    }) {
                        Icon(Icons.Default.Share, contentDescription = "Share Logs")
                    }
                    IconButton(onClick = { viewModel.clearLogs() }) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = "Clear Logs")
                    }
                    IconButton(onClick = { showFilterSheet = true }) {
                        Icon(Icons.Default.FilterList, contentDescription = "Filter")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { innerPadding ->
        ListDetailPaneScaffold(
            directive = navigator.scaffoldDirective,
            value = navigator.scaffoldValue,
            listPane = {
                LogListPane(
                    uiState = uiState,
                    viewModel = viewModel,
                    scrollState = scrollState,
                    scope = scope
                )
            },
            detailPane = {
                val selectedLog = navigator.currentDestination?.contentKey
                if (selectedLog != null) {
                    LogDetailPane(log = selectedLog)
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Select a log to see details", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            },
            modifier = Modifier.padding(innerPadding)
        )
    }

    if (showFilterSheet) {
        FilterBottomSheet(
            uiState = uiState,
            onDismiss = { showFilterSheet = false },
            onPrioritySelected = { viewModel.updatePriorityFilter(it) },
            onTagChanged = { viewModel.updateTagFilter(it) },
            onPackageChanged = { viewModel.updatePackageFilter(it) },
            onToggleCompact = { viewModel.toggleCompactView() }
        )
    }
}

@Composable
fun LogListPane(
    uiState: com.patrick.logcatai.ui.viewmodel.LogStreamUiState,
    viewModel: LogStreamViewModel,
    scrollState: androidx.compose.foundation.lazy.LazyListState,
    scope: kotlinx.coroutines.CoroutineScope
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Search Bar
        SearchBar(
            query = uiState.filterSearch,
            onQueryChange = { viewModel.updateSearchFilter(it) },
            isRegex = uiState.isRegexSearch,
            onRegexToggle = { viewModel.toggleRegexSearch() },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )

        // Quick Priority Chips
        PriorityChips(
            selectedPriority = uiState.filterPriority,
            onPrioritySelected = { viewModel.updatePriorityFilter(it) },
            modifier = Modifier.padding(bottom = 8.dp)
        )

        // Log List
        Box(modifier = Modifier.weight(1f)) {
            LazyColumn(
                state = scrollState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(uiState.logs, key = { it.id }) { log ->
                    Box(modifier = Modifier.clickable { viewModel.selectLog(log) }) {
                        LogEntryItem(
                            log = log,
                            isCompact = uiState.isCompactView,
                            searchQuery = uiState.filterSearch,
                            isRegex = uiState.isRegexSearch
                        )
                    }
                    if (!uiState.isCompactView) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        )
                    }
                }
            }

            // Scroll to bottom FAB
            if (scrollState.firstVisibleItemIndex < (uiState.logs.size - 10).coerceAtLeast(0)) {
                SmallFloatingActionButton(
                    onClick = {
                        scope.launch {
                            scrollState.animateScrollToItem(uiState.logs.size - 1)
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(16.dp),
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Icon(Icons.Default.ArrowDownward, contentDescription = "Scroll to bottom")
                }
            }
        }
    }
}

@Composable
fun LogDetailPane(log: LogEntry) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = "Log Detail",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        
        Spacer(modifier = Modifier.height(16.dp))
        
        DetailItem(label = "Timestamp", value = log.timestamp)
        DetailItem(label = "Priority", value = log.priority.label, valueColor = getPriorityColor(log.priority))
        DetailItem(label = "Tag", value = log.tag)
        DetailItem(label = "PID", value = log.pid.toString())
        DetailItem(label = "TID", value = log.tid.toString())
        
        Spacer(modifier = Modifier.height(24.dp))
        
        Text(
            text = "Message",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        
        Spacer(modifier = Modifier.height(8.dp))
        
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = log.message,
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
            )
        }
        
        Spacer(modifier = Modifier.height(24.dp))
        
        Text(
            text = "Original Line",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        
        Spacer(modifier = Modifier.height(8.dp))
        
        Text(
            text = log.originalLine,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun DetailItem(label: String, value: String, valueColor: Color = MaterialTheme.colorScheme.onSurface) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, style = MaterialTheme.typography.bodyMedium, color = valueColor, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    isRegex: Boolean,
    onRegexToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.weight(1f),
            placeholder = { Text("Search logs or tags...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear search")
                    }
                }
            },
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
            )
        )
        Spacer(modifier = Modifier.width(8.dp))
        FilterChip(
            selected = isRegex,
            onClick = onRegexToggle,
            label = { Text(".*", fontWeight = FontWeight.Bold) },
            modifier = Modifier.height(IntrinsicSize.Min)
        )
    }
}

@Composable
fun PriorityChips(
    selectedPriority: LogPriority,
    onPrioritySelected: (LogPriority) -> Unit,
    modifier: Modifier = Modifier
) {
    val priorities = listOf(
        LogPriority.VERBOSE,
        LogPriority.DEBUG,
        LogPriority.INFO,
        LogPriority.WARNING,
        LogPriority.ERROR
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        priorities.forEach { priority ->
            FilterChip(
                selected = selectedPriority == priority,
                onClick = { onPrioritySelected(priority) },
                label = { Text(priority.char.toString()) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = getPriorityColor(priority).copy(alpha = 0.2f),
                    selectedLabelColor = getPriorityColor(priority)
                )
            )
        }
    }
}

@Composable
fun LogEntryItem(
    log: LogEntry,
    isCompact: Boolean = false,
    searchQuery: String = "",
    isRegex: Boolean = false
) {
    val verticalPadding = if (isCompact) 2.dp else 8.dp
    val horizontalPadding = 16.dp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = verticalPadding)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                color = getPriorityColor(log.priority),
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier.size(width = 24.dp, height = if (isCompact) 14.dp else 18.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = log.priority.char.toString(),
                        color = Color.White,
                        fontSize = if (isCompact) 8.sp else 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            
            Spacer(modifier = Modifier.width(8.dp))
            
            Text(
                text = log.tag,
                style = if (isCompact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                color = getPriorityColor(log.priority),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            
            Text(
                text = log.timestamp.split(" ").last(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = if (isCompact) 8.sp else 10.sp
            )
        }
        
        if (!isCompact) {
            Spacer(modifier = Modifier.height(4.dp))
        }
        
        val messageText = buildAnnotatedStringWithHighlight(
            text = log.message,
            query = searchQuery,
            isRegex = isRegex,
            highlightColor = MaterialTheme.colorScheme.primaryContainer
        )

        Text(
            text = messageText,
            style = if (isCompact) {
                MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    lineHeight = 13.sp
                )
            } else {
                MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 16.sp
                )
            },
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun buildAnnotatedStringWithHighlight(
    text: String,
    query: String,
    isRegex: Boolean,
    highlightColor: Color
): AnnotatedString {
    if (query.isEmpty()) return AnnotatedString(text)

    return buildAnnotatedString {
        append(text)
        try {
            val matches = if (isRegex) {
                Regex(query, RegexOption.IGNORE_CASE).findAll(text)
            } else {
                Regex(Regex.escape(query), RegexOption.IGNORE_CASE).findAll(text)
            }

            matches.forEach { match ->
                addStyle(
                    style = SpanStyle(
                        background = highlightColor,
                        fontWeight = FontWeight.Bold
                    ),
                    start = match.range.first,
                    end = match.range.last + 1
                )
            }
        } catch (e: Exception) {
            // Invalid regex, no highlighting
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterBottomSheet(
    uiState: com.patrick.logcatai.ui.viewmodel.LogStreamUiState,
    onDismiss: () -> Unit,
    onPrioritySelected: (LogPriority) -> Unit,
    onTagChanged: (String) -> Unit,
    onPackageChanged: (String) -> Unit,
    onToggleCompact: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .padding(24.dp)
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            Text("Filter & View Settings", style = MaterialTheme.typography.headlineSmall)
            Spacer(modifier = Modifier.height(16.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Compact View", style = MaterialTheme.typography.labelLarge)
                Switch(
                    checked = uiState.isCompactView,
                    onCheckedChange = { _ -> onToggleCompact() }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            
            Text("Minimum Priority", style = MaterialTheme.typography.labelLarge)
            Spacer(modifier = Modifier.height(8.dp))
            PriorityChips(
                selectedPriority = uiState.filterPriority,
                onPrioritySelected = onPrioritySelected
            )
            
            Spacer(modifier = Modifier.height(24.dp))
            
            Text("Tag Filter", style = MaterialTheme.typography.labelLarge)
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = uiState.filterTag,
                onValueChange = onTagChanged,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Filter by tag name...") },
                singleLine = true
            )

            Spacer(modifier = Modifier.height(16.dp))
            
            Text("Package Filter", style = MaterialTheme.typography.labelLarge)
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = uiState.filterPackage,
                onValueChange = onPackageChanged,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Filter by package (e.g. com.example)...") },
                singleLine = true
            )
            
            Spacer(modifier = Modifier.height(32.dp))
            
            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Apply")
            }
        }
    }
}

fun getPriorityColor(priority: LogPriority): Color {
    return when (priority) {
        LogPriority.VERBOSE -> Color(0xFF9E9E9E)
        LogPriority.DEBUG -> Color(0xFF2196F3)
        LogPriority.INFO -> Color(0xFF4CAF50)
        LogPriority.WARNING -> Color(0xFFFF9800)
        LogPriority.ERROR, LogPriority.FATAL -> Color(0xFFF44336)
        else -> Color(0xFF000000)
    }
}
