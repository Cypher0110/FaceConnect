package com.faceconnect.app.security

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.security.keystore.StrongBoxUnavailableException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

class EncryptedTemplate(val iv: ByteArray, val ciphertext: ByteArray)

/**
 * Face template encryption.
 *
 *  • AES-256-GCM: authenticated encryption — any change to the stored bytes is detected.
 *  • Key lives in the Android Keystore and can never be exported. On phones with a StrongBox
 *    security chip the key is generated inside that dedicated hardware; otherwise in the
 *    phone's Trusted Execution Environment.
 *  • Each template is bound to its user ID (GCM associated data), so one person's encrypted
 *    template can't be copied onto another account.
 *  • A fresh random IV per encryption; decrypted templates are wiped from memory after use.
 */
@Singleton
class FaceTemplateCipher @Inject constructor() {

    fun encrypt(template: FloatArray, userId: String): EncryptedTemplate {
        val plain = ByteBuffer.allocate(template.size * 4).order(ByteOrder.LITTLE_ENDIAN).also { buf ->
            template.forEach { buf.putFloat(it) }
        }.array()
        try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            cipher.updateAAD(aad(userId))
            return EncryptedTemplate(cipher.iv, cipher.doFinal(plain))
        } finally {
            plain.fill(0)
        }
    }

    fun decrypt(encrypted: EncryptedTemplate, userId: String): FloatArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, encrypted.iv))
        cipher.updateAAD(aad(userId))
        val plain = cipher.doFinal(encrypted.ciphertext)
        try {
            val buf = ByteBuffer.wrap(plain).order(ByteOrder.LITTLE_ENDIAN)
            return FloatArray(plain.size / 4) { buf.getFloat() }
        } finally {
            plain.fill(0)
        }
    }

    private fun aad(userId: String) = "faceconnect-template:$userId".toByteArray(Charsets.UTF_8)

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                return generateKey(strongBox = true)
            } catch (e: StrongBoxUnavailableException) {
                // No StrongBox chip on this phone — fall back to the TEE-backed Keystore.
            }
        }
        return generateKey(strongBox = false)
    }

    private fun generateKey(strongBox: Boolean): SecretKey {
        val builder = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
        if (strongBox && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) builder.setIsStrongBoxBacked(true)
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(builder.build())
        return generator.generateKey()
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "faceconnect_face_template_key_v2"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
