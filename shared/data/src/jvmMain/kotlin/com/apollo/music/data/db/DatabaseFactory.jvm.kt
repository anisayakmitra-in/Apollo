package com.apollo.music.data.db

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import java.io.File

fun createDesktopDatabase(customDir: File? = null): ApolloDatabase {
    val baseDir = customDir ?: resolveDesktopDataDir()
    baseDir.mkdirs()
    val dbFile = File(baseDir, "apollo.db")
    return Room.databaseBuilder<ApolloDatabase>(
        name = dbFile.absolutePath
    )
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .fallbackToDestructiveMigration(dropAllTables = true)
        .build()
}

private fun resolveDesktopDataDir(): File {
    val os = System.getProperty("os.name").orEmpty().lowercase()
    val home = System.getProperty("user.home").orEmpty()
    return when {
        os.contains("win") -> {
            val appData = System.getenv("APPDATA") ?: "$home\\AppData\\Roaming"
            File(appData, "Apollo")
        }
        else -> {
            val xdg = System.getenv("XDG_DATA_HOME") ?: "$home/.local/share"
            File(xdg, "apollo-music")
        }
    }
}
