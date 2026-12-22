package io.rudione.chatone.util.security

import java.io.File
import java.util.Base64
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull

class KeyFileTest {
    @Test
    fun unreadableExistingKeyDoesNotProvisionAReplacement() {
        val directory = createTempDirectory("chatone-key-test").toFile()
        val file = File(directory, "synthetic.key")
        try {
            val original = ByteArray(32) { 7 }
            val encoded = Base64.getEncoder().encodeToString(original)
            for (value in listOf("", "not-base64", "YQ==", encoded)) {
                file.writeText(value)
                assertNull(loadOrCreateKey(file, decode = { null }, generate = { error("unexpected generation") }))
                assertEquals(value, file.readText())
            }
            val restored = loadOrCreateKey(file, decode = { it }, generate = { error("unexpected generation") })
            assertContentEquals(original, restored)
        } finally {
            file.delete()
            directory.delete()
        }
    }

    @Test
    fun newFileMustRoundTripBeforeUse() {
        val directory = createTempDirectory("chatone-key-test").toFile()
        val file = File(directory, "synthetic.key")
        try {
            val original = ByteArray(32) { 5 }
            val generated = loadOrCreateKey(file, decode = { it }, generate = { original })
            assertContentEquals(original, generated)
            assertContentEquals(original, Base64.getDecoder().decode(file.readText()))
            file.delete()
            assertNull(loadOrCreateKey(file, decode = { null }, generate = { original }))
            assertEquals(0, directory.listFiles()!!.size)
            val winner = ByteArray(32) { 2 }
            val concurrent = loadOrCreateKey(file, decode = { it }, generate = {
                file.writeText(Base64.getEncoder().encodeToString(winner))
                original
            })
            assertContentEquals(winner, concurrent)
            assertEquals(1, directory.listFiles()!!.size)
        } finally {
            file.delete()
            directory.delete()
        }
    }
}
