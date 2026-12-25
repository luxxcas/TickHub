package com.luxxcas.tickhub.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** JVM 测试：覆盖 Keystore 密文层的 iv:ciphertext 编解码与损坏输入。 */
class TokenCipherFormatTest {

    @Test
    fun `pack 与 unpack 往返保留 IV 和密文且格式无换行`() {
        val iv = ByteArray(TokenCipherFormat.IV_BYTES) { (it * 17 + 3).toByte() }
        val body = "ghu_exampleToken".toByteArray(Charsets.UTF_8)

        val sealed = TokenCipherFormat.pack(iv, body)

        assertEquals(1, sealed.count { it == ':' })
        assertEquals(false, sealed.contains('\n'))
        val (outIv, outBody) = TokenCipherFormat.unpack(sealed)
        assertArrayEquals(iv, outIv)
        assertArrayEquals(body, outBody)
    }

    @Test
    fun `unpack 拒绝缺少分隔符的密文`() {
        assertThrows(IllegalArgumentException::class.java) {
            TokenCipherFormat.unpack("not-a-sealed-token")
        }
    }

    @Test
    fun `unpack 拒绝非法 IV 长度`() {
        val shortIv = java.util.Base64.getEncoder().encodeToString(ByteArray(8))
        val body = java.util.Base64.getEncoder().encodeToString("cipher".toByteArray())
        assertThrows(IllegalArgumentException::class.java) {
            TokenCipherFormat.unpack("$shortIv:$body")
        }
    }

    @Test
    fun `unpack 拒绝损坏的 Base64`() {
        val validIv = java.util.Base64.getEncoder().encodeToString(ByteArray(TokenCipherFormat.IV_BYTES))
        assertThrows(IllegalArgumentException::class.java) {
            TokenCipherFormat.unpack("$validIv:!!!not-base64!!!")
        }
    }
}
