/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT
 */

package database

import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MoveDatabaseFilesTest {
    private val root = Files.createTempDirectory("move-db-test").toFile()
    private val from = File(root, "old").apply { mkdirs() }
    private val to = File(root, "new/ZZZ Archive")
    private val name = "accounts.db"

    @AfterTest
    fun cleanUp() {
        root.deleteRecursively()
    }

    @Test
    fun `Database and its siblings move and the old directory goes`() {
        File(from, name).writeText("db")
        File(from, "$name-wal").writeText("wal")
        File(from, "$name-shm").writeText("shm")
        File(from, "$name.lck").writeText("")

        moveDatabaseFiles(name, from, to)

        assertEquals("db", File(to, name).readText())
        assertEquals("wal", File(to, "$name-wal").readText())
        assertEquals("shm", File(to, "$name-shm").readText())
        assertFalse(from.exists())
    }

    @Test
    fun `Database already in the new directory is left alone`() {
        File(from, name).writeText("old")
        to.mkdirs()
        File(to, name).writeText("new")

        moveDatabaseFiles(name, from, to)

        assertEquals("new", File(to, name).readText())
        assertEquals("old", File(from, name).readText())
    }

    @Test
    fun `Nothing to move leaves the new directory uncreated`() {
        moveDatabaseFiles(name, from, to)

        assertFalse(to.exists())
    }

    @Test
    fun `Leftovers of an attempt that died are not paired with the database`() {
        File(from, name).writeText("db")
        to.mkdirs()
        File(to, "$name-wal").writeText("stale wal")
        File(to, "$name.moving").writeText("half a copy")

        moveDatabaseFiles(name, from, to)

        assertEquals("db", File(to, name).readText())
        assertFalse(File(to, "$name-wal").exists())
        assertFalse(File(to, "$name.moving").exists())
    }

    @Test
    fun `Failed move leaves the old database untouched`() {
        File(from, name).writeText("db")
        File(from, "$name-wal").writeText("wal")
        // A regular file where the new directory's parent should be: it cannot be created.
        val blocked = File(File(root, "blocker").apply { writeText("") }, "ZZZ Archive")

        assertFailsWith<IOException> { moveDatabaseFiles(name, from, blocked) }

        assertEquals("db", File(from, name).readText())
        assertEquals("wal", File(from, "$name-wal").readText())
    }

    @Test
    fun `Other databases in a shared directory stay`() {
        File(from, name).writeText("db")
        File(from, "other.db").writeText("other")

        moveDatabaseFiles(name, from, to)

        assertTrue(File(from, "other.db").exists())
    }
}
