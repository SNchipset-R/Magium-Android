package com.magium.rust.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.magium.rust.SaveSlotSummaryDto
import com.magium.rust.ui.theme.LocalMagiumPalette

private enum class ImportTarget { SLOT, ACHIEVEMENTS, ALL, SMART }

@Composable
fun SavesScreen(
    saves: List<SaveSlotSummaryDto>,
    hasCheckpoint: Boolean,
    hasQuickSave: Boolean,
    ui: Map<String, String>,
    bottomContentPadding: PaddingValues,
    onQuickSave: () -> Unit,
    onQuickLoad: () -> Unit,
    onLoadCheckpoint: () -> Unit,
    onSaveSlot: (Int) -> Unit,
    onLoadSlot: (Int) -> Unit,
    onRenameSlot: (Int, String) -> Unit,
    onDeleteSlot: (Int) -> Unit,
    onExportSlot: (Int) -> Unit,
    onImportSlot: (Int, String) -> Unit,
    onImportSmart: (Int, String) -> Unit,
    onExportAchievements: () -> Unit,
    onImportAchievements: (String) -> Unit,
    onExportAll: () -> Unit,
    onExportAllToWriter: ((String) -> Unit) -> Unit,
    onImportAll: (String) -> Unit,
    onJumpToBook: (Int, Boolean) -> Unit,
) {
    val p = LocalMagiumPalette.current
    val context = LocalContext.current
    var page by remember { mutableIntStateOf(0) }
    var overwriteSlot by remember { mutableStateOf<Int?>(null) }
    var renameSlot by remember { mutableStateOf<SaveSlotSummaryDto?>(null) }
    var deleteSlot by remember { mutableStateOf<Int?>(null) }
    var importDialog by remember { mutableStateOf<Pair<ImportTarget, Int>?>(null) }
    var importInput by remember { mutableStateOf("") }
    var showImportGuide by remember { mutableStateOf(false) }
    var roseSavedChoice by remember { mutableStateOf(true) }

    // Android SAF file picker — import any backup/save file (.txt, .json, .ini, .sav) with zero storage permissions!
    val firstFreeSlot = saves.firstOrNull { !it.occupied }?.index ?: 0
    val openFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()?.let { text ->
                onImportSmart(firstFreeSlot, text)
            }
        }
    }

    // Android SAF file saver — export full backup to Downloads/Drive as a .txt file!
    val saveFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        if (uri != null) {
            onExportAllToWriter { encoded ->
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(encoded) }
                }
            }
        }
    }

    // Step-by-Step Old Save Import Guide & No-Root Book Jump Dialog
    if (showImportGuide) {
        AlertDialog(
            onDismissRequest = { showImportGuide = false },
            containerColor = p.surfaceElevated,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.MoveToInbox, contentDescription = null, tint = p.gold)
                    Text("Import Old Magium Saves", color = p.gold, style = MaterialTheme.typography.titleLarge)
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    GuideStepCard(
                        step = "1. From MagiumJS / Web / Community App",
                        body = "Open old Magium → Menu → Save / Load → Export All. Copy the save code (or save it as a .txt file), then tap \"Paste Save Code\" or \"Import from File\" here.",
                    )
                    GuideStepCard(
                        step = "2. From Original Play Store Magium",
                        body = "Android security prevents another app from overwriting com.magiumgames.magium unless signed with the original author's private key, and blocks non-root apps (including ADB Shizuku) from reading /data/data/.\n\n• If rooted or using OrangeFox Recovery: copy files from /data/data/com.magiumgames.magium/files/ to Downloads, then tap \"Import from File\" here (legacy INI & JSON supported).\n• Without root: use Quick Book Start below to jump directly to Book 2 or Book 3 with full stat points!",
                    )

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = p.surface,
                        border = BorderStroke(1.dp, p.borderAccent),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Quick Book Start (No-Root Transfer)",
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                                color = p.gold,
                            )
                            Text(
                                text = "Continue directly at the start of Book 2 (25 stat pts) or Book 3 (35 stat pts) to recreate your old playthrough.",
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                color = p.textSecondary,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Rose survived Book 1?", style = MaterialTheme.typography.bodyMedium, color = p.textPrimary)
                                Switch(
                                    checked = roseSavedChoice,
                                    onCheckedChange = { roseSavedChoice = it },
                                    colors = SwitchDefaults.colors(checkedThumbColor = p.background, checkedTrackColor = p.gold),
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        showImportGuide = false
                                        onJumpToBook(2, roseSavedChoice)
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, p.gold),
                                ) {
                                    Text("Start Book 2", color = p.gold, fontSize = 12.5.sp)
                                }
                                OutlinedButton(
                                    onClick = {
                                        showImportGuide = false
                                        onJumpToBook(3, roseSavedChoice)
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, p.gold),
                                ) {
                                    Text("Start Book 3", color = p.gold, fontSize = 12.5.sp)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showImportGuide = false
                        openFileLauncher.launch(arrayOf("*/*"))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = p.gold, contentColor = p.background),
                ) {
                    Text("Pick Save File", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportGuide = false }) {
                    Text("Close", color = p.textSecondary)
                }
            },
        )
    }

    // Overwrite confirmation dialog
    overwriteSlot?.let { slotIdx ->
        AlertDialog(
            onDismissRequest = { overwriteSlot = null },
            containerColor = p.surfaceElevated,
            title = { Text("Overwrite Slot $slotIdx?", color = p.textPrimary) },
            text = { Text("This will replace the saved journey in Slot $slotIdx with your current progress.", color = p.textSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveSlot(slotIdx)
                        overwriteSlot = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = p.gold, contentColor = p.background),
                ) { Text("Overwrite") }
            },
            dismissButton = {
                TextButton(onClick = { overwriteSlot = null }) { Text(ui["savesImportCancelText"] ?: "Cancel", color = p.textSecondary) }
            },
        )
    }

    // Rename dialog
    renameSlot?.let { slot ->
        var draft by remember(slot.index) { mutableStateOf(slot.name) }
        AlertDialog(
            onDismissRequest = { renameSlot = null },
            containerColor = p.surfaceElevated,
            title = { Text("Rename Slot ${slot.index}", color = p.textPrimary) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    label = { Text("Save name") },
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenameSlot(slot.index, draft)
                        renameSlot = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = p.gold, contentColor = p.background),
                ) { Text(ui["savesSaveText"] ?: "Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameSlot = null }) { Text(ui["savesImportCancelText"] ?: "Cancel", color = p.textSecondary) }
            },
        )
    }

    // Delete confirmation
    deleteSlot?.let { slotIdx ->
        AlertDialog(
            onDismissRequest = { deleteSlot = null },
            containerColor = p.surfaceElevated,
            title = { Text("Clear Slot $slotIdx?", color = p.textPrimary) },
            text = { Text("This will permanently delete the save stored in Slot $slotIdx.", color = p.textSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSlot(slotIdx)
                        deleteSlot = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = p.failure),
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteSlot = null }) { Text(ui["savesImportCancelText"] ?: "Cancel", color = p.textSecondary) }
            },
        )
    }

    // Import paste modal
    importDialog?.let { (target, slotIdx) ->
        val title = when (target) {
            ImportTarget.SLOT -> "Import into Slot $slotIdx"
            ImportTarget.ACHIEVEMENTS -> ui["savesImportAchievementsText"] ?: "Import Achievements"
            ImportTarget.ALL -> ui["savesImportAllText"] ?: "Import All"
            ImportTarget.SMART -> "Smart Save Importer"
        }
        AlertDialog(
            onDismissRequest = {
                importDialog = null
                importInput = ""
            },
            containerColor = p.surfaceElevated,
            title = { Text(title, color = p.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = when (target) {
                            ImportTarget.ALL -> (ui["savesAllModalText"]
                                ?: "Paste a Magium Export All string. Warning: this will overwrite all your current saves and achievements.")
                                .replace("<br/>", "\n")
                                .replace("<br>", "\n")
                            ImportTarget.SMART -> "Paste any Magium Export All code, single slot code, achievements backup, JSON, or legacy INI save text."
                            else -> ui["savesModalText"] ?: "Paste your Magium LZ-String or Base64 save string below."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = p.textSecondary,
                    )
                    OutlinedTextField(
                        value = importInput,
                        onValueChange = { importInput = it },
                        minLines = 3,
                        maxLines = 6,
                        placeholder = { Text("Paste save string...") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = importInput.isNotBlank(),
                    onClick = {
                        val payload = importInput.trim()
                        when (target) {
                            ImportTarget.SLOT -> onImportSlot(slotIdx, payload)
                            ImportTarget.ACHIEVEMENTS -> onImportAchievements(payload)
                            ImportTarget.ALL -> onImportAll(payload)
                            ImportTarget.SMART -> onImportSmart(slotIdx, payload)
                        }
                        importDialog = null
                        importInput = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = p.gold, contentColor = p.background),
                ) { Text(ui["savesImportText"] ?: "Import") }
            },
            dismissButton = {
                TextButton(onClick = {
                    importDialog = null
                    importInput = ""
                }) { Text(ui["savesImportCancelText"] ?: "Cancel", color = p.textSecondary) }
            },
        )
    }

    val pageSlots = saves.drop(page * 10).take(10)

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom = bottomContentPadding.calculateBottomPadding() + 88.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Import Old Magium Save + File Backup Hub
            item(key = "old_save_hub") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = p.surfaceElevated,
                    border = BorderStroke(1.2.dp, p.borderAccent),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Rounded.MoveToInbox, contentDescription = null, tint = p.gold, modifier = Modifier.size(20.dp))
                                Text(
                                    text = "Import Old Save & Backups",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = p.gold,
                                )
                            }
                            TextButton(
                                onClick = { showImportGuide = true },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Icon(Icons.Rounded.HelpOutline, contentDescription = null, tint = p.gold, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Guide & Book Jump", color = p.gold, fontSize = 12.sp)
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { openFileLauncher.launch(arrayOf("*/*")) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = p.gold, contentColor = p.background),
                            ) {
                                Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Import File", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                            }
                            OutlinedButton(
                                onClick = { importDialog = ImportTarget.SMART to firstFreeSlot },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, p.gold),
                            ) {
                                Icon(Icons.Rounded.ContentPasteGo, contentDescription = null, tint = p.gold, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Paste Code", color = p.gold, fontSize = 12.5.sp)
                            }
                        }

                        OutlinedButton(
                            onClick = { saveFileLauncher.launch("magium_backup.txt") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, p.border),
                        ) {
                            Icon(Icons.Rounded.SaveAlt, contentDescription = null, tint = p.textPrimary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save Full Backup to File (.txt)", color = p.textPrimary, fontSize = 12.5.sp)
                        }
                    }
                }
            }

            // Instant Quick Save / Quick Load Card
            item(key = "quicksave_card") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = p.surfaceElevated,
                    border = BorderStroke(1.dp, if (hasQuickSave) p.borderAccent else p.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.FlashOn, contentDescription = null, tint = p.gold, modifier = Modifier.size(20.dp))
                            Text(
                                text = "Quick Save",
                                style = MaterialTheme.typography.titleMedium,
                                color = p.gold,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onQuickSave,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = p.gold, contentColor = p.background),
                            ) {
                                Text(ui["savesSaveText"] ?: "Save", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                enabled = hasQuickSave,
                                onClick = onQuickLoad,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, if (hasQuickSave) p.gold else p.border),
                            ) {
                                Text(ui["savesLoadText"] ?: "Load", color = if (hasQuickSave) p.gold else p.textSecondary)
                            }
                        }
                    }
                }
            }

            // Checkpoint quick-load banner
            item(key = "checkpoint_card") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = p.surfaceElevated,
                    border = BorderStroke(1.dp, if (hasCheckpoint) p.borderAccent else p.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ui["menuLoadCheckpointText"] ?: "Last Checkpoint",
                                style = MaterialTheme.typography.titleMedium,
                                color = p.gold,
                            )
                            Text(
                                text = if (hasCheckpoint) "Auto-saved at your latest chapter milestone." else "No checkpoint reached yet in this playthrough.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = p.textSecondary,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Button(
                            enabled = hasCheckpoint,
                            onClick = onLoadCheckpoint,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = p.gold, contentColor = p.background),
                        ) {
                            Text(ui["savesLoadText"] ?: "Load", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // 5-Page Selector (50 Slots total)
            item(key = "page_selector") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (pg in 0..4) {
                        val active = pg == page
                        Surface(
                            onClick = { page = pg },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) p.goldSoft else p.surface,
                            border = BorderStroke(1.dp, if (active) p.gold else p.border),
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "${pg * 10}–${pg * 10 + 9}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) p.gold else p.textSecondary,
                                )
                            }
                        }
                    }
                }
            }

            // 10 Save Slot Cards for current page
            items(pageSlots, key = { it.key }) { slot ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = p.surface,
                    border = BorderStroke(1.dp, if (slot.occupied) p.borderAccent else p.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (slot.occupied) p.goldSoft else p.surfaceElevated,
                            ) {
                                Text(
                                    text = "SLOT ${slot.index}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                                    color = if (slot.occupied) p.gold else p.textSecondary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (slot.occupied) slot.name else "Empty Slot",
                                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                                    color = if (slot.occupied) p.textPrimary else p.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (slot.occupied && slot.sceneHeader.isNotBlank()) {
                                    Text(
                                        text = slot.sceneHeader,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                        color = p.gold,
                                    )
                                }
                            }
                            if (slot.occupied) {
                                IconButton(onClick = { renameSlot = slot }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Rename", tint = p.textSecondary, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { deleteSlot = slot.index }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = p.failure, modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = {
                                    if (slot.occupied) overwriteSlot = slot.index else onSaveSlot(slot.index)
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(vertical = 8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = p.gold, contentColor = p.background),
                            ) {
                                Text(ui["savesSaveText"] ?: "Save", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                            if (slot.occupied) {
                                OutlinedButton(
                                    onClick = { onLoadSlot(slot.index) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(vertical = 8.dp),
                                    border = BorderStroke(1.dp, p.gold),
                                ) {
                                    Text(ui["savesLoadText"] ?: "Load", fontSize = 13.sp, color = p.gold)
                                }
                                OutlinedButton(
                                    onClick = { onExportSlot(slot.index) },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    border = BorderStroke(1.dp, p.border),
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Export", tint = p.textPrimary, modifier = Modifier.size(16.dp))
                                }
                            }
                            OutlinedButton(
                                onClick = { importDialog = ImportTarget.SLOT to slot.index },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                border = BorderStroke(1.dp, p.border),
                            ) {
                                Icon(Icons.Rounded.ContentPasteGo, contentDescription = "Import", tint = p.textPrimary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            // Clipboard Transfer Section
            item(key = "backup_section") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = p.surfaceElevated,
                    border = BorderStroke(1.dp, p.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = ui["menuImportExportText"] ?: "Clipboard Import / Export",
                            style = MaterialTheme.typography.titleMedium,
                            color = p.textPrimary,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onExportAchievements,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, p.border),
                            ) {
                                Text(ui["savesExportAchievementsText"] ?: "Export trophies", fontSize = 12.sp, color = p.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = { importDialog = ImportTarget.ACHIEVEMENTS to 0 },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, p.border),
                            ) {
                                Text(ui["savesImportAchievementsText"] ?: "Import trophies", fontSize = 12.sp, color = p.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onExportAll,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, p.borderAccent),
                            ) {
                                Text(ui["savesExportAllText"] ?: "Export all", fontSize = 12.sp, color = p.gold)
                            }
                            OutlinedButton(
                                onClick = { importDialog = ImportTarget.ALL to 0 },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, p.borderAccent),
                            ) {
                                Text(ui["savesImportAllText"] ?: "Import all", fontSize = 12.sp, color = p.gold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideStepCard(step: String, body: String) {
    val p = LocalMagiumPalette.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = p.surface,
        border = BorderStroke(1.dp, p.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(step, style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.5.sp), color = p.gold)
            Text(body, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp, lineHeight = 18.sp), color = p.textSecondary)
        }
    }
}
