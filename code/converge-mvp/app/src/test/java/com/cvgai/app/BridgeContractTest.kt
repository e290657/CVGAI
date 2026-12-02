package com.cvgai.app

import com.cvgai.app.core.bridge.BridgeContract
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BridgeContractTest {

    @Test
    fun permissionNameIsUniqueAndNotLegacyName() {
        assertTrue(BridgeContract.BRIDGE_PERMISSION.startsWith("com.cvgai.app.permission.BRIDGE_"))
        assertFalse(BridgeContract.BRIDGE_PERMISSION == "com.cvgai.app.permission.BRIDGE")
    }

    @Test
    fun callbackConsistencyOnlyAcceptsSameOrEmpty() {
        assertTrue(BridgeContract.isCallbackConsistent(null, "com.cvgai.app"))
        assertTrue(BridgeContract.isCallbackConsistent("", "com.cvgai.app"))
        assertTrue(BridgeContract.isCallbackConsistent("  com.cvgai.app  ", "com.cvgai.app"))
        assertFalse(BridgeContract.isCallbackConsistent("com.evil.app", "com.cvgai.app"))
        assertFalse(BridgeContract.isCallbackConsistent("com.cvgai.app.test", "com.cvgai.app"))
    }

    @Test
    fun deepLinkCallerIgnoresUriCallback() {
        assertEquals("com.trusted.app", BridgeContract.resolveDeepLinkCaller(" com.trusted.app "))
        assertEquals("", BridgeContract.resolveDeepLinkCaller(null))
        assertEquals("", BridgeContract.resolveDeepLinkCaller("  "))
    }

    @Test
    fun normalizePackageTrimsInput() {
        assertEquals("com.cvgai.app", BridgeContract.normalizePackage(" com.cvgai.app "))
        assertEquals("", BridgeContract.normalizePackage(null))
    }
}