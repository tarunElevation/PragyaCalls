package com.pragya.calls

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object RecCrypto {
    private const val ALIAS = "pragya_rec_key"
    private const val EXT = ".enc"

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        g.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return g.generateKey()
    }

    fun isEnc(f: File) = f.name.endsWith(EXT)

    // plain -> plain.enc (12 बाइट IV + GCM डेटा). सफल हो तभी सादी फाइल मिटती है
    fun encryptFile(plain: File): File? {
        return try {
            val out = File(plain.parentFile, plain.name + EXT)
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.ENCRYPT_MODE, key())
            out.outputStream().use { o ->
                o.write(c.iv)
                CipherOutputStream(o, c).use { co -> plain.inputStream().use { it.copyTo(co) } }
            }
            if (out.length() > 12 && plain.delete()) out else { out.delete(); null }
        } catch (e: Exception) { null }
    }

    // enc -> cache में अस्थायी सादी फाइल (बजाने के लिए)
    fun decryptToCache(ctx: Context, enc: File): File? {
        return try {
            val dir = File(ctx.cacheDir, "play").apply { mkdirs() }
            val out = File(dir, enc.name.removeSuffix(EXT))
            enc.inputStream().use { i ->
                val iv = ByteArray(12)
                if (i.read(iv) != 12) return null
                val c = Cipher.getInstance("AES/GCM/NoPadding")
                c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
                CipherInputStream(i, c).use { ci -> out.outputStream().use { ci.copyTo(it) } }
            }
            out
        } catch (e: Exception) { null }
    }

    fun clearCache(ctx: Context) {
        try { File(ctx.cacheDir, "play").listFiles()?.forEach { it.delete() } } catch (e: Exception) { }
    }

    // पुरानी सादी .m4a फाइलें एक बार एन्क्रिप्ट; कितनी हुईं वो लौटाता है
    fun migrateOld(ctx: Context): Int {
        val dir = File(ctx.getExternalFilesDir(null), "PragyaRecordings")
        var n = 0
        dir.listFiles()?.filter { it.name.endsWith(".m4a") }?.forEach { if (encryptFile(it) != null) n++ }
        return n
    }
}
