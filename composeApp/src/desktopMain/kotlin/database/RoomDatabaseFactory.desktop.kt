/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT
 */

package database

import androidx.room.Room
import androidx.room.RoomDatabase
import feature.hoyolab.data.database.HoYoLabAccountDB
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

actual class RoomDatabaseFactory {
    private val os = System.getProperty("os.name").lowercase()

    /** The same directory the DataStore files live in, see `DataStoreFactory`. */
    private fun appDataDir(): File {
        val userHome = System.getProperty("user.home")
        return when {
            os.contains("win") -> File(System.getenv("APPDATA"), "ZZZ Archive")
            os.contains("mac") -> File(userHome, "Library/Application Support/ZZZ Archive")
            else -> File(userHome, ".local/share/ZZZ Archive")
        }
    }

    /**
     * Where the databases sat until 1.7.x off Windows: a directory of their own under the system
     * temp directory, which the OS is free to empty. Windows always used [appDataDir].
     */
    private fun legacyDataDir(databaseName: String): File = if (os.contains("win")) {
        appDataDir()
    } else {
        File(System.getProperty("java.io.tmpdir"), databaseName)
    }

    private inline fun <reified T : RoomDatabase> createDB(databaseName: String): RoomDatabase.Builder<T> {
        val legacyDataDir = legacyDataDir(databaseName)
        // A directory that cannot be written, or a move that fails, falls back to where the
        // databases used to be rather than failing to open one at all.
        val dataDir =
            runCatching {
                appDataDir().also {
                    Files.createDirectories(it.toPath())
                    check(Files.isWritable(it.toPath())) { "$it is not writable" }
                    moveDatabaseFiles(databaseName, from = legacyDataDir, to = it)
                }
            }.getOrDefault(legacyDataDir)
        dataDir.mkdirs()
        return Room.databaseBuilder(File(dataDir, databaseName).absolutePath)
    }

    actual fun createCacheDatabase(): RoomDatabase.Builder<ZzzCacheDB> = createDB(ZzzCacheDB.DATABASE_NAME)

    actual fun createHoYoLabAccountDatabase(): RoomDatabase.Builder<HoYoLabAccountDB> =
        createDB(HoYoLabAccountDB.DATABASE_NAME)

    actual fun deleteLegacyCacheDatabases() {
        ZzzCacheDB.LEGACY_DATABASE_NAMES.forEach { databaseName ->
            val legacyDataDir = legacyDataDir(databaseName)
            // SQLite leaves -wal, -shm and .lck siblings next to the database file. On Windows the
            // prefix match is what keeps the other databases in the same directory untouched.
            legacyDataDir.listFiles { file -> file.name.startsWith(databaseName) }?.forEach { it.delete() }
            // Only succeeds for the per-database directories used off Windows, and only once empty.
            legacyDataDir.delete()
        }
    }
}

/**
 * Carries a database from [from] to [to], once: a database already in [to] wins, and a missing one
 * in [from] is nothing to do.
 *
 * The files are copied, and the database file takes its place last, by an atomic rename. Only then
 * are the originals deleted, so a failure or a crash at any point before that leaves [from] exactly
 * as it was and the next launch starts over; the database file being present in [to] means its
 * -wal and -shm siblings are too.
 *
 * @throws java.io.IOException when [to] cannot be created or a file cannot be copied.
 */
internal fun moveDatabaseFiles(
    databaseName: String,
    from: File,
    to: File
) {
    val source = File(from, databaseName)
    val target = File(to, databaseName)
    if (from.absoluteFile == to.absoluteFile || target.exists() || !source.exists()) return
    Files.createDirectories(to.toPath())
    val staging = File(to, "$databaseName.moving")
    // What an earlier attempt left behind belongs to no database: a stale -wal must never end up
    // next to the file copied below.
    to.listFiles { file -> file.name.startsWith("$databaseName-") }?.forEach { Files.delete(it.toPath()) }
    from.listFiles { file -> file.name.startsWith("$databaseName-") }.orEmpty().forEach { sibling ->
        Files.copy(sibling.toPath(), File(to, sibling.name).toPath(), StandardCopyOption.REPLACE_EXISTING)
    }
    Files.copy(source.toPath(), staging.toPath(), StandardCopyOption.REPLACE_EXISTING)
    Files.move(staging.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE)
    from.listFiles { file -> file.name.startsWith(databaseName) }?.forEach { it.delete() }
    from.delete()
}
