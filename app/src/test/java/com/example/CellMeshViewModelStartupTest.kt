package com.example

import android.app.Application
import androidx.lifecycle.ViewModelStore
import com.example.core.ImeiSecurityVault
import com.example.viewmodel.CellMeshViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import javax.crypto.SecretKey

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CellMeshViewModelStartupTest {

    @Test
    fun `viewModel initializes cleanly without startup crash`() {
        val app: Application = RuntimeEnvironment.getApplication()
        val vm = CellMeshViewModel(app)
        try {
            assertTrue(vm.settings.value.deviceSignature.isNotBlank())
            assertTrue(vm.securityShield.value.deviceBindingToken.startsWith("BND-"))
            assertTrue(vm.simBridgeState.value.appRamMaxMb > 0L)
        } finally {
            // Ensure viewModelScope and background monitors are cleanly released
            val store = ViewModelStore()
            store.put("vm", vm)
            store.clear()
        }
    }

    @Test
    fun `hmacHex falls back safely when keystore key throws`() {
        val brokenKey = object : SecretKey {
            override fun getAlgorithm(): String = "BROKEN_ALGO"
            override fun getFormat(): String? = null
            override fun getEncoded(): ByteArray? = null
        }
        val signingKey = ImeiSecurityVault.SigningKey(key = brokenKey, isHardwareKeystore = true)
        val first = ImeiSecurityVault.hmacHex("test-payload", signingKey)
        val second = ImeiSecurityVault.hmacHex("test-payload", signingKey)
        assertEquals(64, first.length)
        assertEquals(first, second)
    }
}
