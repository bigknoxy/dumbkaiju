package io.github.bigknoxy.dumbkaiju.terminal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HerdrKeyGeneratorTest {

    @Test
    fun generateRsaKeyPair_producesValidPemAndAuthorizedKeyLine() {
        val pair = HerdrKeyGenerator.generateRsaKeyPair()

        assertTrue(
            "Private key must be PEM encoded",
            pair.privateKeyPem.contains("-----BEGIN")
        )
        assertTrue(
            "Private key must terminate with PEM footer",
            pair.privateKeyPem.contains("-----END")
        )
        assertTrue(
            "Private key must contain PRIVATE KEY marker",
            pair.privateKeyPem.contains("PRIVATE KEY-----")
        )
        assertTrue(
            "Public key must be an authorized_keys ssh-rsa line",
            pair.publicKeyAuthorizedLine.startsWith("ssh-rsa ")
        )
        assertTrue(
            "Public key must include default dumbkaiju@phone comment",
            pair.publicKeyAuthorizedLine.endsWith(" dumbkaiju@phone")
        )
        assertFalse(
            "Public key must be a single line",
            pair.publicKeyAuthorizedLine.contains('\n')
        )
    }

    @Test
    fun generateRsaKeyPair_usesProvidedComment() {
        val pair = HerdrKeyGenerator.generateRsaKeyPair("devbox@monarch")

        assertTrue(pair.publicKeyAuthorizedLine.startsWith("ssh-rsa "))
        assertTrue(pair.publicKeyAuthorizedLine.endsWith(" devbox@monarch"))
    }

    @Test
    fun buildAuthorizedKeysCommand_buildsOneLineInstallCommand() {
        val publicKey = "ssh-rsa AAAAB3NzaC1yc2EAAAADAQABAAABgQExampleKeyMaterial dumbkaiju@phone"

        val command = HerdrKeyGenerator.buildAuthorizedKeysCommand("  $publicKey  ")

        assertEquals(
            "mkdir -p ~/.ssh && chmod 700 ~/.ssh && echo '$publicKey' >> ~/.ssh/authorized_keys && chmod 600 ~/.ssh/authorized_keys",
            command
        )
        assertFalse("Install command must be a single line", command.contains('\n'))
        assertTrue(command.contains("chmod 700 ~/.ssh"))
        assertTrue(command.contains("chmod 600 ~/.ssh/authorized_keys"))
    }
}
