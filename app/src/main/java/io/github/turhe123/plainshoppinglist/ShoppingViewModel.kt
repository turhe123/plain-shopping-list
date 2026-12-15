package io.github.turhe123.plainshoppinglist

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import java.io.File

/** Holds the lists and saves them to a private file after every change. */
class ShoppingViewModel(app: Application) : AndroidViewModel(app) {
    private val file = File(app.filesDir, "lists.txt")

    var state by mutableStateOf(load())
        private set

    private fun load(): AppState =
        ShoppingLogic.parse(runCatching { file.takeIf { it.exists() }?.readText() }.getOrNull())

    private fun change(next: AppState?): Boolean {
        if (next == null || next == state) return next != null
        state = next
        runCatching {
            val tmp = File(file.parentFile, "lists.tmp")
            tmp.writeText(ShoppingLogic.serialize(next))
            if (!tmp.renameTo(file)) file.writeText(ShoppingLogic.serialize(next))
        }
        return true
    }

    fun add(raw: String): AddResult {
        val (next, result) = ShoppingLogic.addItem(state, raw)
        change(next)
        return result
    }

    fun toggle(text: String) { change(ShoppingLogic.toggle(state, text)) }
    fun remove(text: String) { change(ShoppingLogic.removeItem(state, text)) }
    fun clearBought() { change(ShoppingLogic.clearBought(state)) }
    fun select(id: Int) { change(ShoppingLogic.select(state, id)) }
    fun addList(name: String): Boolean = change(ShoppingLogic.addList(state, name))
    fun renameList(id: Int, name: String): Boolean = change(ShoppingLogic.renameList(state, id, name))
    fun deleteList(id: Int): Boolean = change(ShoppingLogic.deleteList(state, id))
}
