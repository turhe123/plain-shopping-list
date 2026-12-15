package io.github.turhe123.plainshoppinglist

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun AppContent(modifier: Modifier = Modifier) {
    val vm: ShoppingViewModel = viewModel()
    var managing by rememberSaveable { mutableStateOf(false) }
    if (managing) {
        BackHandler { managing = false }
        ManageScreen(vm, { managing = false }, modifier)
    } else {
        MainScreen(vm, { managing = true }, modifier)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScreen(vm: ShoppingViewModel, openLists: () -> Unit, modifier: Modifier) {
    val state = vm.state
    val list = state.current
    var text by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf("") }
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    var listMenu by remember { mutableStateOf(false) }
    var moreMenu by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val boughtCount = list.items.count { it.bought }

    fun submit() {
        when (vm.add(text)) {
            AddResult.Added -> { text = ""; message = "" }
            AddResult.Duplicate -> message = "This item is already on the list"
            AddResult.Blank -> text = ""
        }
        runCatching { focus.requestFocus() }
    }

    Column(modifier.imePadding().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                TextButton(onClick = { listMenu = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(list.name, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = "Switch list")
                }
                DropdownMenu(expanded = listMenu, onDismissRequest = { listMenu = false }) {
                    state.lists.forEach { l ->
                        DropdownMenuItem(text = { Text(l.name) }, onClick = { vm.select(l.id); listMenu = false })
                    }
                }
            }
            Box {
                IconButton(onClick = { moreMenu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "More options") }
                DropdownMenu(expanded = moreMenu, onDismissRequest = { moreMenu = false }) {
                    DropdownMenuItem(text = { Text("Lists") }, onClick = { moreMenu = false; openLists() })
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                ShoppingLogic.summary(list),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { confirmClear = true }, enabled = boughtCount > 0, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Clear bought")
            }
        }
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(ShoppingLogic.MAX_ITEM); message = "" },
                label = { Text("Add an item") },
                singleLine = true,
                isError = message.isNotEmpty(),
                supportingText = { if (message.isNotEmpty()) Text(message) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.weight(1f).focusRequester(focus),
            )
            Button(
                onClick = { submit() },
                enabled = text.isNotBlank(),
                modifier = Modifier.padding(top = 8.dp).heightIn(min = 48.dp),
            ) { Text("Add") }
        }
        if (list.items.isEmpty()) {
            Text(
                "Your list is empty. Type an item above to start.",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(vertical = 24.dp).fillMaxWidth(),
            )
        } else {
            LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                items(list.items, key = { it.text.lowercase() }) { item ->
                    ItemRow(item, onToggle = { vm.toggle(item.text) }, onRemove = { vm.remove(item.text) })
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear bought items?") },
            text = { Text("This removes $boughtCount bought ${if (boughtCount == 1) "item" else "items"} from ${list.name}.") },
            confirmButton = { TextButton(onClick = { vm.clearBought(); confirmClear = false }) { Text("Clear") } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ItemRow(item: Item, onToggle: () -> Unit, onRemove: () -> Unit) {
    val dismiss = rememberSwipeToDismissBoxState(confirmValueChange = {
        if (it != SwipeToDismissBoxValue.Settled) { onRemove(); true } else false
    })
    SwipeToDismissBox(
        state = dismiss,
        backgroundContent = {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.errorContainer), contentAlignment = Alignment.CenterEnd) {
                Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.padding(horizontal = 16.dp), tint = MaterialTheme.colorScheme.onErrorContainer)
            }
        },
    ) {
        Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).heightIn(min = 48.dp).toggleable(value = item.bought, role = Role.Checkbox, onValueChange = { onToggle() }),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = item.bought, onCheckedChange = null, modifier = Modifier.padding(12.dp))
                Text(
                    item.text,
                    style = MaterialTheme.typography.bodyLarge,
                    textDecoration = if (item.bought) TextDecoration.LineThrough else TextDecoration.None,
                    color = if (item.bought) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
            }
            IconButton(onClick = onRemove) { Icon(Icons.Filled.Close, contentDescription = "Remove ${item.text}") }
        }
    }
}


@Composable
private fun ManageScreen(vm: ShoppingViewModel, done: () -> Unit, modifier: Modifier) {
    val state = vm.state
    var dialogMode by rememberSaveable { mutableStateOf(-1) } // -1 none, 0 new, otherwise list id to rename
    var deleteId by rememberSaveable { mutableStateOf(-1) }

    Column(
        modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Manage lists", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Keep up to ${ShoppingLogic.MAX_LISTS} lists, for example one per shop. The last list cannot be deleted.",
            style = MaterialTheme.typography.bodyMedium,
        )
        state.lists.forEach { l ->
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(l.name, style = MaterialTheme.typography.titleMedium)
                    Text(ShoppingLogic.summary(l), style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { dialogMode = l.id },
                            modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Rename ${l.name}" },
                        ) { Text("Rename") }
                        OutlinedButton(
                            onClick = { if (l.items.isEmpty()) vm.deleteList(l.id) else deleteId = l.id },
                            enabled = state.lists.size > 1,
                            modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Delete ${l.name}" },
                        ) { Text("Delete") }
                    }
                }
            }
        }
        Button(
            onClick = { dialogMode = 0 },
            enabled = ShoppingLogic.canAddList(state),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) { Text("New list") }
        if (!ShoppingLogic.canAddList(state)) {
            Text("You have ${ShoppingLogic.MAX_LISTS} lists. Delete one to add another.", style = MaterialTheme.typography.bodySmall)
        }
        OutlinedButton(onClick = done, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Done") }
    }

    if (dialogMode >= 0) {
        val renameId = dialogMode.takeIf { it > 0 }
        NameDialogView(
            state = state,
            renameId = renameId,
            onCancel = { dialogMode = -1 },
            onConfirm = { name ->
                val ok = if (renameId == null) vm.addList(name) else vm.renameList(renameId, name)
                if (ok) dialogMode = -1
            },
        )
    }
    val target = state.lists.firstOrNull { it.id == deleteId }
    if (target != null) {
        AlertDialog(
            onDismissRequest = { deleteId = -1 },
            title = { Text("Delete ${target.name}?") },
            text = { Text("This also removes its ${target.items.size} ${if (target.items.size == 1) "item" else "items"}.") },
            confirmButton = { TextButton(onClick = { vm.deleteList(target.id); deleteId = -1 }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deleteId = -1 }) { Text("Cancel") } },
        )
    } else if (deleteId >= 0) {
        deleteId = -1
    }
}

@Composable
private fun NameDialogView(
    state: AppState,
    renameId: Int?,
    onCancel: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val initial = state.lists.firstOrNull { it.id == renameId }?.name.orEmpty()
    var name by rememberSaveable { mutableStateOf(initial) }
    val error = if (name.isEmpty()) null else ShoppingLogic.validateName(state, name, renameId)
    val valid = ShoppingLogic.validateName(state, name, renameId) == null
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(if (renameId == null) "New list" else "Rename list") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(ShoppingLogic.MAX_NAME + 1) },
                label = { Text("List name") },
                singleLine = true,
                isError = error != null,
                supportingText = { Text(error?.message ?: "1 to ${ShoppingLogic.MAX_NAME} characters") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (valid) onConfirm(name) }),
                modifier = Modifier.focusRequester(focus),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name) }, enabled = valid) { Text(if (renameId == null) "Create" else "Save") }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
    )
}
