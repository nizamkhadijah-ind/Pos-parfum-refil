package com.sumberbarokah.posparfumrefill.domain.license

import java.io.ByteArrayOutputStream
import java.util.zip.DataFormatException
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * Implementasi RFC 9285 Base45 (charset alfanumerik QR: 0-9, A-Z, spasi, $, %, *, +, -, ., /, :).
 */
object Base45Codec {
    const val ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ $%*+-./:"

    private val DECODE_TABLE = IntArray(128) { -1 }.apply {
        ALPHABET.forEachIndexed { index, ch ->
            this[ch.code] = index
        }
    }

    fun isValidAlphabetString(value: String): Boolean {
        for (i in 0 until value.length) {
            val code = value[i].code
            if (code >= DECODE_TABLE.size || DECODE_TABLE[code] < 0) {
                return false
            }
        }
        return true
    }

    fun encode(input: ByteArray): String {
        if (input.isEmpty()) return ""
        val outSize = (input.size / 2) * 3 + (input.size % 2) * 2
        val sb = StringBuilder(outSize)
        var i = 0
        while (i + 1 < input.size) {
            val n = ((input[i].toInt() and 0xFF) shl 8) or (input[i + 1].toInt() and 0xFF)
            val c = n % 45
            val d = (n / 45) % 45
            val e = n / 2_025
            sb.append(ALPHABET[c])
            sb.append(ALPHABET[d])
            sb.append(ALPHABET[e])
            i += 2
        }
        if (i < input.size) {
            val n = input[i].toInt() and 0xFF
            val c = n % 45
            val d = n / 45
            sb.append(ALPHABET[c])
            sb.append(ALPHABET[d])
        }
        return sb.toString()
    }

    fun decode(encoded: String): Result<ByteArray> {
        if (encoded.isEmpty()) {
            return Result.failure(IllegalArgumentException("Data Base45 kosong."))
        }
        if (encoded.length % 3 == 1) {
            return Result.failure(IllegalArgumentException("Panjang string Base45 tidak valid menurut RFC 9285."))
        }

        val outSize = (encoded.length / 3) * 2 + if (encoded.length % 3 == 2) 1 else 0
        val out = ByteArray(outSize)
        var outIdx = 0
        var i = 0

        while (i + 2 < encoded.length) {
            val c = decodeChar(encoded[i])
                ?: return Result.failure(IllegalArgumentException("Karakter Base45 tidak valid pada posisi $i."))
            val d = decodeChar(encoded[i + 1])
                ?: return Result.failure(IllegalArgumentException("Karakter Base45 tidak valid pada posisi ${i + 1}."))
            val e = decodeChar(encoded[i + 2])
                ?: return Result.failure(IllegalArgumentException("Karakter Base45 tidak valid pada posisi ${i + 2}."))

            val n = c + (45 * d) + (2_025 * e)
            if (n > 0xFFFF) {
                return Result.failure(IllegalArgumentException("Nilai 3-karakter Base45 melebihi batas 16-bit (RFC 9285)."))
            }
            out[outIdx++] = (n ushr 8).toByte()
            out[outIdx++] = (n and 0xFF).toByte()
            i += 3
        }

        if (i < encoded.length) {
            val c = decodeChar(encoded[i])
                ?: return Result.failure(IllegalArgumentException("Karakter Base45 tidak valid pada posisi $i."))
            val d = decodeChar(encoded[i + 1])
                ?: return Result.failure(IllegalArgumentException("Karakter Base45 tidak valid pada posisi ${i + 1}."))
            val n = c + (45 * d)
            if (n > 0xFF) {
                return Result.failure(IllegalArgumentException("Nilai 2-karakter Base45 melebihi batas 8-bit (RFC 9285)."))
            }
            out[outIdx] = n.toByte()
        }

        return Result.success(out)
    }

    private fun decodeChar(ch: Char): Int? {
        val code = ch.code
        if (code < 0 || code >= DECODE_TABLE.size) return null
        val value = DECODE_TABLE[code]
        return if (value >= 0) value else null
    }
}

/**
 * Kompresi dan dekompresi ZLIB (RFC 1950 wrapper standar) untuk transport QR Request v3.
 */
object ZlibTransportCodec {
    const val DEFAULT_MAX_DECOMPRESSED_BYTES = 4_096

    fun compress(
        input: ByteArray,
        maxInputBytes: Int = DEFAULT_MAX_DECOMPRESSED_BYTES,
        level: Int = Deflater.BEST_COMPRESSION
    ): Result<ByteArray> {
        if (input.isEmpty()) {
            return Result.failure(IllegalArgumentException("Input kompresi ZLIB tidak boleh kosong."))
        }
        if (maxInputBytes <= 0 || input.size > maxInputBytes) {
            return Result.failure(
                IllegalArgumentException("Ukuran payload melebihi batas maksimum $maxInputBytes byte.")
            )
        }

        val deflater = Deflater(level, false)
        return try {
            deflater.setInput(input)
            deflater.finish()
            val out = ByteArrayOutputStream(input.size)
            val buffer = ByteArray(1024)
            while (!deflater.finished()) {
                val count = deflater.deflate(buffer)
                if (count > 0) {
                    out.write(buffer, 0, count)
                } else if (!deflater.finished()) {
                    return Result.failure(IllegalStateException("Kompresi ZLIB gagal diselesaikan."))
                }
            }
            val compressed = out.toByteArray()
            if (compressed.size < 6) {
                return Result.failure(IllegalStateException("Keluaran stream ZLIB tidak valid."))
            }
            Result.success(compressed)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            deflater.end()
        }
    }

    fun decompress(
        compressed: ByteArray,
        maxDecompressedBytes: Int = DEFAULT_MAX_DECOMPRESSED_BYTES
    ): Result<ByteArray> = decompress(
        compressed = compressed,
        maxDecompressedBytes = maxDecompressedBytes,
        inflaterFactory = { Inflater(false) }
    )

    internal fun decompress(
        compressed: ByteArray,
        maxDecompressedBytes: Int,
        inflaterFactory: () -> Inflater
    ): Result<ByteArray> {
        if (compressed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Stream ZLIB kosong."))
        }
        if (maxDecompressedBytes <= 0) {
            return Result.failure(IllegalArgumentException("Batas ukuran dekompresi harus lebih dari nol."))
        }

        val inflater = inflaterFactory()
        return try {
            inflater.setInput(compressed)
            val out = ByteArrayOutputStream(minOf(compressed.size * 2, maxDecompressedBytes))
            val buffer = ByteArray(1024)
            var totalBytes = 0

            while (!inflater.finished()) {
                val count = inflater.inflate(buffer)
                if (count > 0) {
                    totalBytes += count
                    if (totalBytes > maxDecompressedBytes) {
                        return Result.failure(
                            IllegalArgumentException(
                                "Hasil dekompresi ZLIB melebihi batas maksimum $maxDecompressedBytes byte."
                            )
                        )
                    }
                    out.write(buffer, 0, count)
                } else {
                    if (inflater.finished()) {
                        break
                    }
                    if (inflater.needsInput()) {
                        return Result.failure(IllegalArgumentException("Stream ZLIB terpotong atau tidak lengkap."))
                    }
                    if (inflater.needsDictionary()) {
                        return Result.failure(IllegalArgumentException("Stream ZLIB memerlukan dictionary yang tidak didukung."))
                    }
                    return Result.failure(
                        IllegalArgumentException("Dekompresi ZLIB berhenti tanpa kemajuan pada stream tidak valid.")
                    )
                }
            }

            if (inflater.remaining != 0 || inflater.bytesRead != compressed.size.toLong()) {
                return Result.failure(
                    IllegalArgumentException("Ditemukan trailing data setelah akhir stream ZLIB.")
                )
            }

            val decompressed = out.toByteArray()
            if (decompressed.isEmpty()) {
                return Result.failure(IllegalArgumentException("Hasil dekompresi ZLIB kosong."))
            }
            Result.success(decompressed)
        } catch (e: DataFormatException) {
            Result.failure(IllegalArgumentException("Data ZLIB rusak atau bukan stream ZLIB standar.", e))
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            inflater.end()
        }
    }
}
