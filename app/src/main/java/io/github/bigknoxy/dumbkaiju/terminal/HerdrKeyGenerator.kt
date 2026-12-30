package io.github.bigknoxy.dumbkaiju.terminal

import com.jcraft.jsch.JSch
import com.jcraft.jsch.KeyPair
import java.io.ByteArrayOutputStream

data class GeneratedSshKeyPair(
    val privateKeyPem: String,
    val publicKeyAuthorizedLine: String
)

/**
 * Generates an in-app RSA SSH keypair for the Herdr terminal and builds the
 * one-line devbox install command for the generated public key.
 */
object HerdrKeyGenerator {
    private const val RSA_KEY_BITS = 2048
    private const val DEFAULT_COMMENT = "dumbkaiju@phone"

    fun generateRsaKeyPair(comment: String = DEFAULT_COMMENT): GeneratedSshKeyPair {
        val jsch = JSch()
        val keyPair = KeyPair.genKeyPair(jsch, KeyPair.RSA, RSA_KEY_BITS)
        try {
            val privateOut = ByteArrayOutputStream()
            keyPair.writePrivateKey(privateOut)
            val publicOut = ByteArrayOutputStream()
            keyPair.writePublicKey(publicOut, comment)
            return GeneratedSshKeyPair(
                privateKeyPem = privateOut.toString(Charsets.UTF_8.name()),
                publicKeyAuthorizedLine = publicOut.toString(Charsets.UTF_8.name()).trim()
            )
        } finally {
            keyPair.dispose()
        }
    }

    fun buildAuthorizedKeysCommand(publicKeyLine: String): String =
        "mkdir -p ~/.ssh && chmod 700 ~/.ssh && echo '${publicKeyLine.trim()}' >> ~/.ssh/authorized_keys && chmod 600 ~/.ssh/authorized_keys"
}
