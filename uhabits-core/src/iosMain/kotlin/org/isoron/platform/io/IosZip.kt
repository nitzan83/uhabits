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
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import platform.zlib.Z_DEFAULT_COMPRESSION
import platform.zlib.Z_DEFAULT_STRATEGY
import platform.zlib.Z_DEFLATED
import platform.zlib.Z_FINISH
import platform.zlib.Z_OK
import platform.zlib.Z_STREAM_END
import platform.zlib.deflate
import platform.zlib.deflateBound
import platform.zlib.deflateEnd
import platform.zlib.deflateInit2
import platform.zlib.inflate
import platform.zlib.inflateEnd
import platform.zlib.inflateInit2
import platform.zlib.z_stream
import platform.zlib.crc32 as zlibCrc32

private const val LOCAL = 0x04034b50L
private const val CENTRAL = 0x02014b50L
private const val EOCD = 0x06054b50L
private const val UTF8 = 0x0800

private class Stored(
    val name: ByteArray,
    val method: Int,
    val crc: UInt,
    val payload: ByteArray,
    val rawSize: Int
)

private class Buf {
    private val data = ArrayList<Byte>(256)
    val size: Int get() = data.size

    fun u8(value: Int) {
        data.add((value and 0xff).toByte())
    }

    fun u16(value: Int) {
        u8(value)
        u8(value shr 8)
    }

    fun u32(value: Long) {
        u16((value and 0xffff).toInt())
        u16(((value shr 16) and 0xffff).toInt())
    }

    fun bytes(value: ByteArray) {
        value.forEach { data.add(it) }
    }

    fun toByteArray() = ByteArray(data.size) { data[it] }
}

actual class ZipReader actual constructor(bytes: ByteArray) {
    private val data = bytes

    actual suspend fun entries(): List<ZipEntry> {
        val eocd = findEocd(data)
        val count = u16(data, eocd + 8)
        var cursor = u32(data, eocd + 16).toInt()
        val result = ArrayList<ZipEntry>(count)
        repeat(count) {
            check(u32(data, cursor) == CENTRAL) { "bad central directory" }
            val method = u16(data, cursor + 10)
            val compSize = u32(data, cursor + 20).toInt()
            val rawSize = u32(data, cursor + 24).toInt()
            val nameLen = u16(data, cursor + 28)
            val extraLen = u16(data, cursor + 30)
            val commentLen = u16(data, cursor + 32)
            val name = data.decodeRange(cursor + 46, nameLen)
            val local = u32(data, cursor + 42).toInt()
            val dataAt = local + 30 + u16(data, local + 26) + u16(data, local + 28)
            val payload = data.copyOfRange(dataAt, dataAt + compSize)
            val raw = if (method == 0) payload else inflateRaw(payload, rawSize)
            result.add(ZipEntry(name, raw.decodeToString()))
            cursor += 46 + nameLen + extraLen + commentLen
        }
        return result
    }
}

actual class ZipWriter {
    private val items = mutableListOf<Stored>()

    actual fun addEntry(name: String, content: String) {
        val raw = content.encodeToByteArray()
        val deflated = deflateRaw(raw)
        val compressed = deflated.size < raw.size
        items.add(
            Stored(
                name = name.encodeToByteArray(),
                method = if (compressed) 8 else 0,
                crc = crc32Of(raw),
                payload = if (compressed) deflated else raw,
                rawSize = raw.size
            )
        )
    }

    actual suspend fun toBytes(): ByteArray {
        val buf = Buf()
        val offsets = IntArray(items.size)
        items.forEachIndexed { index, item ->
            offsets[index] = buf.size
            writeLocal(buf, item)
        }
        val centralAt = buf.size
        items.forEachIndexed { index, item -> writeCentral(buf, item, offsets[index]) }
        writeEocd(buf, items.size, buf.size - centralAt, centralAt)
        return buf.toByteArray()
    }
}

private fun writeLocal(buf: Buf, item: Stored) {
    buf.u32(LOCAL)
    buf.u16(20)
    buf.u16(UTF8)
    buf.u16(item.method)
    buf.u16(0)
    buf.u16(0)
    buf.u32(item.crc.toLong())
    buf.u32(item.payload.size.toLong())
    buf.u32(item.rawSize.toLong())
    buf.u16(item.name.size)
    buf.u16(0)
    buf.bytes(item.name)
    buf.bytes(item.payload)
}

private fun writeCentral(buf: Buf, item: Stored, offset: Int) {
    buf.u32(CENTRAL)
    buf.u16(20)
    buf.u16(20)
    buf.u16(UTF8)
    buf.u16(item.method)
    buf.u16(0)
    buf.u16(0)
    buf.u32(item.crc.toLong())
    buf.u32(item.payload.size.toLong())
    buf.u32(item.rawSize.toLong())
    buf.u16(item.name.size)
    buf.u16(0)
    buf.u16(0)
    buf.u16(0)
    buf.u16(0)
    buf.u32(0)
    buf.u32(offset.toLong())
    buf.bytes(item.name)
}

private fun writeEocd(buf: Buf, count: Int, centralSize: Int, centralAt: Int) {
    buf.u32(EOCD)
    buf.u16(0)
    buf.u16(0)
    buf.u16(count)
    buf.u16(count)
    buf.u32(centralSize.toLong())
    buf.u32(centralAt.toLong())
    buf.u16(0)
}

@OptIn(ExperimentalForeignApi::class)
private fun crc32Of(data: ByteArray): UInt {
    if (data.isEmpty()) return 0u
    return data.usePinned { pinned ->
        zlibCrc32(0uL, pinned.addressOf(0).reinterpret(), data.size.toUInt()).toUInt()
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun deflateRaw(input: ByteArray): ByteArray {
    if (input.isEmpty()) return ByteArray(0)
    return memScoped {
        val stream = alloc<z_stream>()
        check(deflateInit2(stream.ptr, Z_DEFAULT_COMPRESSION, Z_DEFLATED, -15, 8, Z_DEFAULT_STRATEGY) == Z_OK)
        val cap = deflateBound(stream.ptr, input.size.toULong()).toInt()
        val output = ByteArray(cap)
        val written = input.usePinned { pinIn ->
            output.usePinned { pinOut ->
                stream.next_in = pinIn.addressOf(0).reinterpret()
                stream.avail_in = input.size.toUInt()
                stream.next_out = pinOut.addressOf(0).reinterpret()
                stream.avail_out = cap.toUInt()
                check(deflate(stream.ptr, Z_FINISH) == Z_STREAM_END)
                cap - stream.avail_out.toInt()
            }
        }
        deflateEnd(stream.ptr)
        output.copyOf(written)
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun inflateRaw(input: ByteArray, rawSize: Int): ByteArray {
    if (rawSize == 0) return ByteArray(0)
    return memScoped {
        val stream = alloc<z_stream>()
        check(inflateInit2(stream.ptr, -15) == Z_OK)
        val output = ByteArray(rawSize)
        input.usePinned { pinIn ->
            output.usePinned { pinOut ->
                stream.next_in = pinIn.addressOf(0).reinterpret()
                stream.avail_in = input.size.toUInt()
                stream.next_out = pinOut.addressOf(0).reinterpret()
                stream.avail_out = rawSize.toUInt()
                check(inflate(stream.ptr, Z_FINISH) == Z_STREAM_END)
            }
        }
        inflateEnd(stream.ptr)
        output
    }
}

private fun findEocd(data: ByteArray): Int {
    val from = maxOf(0, data.size - 22 - 65535)
    for (index in data.size - 22 downTo from) {
        if (u32(data, index) == EOCD) return index
    }
    error("not a zip")
}

private fun u16(data: ByteArray, index: Int): Int =
    (data[index].toInt() and 0xff) or ((data[index + 1].toInt() and 0xff) shl 8)

private fun u32(data: ByteArray, index: Int): Long =
    (u16(data, index).toLong() and 0xffff) or ((u16(data, index + 2).toLong() and 0xffff) shl 16)

private fun ByteArray.decodeRange(start: Int, length: Int): String =
    copyOfRange(start, start + length).decodeToString()
