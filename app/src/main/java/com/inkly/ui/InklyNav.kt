package com.inkly.ui

import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.inkly.ui.screens.EditorScreen
import com.inkly.ui.screens.GraphScreen
import com.inkly.ui.screens.JournalScreen
import com.inkly.ui.screens.NotesScreen
import com.inkly.ui.screens.SearchScreen
import com.inkly.ui.screens.SettingsScreen
import com.inkly.ui.theme.Muted
import com.inkly.ui.theme.Paper
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InklyNav(vm: AppViewModel, initialRoute: String = "notes") {
    val nav = rememberNavController()
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val folders by vm.folders.collectAsState()
    val tags by vm.tags.collectAsState()
    val folderSel by vm.folderFilter.collectAsState()
    val favOnly by vm.favoriteOnly.collectAsState()
    val tagSel by vm.tagFilter.collectAsState()
    var showNewFolder by remember { mutableStateOf(false) }
    var showCommands by remember { mutableStateOf(false) }
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route ?: "notes"

    fun openNote(path: String) { nav.navigate("editor/${Uri.encode(path)}") }

    ModalNavigationDrawer(
        drawerState = drawer,
        drawerContent = {
            ModalDrawerSheet {
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp)
                ) {
                    Text("墨记 Inkly", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("本地 Markdown 知识库", style = MaterialTheme.typography.labelSmall, color = Muted)
                    Spacer(Modifier.height(18.dp))
                    NavigationDrawerItem(
                        label = { Text("全部笔记") },
                        selected = folderSel.isBlank() && !favOnly,
                        onClick = {
                            vm.folderFilter.value = ""
                            vm.favoriteOnly.value = false
                            vm.tagFilter.value = null
                            scope.launch { drawer.close() }
                            nav.navigate("notes") { popUpTo("notes") { inclusive = false }; launchSingleTop = true }
                        }
                    )
                    NavigationDrawerItem(
                        label = { Text("收藏") },
                        selected = favOnly,
                        onClick = {
                            vm.favoriteOnly.value = true
                            vm.folderFilter.value = ""
                            scope.launch { drawer.close() }
                            nav.navigate("notes") { popUpTo("notes") { inclusive = false }; launchSingleTop = true }
                        }
                    )
                    if (folders.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text("文件夹", style = MaterialTheme.typography.labelMedium, color = Muted)
                        folders.forEach { f ->
                            NavigationDrawerItem(
                                label = { Text(f) },
                                selected = folderSel == f,
                                onClick = {
                                    vm.folderFilter.value = f
                                    vm.favoriteOnly.value = false
                                    scope.launch { drawer.close() }
                                    nav.navigate("notes") { popUpTo("notes") { inclusive = false }; launchSingleTop = true }
                                }
                            )
                        }
                        NavigationDrawerItem(
                            label = { Text("＋ 新建文件夹") },
                            selected = false,
                            onClick = { showNewFolder = true }
                        )
                        NavigationDrawerItem(
                            label = { Text("知识图谱") },
                            selected = false,
                            onClick = { scope.launch { drawer.close() }; nav.navigate("graph") { launchSingleTop = true } }
                        )
                        NavigationDrawerItem(
                            label = { Text("命令面板") },
                            selected = false,
                            onClick = { showCommands = true; scope.launch { drawer.close() } }
                        )
                    }
                    if (tags.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text("标签", style = MaterialTheme.typography.labelMedium, color = Muted)
                        FlowRow {
                            tags.forEach { t ->
                                val sel = tagSel == t
                                AssistChip(
                                    onClick = {
                                        vm.tagFilter.value = if (sel) null else t
                                        scope.launch { drawer.close() }
                                        nav.navigate("notes") { popUpTo("notes") { inclusive = false }; launchSingleTop = true }
                                    },
                                    label = { Text("#$t") },
                                    modifier = Modifier.padding(end = 6.dp, top = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!route.startsWith("editor")) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        NavigationBarItem(
                            selected = route == "notes",
                            onClick = {
                                vm.folderFilter.value = ""
                                vm.favoriteOnly.value = false
                                nav.navigate("notes") { launchSingleTop = true; popUpTo("notes") { inclusive = false } }
                            },
                            icon = { Icon(Icons.Default.MenuBook, contentDescription = "笔记") },
                            label = { Text("笔记") }
                        )
                        NavigationBarItem(
                            selected = route == "journal",
                            onClick = { nav.navigate("journal") { popUpTo("notes") { saveState = true }; launchSingleTop = true; restoreState = true } },
                            icon = { Icon(Icons.Default.CalendarToday, contentDescription = "日记") },
                            label = { Text("日记") }
                        )
                        NavigationBarItem(
                            selected = route == "search",
                            onClick = { nav.navigate("search") { popUpTo("notes") { saveState = true }; launchSingleTop = true; restoreState = true } },
                            icon = { Icon(Icons.Default.Search, contentDescription = "搜索") },
                            label = { Text("搜索") }
                        )
                        NavigationBarItem(
                            selected = route == "settings",
                            onClick = { nav.navigate("settings") { popUpTo("notes") { saveState = true }; launchSingleTop = true; restoreState = true } },
                            icon = { Icon(Icons.Default.Settings, contentDescription = "设置") },
                            label = { Text("设置") }
                        )
                    }
                }
            }
        ) { pad ->
            val start = if (initialRoute in listOf("notes", "journal", "search", "settings")) initialRoute else "notes"
            NavHost(nav, startDestination = start, modifier = Modifier.padding(pad)) {
                composable("notes") {
                    NotesScreen(
                        vm = vm,
                        onOpen = { openNote(it.path) },
                        onNew = { title, body ->
                            scope.launch {
                                val n = vm.createNote(title, vm.folderFilter.value, body)
                                openNote(n.path)
                            }
                        }
                    )
                }
                composable("graph") {
                    GraphScreen(vm = vm, onOpen = { openNote(it.path) }, onBack = { nav.popBackStack() })
                }
                composable("journal") {
                    JournalScreen(vm = vm, onOpen = { openNote(it.path) })
                }
                composable("search") {
                    SearchScreen(vm = vm, onOpen = { openNote(it.path) })
                }
                composable("settings") { SettingsScreen(vm) }
                composable("editor/{path}") { entry ->
                    val p = entry.arguments?.getString("path")?.let { Uri.decode(it) } ?: ""
                    EditorScreen(
                        vm = vm, path = p,
                        onBack = { nav.popBackStack() },
                        onOpenNote = { target -> nav.navigate("editor/${Uri.encode(target)}") }
                    )
                }
            }
        }
    }

    if (showNewFolder) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFolder = false },
            title = { Text("新建文件夹") },
            text = {
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    placeholder = { Text("文件夹名称") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) {
                        scope.launch {
                            val f = vm.createFolder(name.trim())
                            vm.folderFilter.value = f
                            vm.favoriteOnly.value = false
                            showNewFolder = false
                            drawer.close()
                            nav.navigate("notes") { popUpTo("notes") { inclusive = false }; launchSingleTop = true }
                        }
                    }
                }) { Text("创建") }
            },
            dismissButton = { TextButton(onClick = { showNewFolder = false }) { Text("取消") } }
        )
    }

    if (showCommands) {
        var cq by remember { mutableStateOf("") }
        val commands = listOf<Pair<String, () -> Unit>>(
            "打开日记" to { nav.navigate("journal") { launchSingleTop = true } },
            "搜索笔记" to { nav.navigate("search") { launchSingleTop = true } },
            "打开设置" to { nav.navigate("settings") { launchSingleTop = true } },
            "切换深色 / 浅色" to { vm.setThemeMode(if (vm.themeMode.value == 2) 1 else 2) },
            "重建索引" to { vm.sync() },
            "导出全部笔记" to { vm.exportAll() }
        )
        AlertDialog(
            onDismissRequest = { showCommands = false },
            title = { Text("命令面板") },
            text = {
                Column(Modifier.heightIn(max = 360.dp)) {
                    OutlinedTextField(
                        value = cq, onValueChange = { cq = it },
                        placeholder = { Text("输入命令") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    commands.filter { it.first.contains(cq) }.forEach { (label, action) ->
                        Text(
                            label,
                            modifier = Modifier.fillMaxWidth()
                                .clickable { action(); showCommands = false }
                                .padding(vertical = 12.dp),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCommands = false }) { Text("关闭") } }
        )
    }

}
