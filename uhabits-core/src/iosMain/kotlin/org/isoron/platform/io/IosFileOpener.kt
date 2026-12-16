/*
 * Copyright (C) 2016-2025 Álinson Santos Xavier <git@axavier.org>
 *
 * This file is part of Loop Habit Tracker.
 *
 * Loop Habit Tracker is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by the
 * Free Software Foundation, either version 3 of the License, or (at your
 * option) any later version.
 *
 * Loop Habit Tracker is distributed in the hope that it will be useful, but
 * WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY
 * or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for
 * more details.
 *
 * You should have received a copy of the GNU General Public License along
 * with this program. If not, see <http://www.gnu.org/licenses/>.
 */

package org.isoron.platform.io

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import org.isoron.platform.gui.Image
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.dataWithBytes
import platform.Foundation.dataWithContentsOfFile
import platform.Foundation.writeToFile
import platform.posix.memcpy

/**
 * Files for Apple targets.
 *
 * Resources resolve to `$UHABITS_ASSETS/main/<path>`, then `$UHABITS_ASSETS/test/<path>`.
 * The iOS simulator test task sets `UHABITS_ASSETS` to `uhabits-core/assets`.
 * `simctl spawn` only forwards variables named `SIMCTL_CHILD_*`, so that name is
 * checked as well. When neither is set, the fallback is `./assets` if that
 * directory exists, otherwise `./uhabits-core/assets`.
 *
 * User files are relative to a per-process directory under `NSTemporaryDirectory`.
 */
@OptIn(ExperimentalForeignApi::class)
class IosFileOpener : FileOpener {
    override fun openResourceFile(path: String): ResourceFile = IosResourceFile(path)

    override fun openUserFile(path: String): UserFile = IosUserFile(joinPath(userRoot(), path))
}

@OptIn(ExperimentalForeignApi::class)
private class IosResourceFile(private val relativePath: String) : ResourceFile {
    private fun resolved(): String? {
        val root = assetsRoot().trimEnd('/')
        val main = "$root/main/$relativePath"
        val test = "$root/test/$relativePath"
        val files = NSFileManager.defaultManager
        return when {
            files.fileExistsAtPath(main) -> main
            files.fileExistsAtPath(test) -> test
            else -> null
        }
    }

    override suspend fun copyTo(dest: UserFile) {
        val path = resolved() ?: error("Resource not found: $relativePath")
        dest.writeBytes(readFile(path))
    }

    override suspend fun lines(): List<String> {
        val path = resolved() ?: error("Resource not found: $relativePath")
        return splitLines(readFile(path).decodeToString())
    }

    override suspend fun exists(): Boolean = resolved() != null

    override suspend fun toImage(): Image {
        error("IosResourceFile.toImage is implemented with the canvas actuals (T12)")
    }
}

@OptIn(ExperimentalForeignApi::class)
private class IosUserFile(override val pathString: String) : UserFile {
    override suspend fun delete() {
        val files = NSFileManager.defaultManager
        if (!files.fileExistsAtPath(pathString)) return
        files.removeItemAtPath(pathString, null)
    }

    override suspend fun exists(): Boolean {
        return NSFileManager.defaultManager.fileExistsAtPath(pathString)
    }

    override suspend fun lines(): List<String> {
        if (!exists()) error("File not found: $pathString")
        return splitLines(readFile(pathString).decodeToString())
    }

    override suspend fun writeString(content: String) {
        writeBytes(content.encodeToByteArray())
    }

    override suspend fun writeBytes(bytes: ByteArray) {
        ensureParent(pathString)
        val data = if (bytes.isEmpty()) {
            NSData.dataWithBytes(null, 0u)
        } else {
            bytes.usePinned { pinned ->
                NSData.dataWithBytes(pinned.addressOf(0), bytes.size.toULong())
            }
        }
        val wrote = data.writeToFile(pathString, true)
        if (!wrote) error("Cannot write $pathString")
    }

    override suspend fun readBytes(limit: Int): ByteArray {
        if (!exists()) error("File not found: $pathString")
        val all = readFile(pathString)
        if (all.size <= limit) return all
        return all.copyOf(limit)
    }

    override fun resolve(child: String): UserFile = IosUserFile(joinPath(pathString, child))

    override suspend fun listFiles(): List<UserFile>? {
        val names = NSFileManager.defaultManager.contentsOfDirectoryAtPath(pathString, null)
            ?: return null
        return names.map { name -> IosUserFile(joinPath(pathString, name.toString())) }
    }

    override suspend fun mkdirs() {
        val files = NSFileManager.defaultManager
        if (files.fileExistsAtPath(pathString)) return
        val created = files.createDirectoryAtPath(
            pathString,
            withIntermediateDirectories = true,
            attributes = null,
            error = null
        )
        if (!created && !files.fileExistsAtPath(pathString)) {
            error("Cannot create directory $pathString")
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun readFile(path: String): ByteArray {
    val data = NSData.dataWithContentsOfFile(path) ?: error("Cannot read $path")
    val size = data.length.toInt()
    if (size == 0 || data.bytes == null) return ByteArray(0)
    val out = ByteArray(size)
    out.usePinned { pinned ->
        memcpy(pinned.addressOf(0), data.bytes, data.length)
    }
    return out
}

@OptIn(ExperimentalForeignApi::class)
private fun ensureParent(path: String) {
    val parent = parentDir(path)
    val files = NSFileManager.defaultManager
    if (files.fileExistsAtPath(parent)) return
    files.createDirectoryAtPath(
        parent,
        withIntermediateDirectories = true,
        attributes = null,
        error = null
    )
}

private fun splitLines(text: String): List<String> {
    val lines = text.lines()
    return if (lines.lastOrNull() == "") lines.dropLast(1) else lines
}

private fun parentDir(path: String): String {
    val trimmed = path.trimEnd('/')
    val slash = trimmed.lastIndexOf('/')
    return if (slash <= 0) "/" else trimmed.substring(0, slash)
}

private fun joinPath(parent: String, child: String): String {
    if (child.startsWith("/")) return child
    return parent.trimEnd('/') + "/" + child
}

@OptIn(ExperimentalForeignApi::class)
private fun assetsRoot(): String {
    val env = NSProcessInfo.processInfo.environment
    val fromEnv = env["UHABITS_ASSETS"]?.toString()
        ?: env["SIMCTL_CHILD_UHABITS_ASSETS"]?.toString()
    if (!fromEnv.isNullOrBlank()) return fromEnv
    val cwd = NSFileManager.defaultManager.currentDirectoryPath.trimEnd('/')
    val direct = "$cwd/assets"
    if (NSFileManager.defaultManager.fileExistsAtPath(direct)) return direct
    return "$cwd/uhabits-core/assets"
}

@OptIn(ExperimentalForeignApi::class)
private fun userRoot(): String {
    if (cachedUserRoot == null) {
        val root = NSTemporaryDirectory().trimEnd('/') + "/uhabits-" +
            NSProcessInfo.processInfo.processIdentifier
        NSFileManager.defaultManager.createDirectoryAtPath(
            root,
            withIntermediateDirectories = true,
            attributes = null,
            error = null
        )
        cachedUserRoot = root
    }
    return cachedUserRoot!!
}

private var cachedUserRoot: String? = null
