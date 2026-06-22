package com.example.s_app

import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.random.Random

object PasswordHasher {
    private const val SaltSize = 16
    private const val HashSize = 32
    private const val IterationCount = 10_000

    @OptIn(ExperimentalEncodingApi::class)
    fun hashPassword(password: String): String {
        val salt = ByteArray(SaltSize)
        Random.nextBytes(salt)

        val hash = pbkdf2HmacSha256(password.encodeToByteArray(), salt, IterationCount, HashSize)
        val hashBytes = ByteArray(SaltSize + HashSize)
        salt.copyInto(hashBytes, destinationOffset = 0)
        hash.copyInto(hashBytes, destinationOffset = SaltSize)
        return Base64.encode(hashBytes)
    }

    @OptIn(ExperimentalEncodingApi::class)
    fun verifyPassword(password: String, storedHash: String): Boolean {
        val hashBytes = runCatching { Base64.decode(storedHash) }.getOrElse { return false }
        if (hashBytes.size != SaltSize + HashSize) return false

        val salt = hashBytes.copyOfRange(0, SaltSize)
        val expected = hashBytes.copyOfRange(SaltSize, SaltSize + HashSize)
        val actual = pbkdf2HmacSha256(password.encodeToByteArray(), salt, IterationCount, HashSize)
        return constantTimeEquals(expected, actual)
    }

    private fun pbkdf2HmacSha256(password: ByteArray, salt: ByteArray, iterations: Int, dkLen: Int): ByteArray {
        val blocks = (dkLen + 31) / 32
        val output = ByteArray(blocks * 32)

        for (blockIndex in 1..blocks) {
            val saltBlock = salt + intToBigEndian(blockIndex)
            var u = hmacSha256(password, saltBlock)
            val t = u.copyOf()

            repeat(iterations - 1) {
                u = hmacSha256(password, u)
                for (i in t.indices) t[i] = (t[i].toInt() xor u[i].toInt()).toByte()
            }

            t.copyInto(output, destinationOffset = (blockIndex - 1) * 32)
        }

        return output.copyOf(dkLen)
    }

    private fun intToBigEndian(value: Int): ByteArray = byteArrayOf(
        (value ushr 24).toByte(),
        (value ushr 16).toByte(),
        (value ushr 8).toByte(),
        value.toByte(),
    )

    private fun hmacSha256(key: ByteArray, message: ByteArray): ByteArray {
        val blockSize = 64
        val normalizedKey = when {
            key.size > blockSize -> sha256(key)
            key.size < blockSize -> key + ByteArray(blockSize - key.size)
            else -> key
        }

        val oPad = ByteArray(blockSize) { (normalizedKey[it].toInt() xor 0x5c).toByte() }
        val iPad = ByteArray(blockSize) { (normalizedKey[it].toInt() xor 0x36).toByte() }
        return sha256(oPad + sha256(iPad + message))
    }

    private fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean {
        if (a.size != b.size) return false
        var diff = 0
        for (i in a.indices) diff = diff or (a[i].toInt() xor b[i].toInt())
        return diff == 0
    }

    private fun sha256(input: ByteArray): ByteArray {
        val k = intArrayOf(
            0x428a2f98, 0x71374491, 0xb5c0fbcf.toInt(), 0xe9b5dba5.toInt(),
            0x3956c25b, 0x59f111f1, 0x923f82a4.toInt(), 0xab1c5ed5.toInt(),
            0xd807aa98.toInt(), 0x12835b01, 0x243185be, 0x550c7dc3,
            0x72be5d74, 0x80deb1fe.toInt(), 0x9bdc06a7.toInt(), 0xc19bf174.toInt(),
            0xe49b69c1.toInt(), 0xefbe4786.toInt(), 0x0fc19dc6, 0x240ca1cc,
            0x2de92c6f, 0x4a7484aa, 0x5cb0a9dc, 0x76f988da.toInt(),
            0x983e5152.toInt(), 0xa831c66d.toInt(), 0xb00327c8.toInt(), 0xbf597fc7.toInt(),
            0xc6e00bf3.toInt(), 0xd5a79147.toInt(), 0x06ca6351, 0x14292967,
            0x27b70a85, 0x2e1b2138, 0x4d2c6dfc, 0x53380d13,
            0x650a7354, 0x766a0abb, 0x81c2c92e.toInt(), 0x92722c85.toInt(),
            0xa2bfe8a1.toInt(), 0xa81a664b.toInt(), 0xc24b8b70.toInt(), 0xc76c51a3.toInt(),
            0xd192e819.toInt(), 0xd6990624.toInt(), 0xf40e3585.toInt(), 0x106aa070,
            0x19a4c116, 0x1e376c08, 0x2748774c, 0x34b0bcb5,
            0x391c0cb3, 0x4ed8aa4a, 0x5b9cca4f, 0x682e6ff3,
            0x748f82ee, 0x78a5636f, 0x84c87814.toInt(), 0x8cc70208.toInt(),
            0x90befffa.toInt(), 0xa4506ceb.toInt(), 0xbef9a3f7.toInt(), 0xc67178f2.toInt(),
        )

        val h = intArrayOf(
            0x6a09e667,
            0xbb67ae85.toInt(),
            0x3c6ef372,
            0xa54ff53a.toInt(),
            0x510e527f,
            0x9b05688c.toInt(),
            0x1f83d9ab,
            0x5be0cd19,
        )

        val padded = padMessage(input)
        val w = IntArray(64)

        for (offset in padded.indices step 64) {
            for (i in 0 until 16) {
                val index = offset + i * 4
                w[i] = ((padded[index].toInt() and 0xff) shl 24) or
                    ((padded[index + 1].toInt() and 0xff) shl 16) or
                    ((padded[index + 2].toInt() and 0xff) shl 8) or
                    (padded[index + 3].toInt() and 0xff)
            }
            for (i in 16 until 64) {
                val s0 = rotr(w[i - 15], 7) xor rotr(w[i - 15], 18) xor (w[i - 15] ushr 3)
                val s1 = rotr(w[i - 2], 17) xor rotr(w[i - 2], 19) xor (w[i - 2] ushr 10)
                w[i] = w[i - 16] + s0 + w[i - 7] + s1
            }

            var a = h[0]
            var b = h[1]
            var c = h[2]
            var d = h[3]
            var e = h[4]
            var f = h[5]
            var g = h[6]
            var hh = h[7]

            for (i in 0 until 64) {
                val s1 = rotr(e, 6) xor rotr(e, 11) xor rotr(e, 25)
                val ch = (e and f) xor (e.inv() and g)
                val temp1 = hh + s1 + ch + k[i] + w[i]
                val s0 = rotr(a, 2) xor rotr(a, 13) xor rotr(a, 22)
                val maj = (a and b) xor (a and c) xor (b and c)
                val temp2 = s0 + maj

                hh = g
                g = f
                f = e
                e = d + temp1
                d = c
                c = b
                b = a
                a = temp1 + temp2
            }

            h[0] += a
            h[1] += b
            h[2] += c
            h[3] += d
            h[4] += e
            h[5] += f
            h[6] += g
            h[7] += hh
        }

        return ByteArray(32).also { result ->
            for (i in h.indices) {
                result[i * 4] = (h[i] ushr 24).toByte()
                result[i * 4 + 1] = (h[i] ushr 16).toByte()
                result[i * 4 + 2] = (h[i] ushr 8).toByte()
                result[i * 4 + 3] = h[i].toByte()
            }
        }
    }

    private fun rotr(value: Int, bits: Int): Int = (value ushr bits) or (value shl (32 - bits))

    private fun padMessage(input: ByteArray): ByteArray {
        val bitLength = input.size.toLong() * 8L
        val withOneBit = input + 0x80.toByte()
        val zeroPaddingLength = (64 - ((withOneBit.size + 8) % 64)) % 64
        val padded = withOneBit + ByteArray(zeroPaddingLength) + ByteArray(8)

        for (i in 0 until 8) {
            padded[padded.lastIndex - i] = ((bitLength ushr (i * 8)) and 0xff).toByte()
        }
        return padded
    }
}
