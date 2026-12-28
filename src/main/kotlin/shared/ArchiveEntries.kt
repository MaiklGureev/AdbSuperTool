package ru.gureev.shared

import ru.gureev.shared.Messages.message
import java.nio.file.Path

internal object ArchiveEntries {
    fun resolve(directory: Path, name: String): Path {
        val target = directory.resolve(name).normalize()
        require(target.startsWith(directory) && target != directory) { message("tools.invalidArchiveEntry") }
        return target
    }
}
