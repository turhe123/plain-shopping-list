package io.github.turhe123.plainshoppinglist

data class Item(val text: String, val bought: Boolean = false)

data class ShopList(val id: Int, val name: String, val items: List<Item> = emptyList())

data class AppState(val lists: List<ShopList>, val currentId: Int) {
    val current: ShopList get() = lists.firstOrNull { it.id == currentId } ?: lists.first()
}

enum class AddResult { Added, Blank, Duplicate }

enum class NameError(val message: String) {
    Blank("Enter a name"),
    TooLong("Use 30 characters or fewer"),
    Duplicate("Another list already has this name"),
}

/** Pure list logic, no Android imports. */
object ShoppingLogic {
    const val MAX_ITEM = 80
    const val MAX_NAME = 30
    const val MAX_LISTS = 3

    fun initial(): AppState = AppState(listOf(ShopList(1, "Shopping list")), 1)

    fun cleanItem(raw: String): String = raw.trim().take(MAX_ITEM).trimEnd()

    fun addItem(state: AppState, raw: String): Pair<AppState, AddResult> {
        val text = cleanItem(raw)
        if (text.isEmpty()) return state to AddResult.Blank
        if (state.current.items.any { it.text.equals(text, ignoreCase = true) }) return state to AddResult.Duplicate
        val items = state.current.items
        // New items go above the bought ones, so the unbought part stays first.
        val firstBought = items.indexOfFirst { it.bought }.let { if (it < 0) items.size else it }
        val updated = items.take(firstBought) + Item(text) + items.drop(firstBought)
        return updateCurrent(state, updated) to AddResult.Added
    }

    fun toggle(state: AppState, text: String): AppState {
        val items = state.current.items
        if (items.none { it.text == text }) return state
        val flipped = items.map { if (it.text == text) it.copy(bought = !it.bought) else it }
        return updateCurrent(state, flipped.filter { !it.bought } + flipped.filter { it.bought })
    }

    fun removeItem(state: AppState, text: String): AppState =
        updateCurrent(state, state.current.items.filter { it.text != text })

    fun clearBought(state: AppState): AppState =
        updateCurrent(state, state.current.items.filter { !it.bought })

    fun summary(list: ShopList): String = "${list.items.count { it.bought }} of ${list.items.size} bought"

    fun validateName(state: AppState, raw: String, ownId: Int? = null): NameError? {
        val name = raw.trim()
        return when {
            name.isEmpty() -> NameError.Blank
            name.length > MAX_NAME -> NameError.TooLong
            state.lists.any { it.id != ownId && it.name.equals(name, ignoreCase = true) } -> NameError.Duplicate
            else -> null
        }
    }

    fun canAddList(state: AppState): Boolean = state.lists.size < MAX_LISTS

    fun addList(state: AppState, raw: String): AppState? {
        if (!canAddList(state) || validateName(state, raw) != null) return null
        val id = (state.lists.maxOf { it.id }) + 1
        return state.copy(lists = state.lists + ShopList(id, raw.trim()))
    }

    fun renameList(state: AppState, id: Int, raw: String): AppState? {
        if (state.lists.none { it.id == id } || validateName(state, raw, id) != null) return null
        return state.copy(lists = state.lists.map { if (it.id == id) it.copy(name = raw.trim()) else it })
    }

    fun deleteList(state: AppState, id: Int): AppState? {
        if (state.lists.size <= 1 || state.lists.none { it.id == id }) return null
        val rest = state.lists.filter { it.id != id }
        return AppState(rest, if (state.currentId == id) rest.first().id else state.currentId)
    }

    fun select(state: AppState, id: Int): AppState =
        if (state.lists.any { it.id == id }) state.copy(currentId = id) else state

    fun serialize(state: AppState): String = buildString {
        append("C\t").append(state.currentId).append('\n')
        for (l in state.lists) {
            append("L\t").append(l.id).append('\t').append(esc(l.name)).append('\n')
            for (i in l.items) append("I\t").append(if (i.bought) 1 else 0).append('\t').append(esc(i.text)).append('\n')
        }
    }

    fun parse(text: String?): AppState {
        if (text.isNullOrBlank()) return initial()
        var current = -1
        val lists = mutableListOf<ShopList>()
        for (line in text.split('\n')) {
            val f = line.split('\t', limit = 3)
            when (f[0]) {
                "C" -> current = f.getOrNull(1)?.toIntOrNull() ?: -1
                "L" -> {
                    val id = f.getOrNull(1)?.toIntOrNull()
                    val name = f.getOrNull(2)?.let(::unesc)?.trim().orEmpty().take(MAX_NAME)
                    if (id != null && name.isNotEmpty() && lists.size < MAX_LISTS && lists.none { it.id == id }) {
                        lists += ShopList(id, name)
                    }
                }
                "I" -> {
                    val item = f.getOrNull(2)?.let(::unesc)?.let(::cleanItem).orEmpty()
                    val last = lists.lastOrNull()
                    if (last != null && item.isNotEmpty() && last.items.none { it.text.equals(item, true) }) {
                        lists[lists.lastIndex] = last.copy(items = last.items + Item(item, f[1] == "1"))
                    }
                }
            }
        }
        if (lists.isEmpty()) return initial()
        val fixed = lists.map { l -> l.copy(items = l.items.filter { !it.bought } + l.items.filter { it.bought }) }
        return AppState(fixed, if (fixed.any { it.id == current }) current else fixed.first().id)
    }

    private fun updateCurrent(state: AppState, items: List<Item>): AppState =
        state.copy(lists = state.lists.map { if (it.id == state.currentId) it.copy(items = items) else it })

    private fun esc(s: String) = s.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n").replace("\r", "\\r")

    private fun unesc(s: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\\' && i + 1 < s.length) {
                i++
                sb.append(when (s[i]) { 't' -> '\t'; 'n' -> '\n'; 'r' -> '\r'; else -> s[i] })
            } else sb.append(c)
            i++
        }
        return sb.toString()
    }
}
