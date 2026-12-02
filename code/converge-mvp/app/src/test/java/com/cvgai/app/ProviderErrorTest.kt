package com.cvgai.app

import com.cvgai.app.core.provider.ProviderErrorKind
import com.cvgai.app.core.provider.ProviderErrorNormalizer
import org.junit.Assert.assertEquals
import org.junit.Test

class ProviderErrorTest {

    @Test
    fun authErrorsAreNormalized() {
        assertEquals(ProviderErrorKind.AUTH, ProviderErrorNormalizer.fromHttp(401).kind)
        assertEquals(ProviderErrorKind.AUTH, ProviderErrorNormalizer.fromHttp(403).kind)
    }

    @Test
    fun quotaAndInputAreNormalized() {
        assertEquals(ProviderErrorKind.QUOTA, ProviderErrorNormalizer.fromHttp(429).kind)
        assertEquals(ProviderErrorKind.INPUT, ProviderErrorNormalizer.fromHttp(413).kind)
    }

    @Test
    fun serverErrorsAreNormalized() {
        assertEquals(ProviderErrorKind.SERVER, ProviderErrorNormalizer.fromHttp(503).kind)
    }

    @Test
    fun networkExceptionIsNormalized() {
        assertEquals(
            ProviderErrorKind.NETWORK,
            ProviderErrorNormalizer.fromException(java.io.IOException("timeout")).kind
        )
    }

    @Test
    fun messageIsShortChinese() {
        val message = ProviderErrorNormalizer.fromHttp(401).message
        assert(message.length <= 20)
        assert(message.contains("密钥"))
    }
}
