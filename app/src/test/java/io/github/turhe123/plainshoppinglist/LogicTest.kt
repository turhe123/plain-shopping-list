package io.github.turhe123.plainshoppinglist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {
    private val L = ShoppingLogic
    private fun add(s: AppState, vararg t: String) = t.fold(s) { a, x -> L.addItem(a, x).first }
    private fun texts(s: AppState) = s.current.items.map { it.text }

    @Test fun initial_has_one_empty_list() {
        val s = L.initial()
        assertEquals(1, s.lists.size)
        assertTrue(s.current.items.isEmpty())
    }

    @Test fun add_trims_and_appends() {
        val (s, r) = L.addItem(L.initial(), "  Milk \n")
        assertEquals(AddResult.Added, r)
        assertEquals(listOf("Milk"), texts(s))
    }

    @Test fun blank_input_is_ignored() {
        for (raw in listOf("", "   ", "\t\n")) {
            val (s, r) = L.addItem(L.initial(), raw)
            assertEquals(AddResult.Blank, r)
            assertTrue(s.current.items.isEmpty())
        }
    }

    @Test fun long_text_is_cut_to_80() {
        val (s, _) = L.addItem(L.initial(), "x".repeat(10_000))
        assertEquals(80, s.current.items.single().text.length)
    }

    @Test fun duplicate_is_rejected_ignoring_case() {
        val s = add(L.initial(), "Eggs")
        val (s2, r) = L.addItem(s, " eGGs ")
        assertEquals(AddResult.Duplicate, r)
        assertEquals(listOf("Eggs"), texts(s2))
    }

    @Test fun same_item_allowed_in_different_lists() {
        val s = add(L.initial(), "Eggs")
        val s2 = L.addList(s, "Other")!!.let { L.select(it, it.lists.last().id) }
        assertEquals(AddResult.Added, L.addItem(s2, "Eggs").second)
    }

    @Test fun bought_items_move_to_bottom_and_back() {
        var s = add(L.initial(), "A", "B", "C")
        s = L.toggle(s, "A")
        assertEquals(listOf("B", "C", "A"), texts(s))
        assertTrue(s.current.items.last().bought)
        s = L.toggle(s, "A")
        assertEquals(listOf("B", "C", "A"), texts(s))
        assertFalse(s.current.items.any { it.bought })
    }

    @Test fun toggle_unknown_item_changes_nothing() {
        val s = add(L.initial(), "A")
        assertEquals(s, L.toggle(s, "Z"))
    }

    @Test fun summary_counts_bought() {
        var s = add(L.initial(), "A", "B")
        assertEquals("0 of 2 bought", L.summary(s.current))
        s = L.toggle(s, "A")
        assertEquals("1 of 2 bought", L.summary(s.current))
        assertEquals("0 of 0 bought", L.summary(L.initial().current))
    }

    @Test fun remove_and_clear_bought() {
        var s = add(L.initial(), "A", "B", "C")
        s = L.toggle(L.toggle(s, "A"), "C")
        assertEquals(listOf("B"), texts(L.clearBought(s)))
        assertEquals(listOf("B", "C", "A").filter { it != "B" }, texts(L.removeItem(s, "B")))
    }

    @Test fun name_validation() {
        val s = L.initial()
        assertEquals(NameError.Blank, L.validateName(s, "   "))
        assertEquals(NameError.TooLong, L.validateName(s, "n".repeat(31)))
        assertNull(L.validateName(s, "n".repeat(30)))
        assertEquals(NameError.Duplicate, L.validateName(s, s.current.name.lowercase()))
        assertNull(L.validateName(s, s.current.name, s.current.id))
    }

    @Test fun up_to_three_lists() {
        var s = L.initial()
        s = L.addList(s, "Party")!!
        assertEquals("Party", s.lists.last().name)
        s = L.addList(s, "Hardware")!!
        assertFalse(L.canAddList(s))
        assertNull(L.addList(s, "Fourth"))
        assertNull(L.addList(L.initial(), "  "))
    }

    @Test fun rename_and_delete_rules() {
        var s = L.addList(L.initial(), "Party")!!
        val party = s.lists.last().id
        assertNull(L.renameList(s, party, s.lists.first().name))
        s = L.renameList(s, party, " Picnic ")!!
        assertEquals("Picnic", s.lists.last().name)
        s = L.select(s, party)
        s = L.deleteList(s, party)!!
        assertEquals(1, s.lists.size)
        assertEquals(s.lists.first().id, s.currentId)
        assertNull(L.deleteList(s, s.lists.first().id))
    }

    @Test fun select_unknown_id_is_ignored() {
        val s = L.initial()
        assertEquals(s.currentId, L.select(s, 999).currentId)
    }

    @Test fun serialize_round_trip_with_awkward_text() {
        var s = add(L.initial(), "Tab\there", "back\\slash", "line\nbreak", "Ünï ☕")
        s = L.toggle(s, "Tab\there")
        s = L.addList(s, "Party")!!
        s = L.select(s, s.lists.last().id)
        assertEquals(s, L.parse(L.serialize(s)))
    }

    @Test fun parse_garbage_gives_usable_default() {
        for (raw in listOf(null, "", "garbage", "I\t1\n\u0000\tL", "C\tabc\nL\tx\ty")) {
            val s = L.parse(raw)
            assertNotNull(s.current)
            assertTrue(s.lists.size in 1..3)
        }
    }

    @Test fun parse_drops_extra_lists_and_fixes_current() {
        val raw = "C\t42\nL\t1\ta\nL\t2\tb\nL\t3\tc\nL\t4\td\n"
        val s = L.parse(raw)
        assertEquals(3, s.lists.size)
        assertEquals(1, s.currentId)
    }
}
