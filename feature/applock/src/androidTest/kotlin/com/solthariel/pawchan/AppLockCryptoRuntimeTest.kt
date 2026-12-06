package com.solthariel.pawchan

import android.hardware.biometrics.BiometricManager
import androidx.test.platform.app.InstrumentationRegistry
import com.solthariel.pawchan.security.AppLockCrypto
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.security.KeyStore

/** Requires a real Android Keystore; never substitutes a JVM fake for device security. */
class AppLockCryptoRuntimeTest {
    private val namespace = "app_lock_crypto_runtime_test"
    private val otherNamespace = "app_lock_crypto_runtime_test_other"
    private val keys = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    private val salt = ByteArray(16) { it.toByte() }

    @After fun removeTestKeys() {
        for (name in listOf(namespace, otherNamespace)) {
            keys.deleteEntry("$name.pin.pepper.v1")
            keys.deleteEntry("$name.biometric.v1")
        }
    }

    @Test fun verifierIsStableForTheSamePinSaltAndInstallationKey() {
        val first = AppLockCrypto(namespace).verifier("1840", salt)
        val second = AppLockCrypto(namespace).verifier("1840", salt)
        assertEquals(SHA256_BYTES, first.size)
        assertArrayEquals(first, second)
    }

    @Test fun verifierChangesWithThePinAndWithTheSalt() {
        val crypto = AppLockCrypto(namespace)
        val base = crypto.verifier("1840", salt)
        assertFalse(base.contentEquals(crypto.verifier("1841", salt)))
        assertFalse(base.contentEquals(crypto.verifier("1840", ByteArray(16) { (it + 1).toByte() })))
    }

    @Test fun verifierIsBoundToTheNonExportableInstallationKey() {
        val first = AppLockCrypto(namespace).verifier("1840", salt)
        val other = AppLockCrypto(otherNamespace).verifier("1840", salt)
        assertFalse(first.contentEquals(other))
    }

    @Test fun pinKeyIsCreatedOnFirstUseAndStaysInTheKeystore() {
        val alias = "$namespace.pin.pepper.v1"
        assertFalse(keys.containsAlias(alias))
        AppLockCrypto(namespace).verifier("1840", salt)
        assertTrue(keys.containsAlias(alias))
        val created = keys.getCreationDate(alias)
        AppLockCrypto(namespace).verifier("0000", salt)
        assertEquals(created, keys.getCreationDate(alias))
    }

    @Test fun clearingAMissingBiometricKeyIsHarmless() {
        AppLockCrypto(namespace).clearBiometricKey()
        assertFalse(keys.containsAlias("$namespace.biometric.v1"))
    }

    @Test fun biometricKeyIsReusedRecreatedAndCleared() {
        assumeTrue("needs an enrolled strong biometric", strongBiometricEnrolled())
        val alias = "$namespace.biometric.v1"
        val crypto = AppLockCrypto(namespace)
        val cipher = crypto.biometricCipher(recreate = false)
        assertEquals("AES/GCM/NoPadding", cipher.algorithm)
        assertNotNull(cipher.iv)
        val created = keys.getCreationDate(alias)
        crypto.biometricCipher(recreate = false)
        assertEquals(created, keys.getCreationDate(alias))
        crypto.biometricCipher(recreate = true)
        assertTrue(keys.containsAlias(alias))
        crypto.clearBiometricKey()
        assertFalse(keys.containsAlias(alias))
    }

    private fun strongBiometricEnrolled(): Boolean {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val manager = context.getSystemService(BiometricManager::class.java)
        return manager?.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
            BiometricManager.BIOMETRIC_SUCCESS
    }

    private companion object {
        const val SHA256_BYTES = 32
    }
}
