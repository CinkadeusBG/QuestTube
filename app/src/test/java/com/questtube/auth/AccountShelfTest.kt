package com.questtube.auth

import com.questtube.youtube.auth.FileTokenStore
import com.questtube.youtube.auth.StoredTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AccountShelfTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun tokens(handle: String) = StoredTokens("refresh-$handle", "access-$handle", 0, handle)

    private fun setup(): Pair<FileTokenStore, AccountShelf> {
        val active = FileTokenStore(tmp.root.resolve("active.json"))
        return active to AccountShelf(tmp.root.resolve("accounts"), active) { FileTokenStore(it) }
    }

    @Test fun shelvingKeepsTheAccountAndLeavesNoneInUse() {
        val (active, shelf) = setup()
        active.save(tokens("@a"))
        assertTrue(shelf.shelveActive())
        assertNull(active.load())
        assertEquals(listOf("@a"), shelf.saved().map { it.handle })
    }

    @Test fun shelvingWithNoAccountDoesNothing() {
        val (_, shelf) = setup()
        assertFalse(shelf.shelveActive())
        assertTrue(shelf.saved().isEmpty())
    }

    @Test fun activatingSwapsTheAccounts() {
        val (active, shelf) = setup()
        active.save(tokens("@a"))
        shelf.shelveActive()
        active.save(tokens("@b"))
        val a = shelf.saved().single()
        assertTrue(shelf.activate(a.id))
        assertEquals("@a", active.load()?.accountHandle)
        assertEquals("refresh-@a", active.load()?.refreshToken)
        assertEquals(listOf("@b"), shelf.saved().map { it.handle })
    }

    @Test fun activatingAnUnknownIdChangesNothing() {
        val (active, shelf) = setup()
        active.save(tokens("@a"))
        assertFalse(shelf.activate("nope"))
        assertEquals("@a", active.load()?.accountHandle)
    }

    @Test fun signingInAgainDropsTheOldCopy() {
        val (active, shelf) = setup()
        active.save(tokens("@a"))
        shelf.shelveActive()
        active.save(tokens("@A"))
        shelf.dropCopiesOfActive()
        assertTrue(shelf.saved().isEmpty())
    }
}
