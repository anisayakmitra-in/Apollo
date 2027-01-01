package com.apollo.music.desktop

import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.apollo.music.data.db.createDesktopDatabase
import com.apollo.music.data.lyrics.LyricsRepository
import com.apollo.music.data.repository.LibraryRepository
import com.apollo.music.data.source.DesktopLocalMediaSource
import com.apollo.music.data.source.MusicSourceRegistry
import com.apollo.music.desktop.audio.DesktopDualDeckEngine
import com.apollo.music.ui.ApolloApp
import com.apollo.music.ui.state.ApolloController
import com.apollo.music.ui.state.NavTab
import java.io.File
import javax.imageio.ImageIO
import javax.swing.JFileChooser
import javax.swing.SwingUtilities

fun main() = application {
    val customFolders = remember {
        DesktopLocalMediaSource.defaultMusicFolders().toMutableList()
    }

    val db = remember { createDesktopDatabase() }
    val registry = remember {
        MusicSourceRegistry().apply {
            register(DesktopLocalMediaSource(foldersProvider = { customFolders.toList() }))
        }
    }
    val libraryRepo = remember { LibraryRepository(db, registry) }
    val lyricsRepo = remember { LyricsRepository(db.lyricsCacheDao(), registry) }
    val engine = remember { DesktopDualDeckEngine() }

    lateinit var controller: ApolloController
    controller = remember {
        ApolloController(
            engine = engine,
            library = libraryRepo,
            lyricsRepository = lyricsRepo,
            onPickFolder = {
                SwingUtilities.invokeLater {
                    val chooser = JFileChooser().apply {
                        fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
                        dialogTitle = "Add Music Folder to Apollo"
                    }
                    if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                        val selected: File = chooser.selectedFile
                        if (selected.exists() && customFolders.none { it.absolutePath == selected.absolutePath }) {
                            customFolders.add(selected)
                        }
                        controller.rescanLibrary()
                    }
                }
            },
            onOpenUrl = { url ->
                runCatching {
                    if (java.awt.Desktop.isDesktopSupported()) {
                        java.awt.Desktop.getDesktop().browse(java.net.URI(url))
                    }
                }
            }
        )
    }

    val windowIcon = remember {
        runCatching {
            val stream = Thread.currentThread().contextClassLoader.getResourceAsStream("apollo_icon.png")
            stream?.use { ImageIO.read(it)?.toComposeImageBitmap() }?.let { BitmapPainter(it) }
        }.getOrNull()
    }

    Window(
        onCloseRequest = {
            engine.release()
            exitApplication()
        },
        title = "Apollo — Music Player",
        icon = windowIcon,
        state = rememberWindowState(width = 1220.dp, height = 780.dp),
        onKeyEvent = { event ->
            if (event.type != KeyEventType.KeyDown) return@Window false
            when {
                event.key == Key.Spacebar && !event.isCtrlPressed -> {
                    engine.togglePlayPause()
                    true
                }
                event.isCtrlPressed && event.key == Key.DirectionRight -> {
                    engine.skipNext()
                    true
                }
                event.isCtrlPressed && event.key == Key.DirectionLeft -> {
                    engine.skipPrevious()
                    true
                }
                event.isCtrlPressed && event.key == Key.K -> {
                    controller.selectTab(NavTab.SEARCH)
                    true
                }
                else -> false
            }
        }
    ) {
        ApolloApp(controller = controller)
    }
}
