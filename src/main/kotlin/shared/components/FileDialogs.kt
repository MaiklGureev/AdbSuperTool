package ru.gureev.shared.components

import ru.gureev.shared.Messages.message
import java.awt.FileDialog
import java.awt.Frame
import java.nio.file.Path
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

internal fun chooseFile(title: String, save: Boolean, filename: String? = null): Path? {
    val dialog = FileDialog(null as Frame?, title, if (save) FileDialog.SAVE else FileDialog.LOAD)
    try {
        dialog.file = filename
        dialog.isVisible = true
        return dialog.files.firstOrNull()?.toPath()
    } finally {
        dialog.dispose()
    }
}

internal fun chooseApkPaths(): List<Path> {
    val chooser = JFileChooser().apply {
        dialogTitle = message("apk.importDialog")
        fileSelectionMode = JFileChooser.FILES_AND_DIRECTORIES
        isMultiSelectionEnabled = true
        fileFilter = FileNameExtensionFilter(message("apk.fileFilter"), "apk")
        isAcceptAllFileFilterUsed = false
    }
    return if (chooser.showDialog(null, message("apk.importConfirm")) == JFileChooser.APPROVE_OPTION) {
        chooser.selectedFiles.map { it.toPath() }
    } else emptyList()
}

internal fun chooseExportDirectory(): Path? {
    val chooser = JFileChooser().apply {
        dialogTitle = message("apk.exportDialog")
        fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
    }
    return if (chooser.showDialog(null, message("apk.exportConfirm")) == JFileChooser.APPROVE_OPTION) chooser.selectedFile.toPath() else null
}
