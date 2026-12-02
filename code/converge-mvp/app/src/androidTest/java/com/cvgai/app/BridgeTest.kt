package com.cvgai.app

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.cvgai.app.core.bridge.BridgeContract
import com.cvgai.app.core.bridge.BridgeManager
import com.cvgai.app.feature.bridge.BridgeActivity
import kotlinx.coroutines.runBlocking
import java.util.concurrent.LinkedBlockingQueue
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class BridgeTest {

    private val ctx: Context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    private val resultQueue = LinkedBlockingQueue<Intent>()
    private var resultReceiver: BroadcastReceiver? = null
    private var lastResult: Intent? = null

    @Before
    fun setUp() {
        BridgeManager.clearForTest()
        lastResult = null
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action == BridgeContract.ACTION_RESULT) { lastResult = intent; resultQueue.offer(intent) }
            }
        }
        resultReceiver = receiver
        ctx.registerReceiver(receiver, IntentFilter(BridgeContract.ACTION_RESULT))
    }

    @After
    fun tearDown() {
        resultReceiver?.let { ctx.unregisterReceiver(it) }
        resultReceiver = null
        resultQueue.clear()
    }

    @Test
    fun authorizedCallerGetsIndependentReports() = runBlocking {
        val result = BridgeManager.submit(ctx, "choose storage", 2, ctx.packageName)

        assertTrue(result.ok)
        assertEquals(2, result.reportCount)
        assertTrue(result.summary.contains("bridge-model-a"))
        assertTrue(result.summary.contains("bridge-model-b"))
    }

    @Test
    fun unauthorizedCallerIsRejectedWithoutResultBroadcast() = runBlocking {
        val result = BridgeManager.submit(ctx, "topic", 2, "com.evil.app")

        assertFalse(result.ok)
        assertTrue(result.error.contains("unauthorized"))
        assertFalse(waitForResultIntent(1200))
    }

    @Test
    fun unknownPackageIsNotTrusted() = runBlocking {
        val result = BridgeManager.submit(ctx, "topic", 2, "com.no.such.app")

        assertFalse(result.ok)
        assertFalse(waitForResultIntent(1200))
    }

    @Test
    fun broadcastSubmitReturnsResult() {
        submitViaBroadcast(ctx.packageName, false)

        assertTrue(waitForResultIntent(3000))
        assertTrue(lastResult!!.getBooleanExtra(BridgeContract.EXTRA_OK, false))
        assertEquals(2, lastResult!!.getIntExtra(BridgeContract.EXTRA_REPORT_COUNT, 0))
    }

    @Test
    fun unauthorizedBroadcastCannotExecute() {
        // callback 不一致：真实 caller 可信，但声明 callback 指向别的包名；不执行任务，回投 OK=false。
        submitViaBroadcast("com.evil.app", true)

        assertTrue(waitForResultIntent(3000))
        assertFalse(lastResult!!.getBooleanExtra(BridgeContract.EXTRA_OK, true))
        assertFalse(BridgeManager.lastResult!!.ok)
    }

    @Test
    fun callbackSpoofInBroadcastIsRejected() {
        submitViaBroadcast("com.evil.app", true)

        assertTrue(waitForResultIntent(3000))
        assertFalse(lastResult!!.getBooleanExtra(BridgeContract.EXTRA_OK, true))
        assertTrue(lastResult!!.getStringExtra(BridgeContract.EXTRA_ERROR).orEmpty().contains("unauthorized"))
        assertEquals(ctx.packageName, BridgeManager.lastCaller)
    }

    @Test
    fun unauthorizedBroadcastWithForgedPermissionIsRejected() {
        // 伪造 extra 不能绕过 callback 一致性校验：caller 仍可信、callback 仍不一致，应收到拒绝广播。
        val submit = Intent(BridgeContract.ACTION_SUBMIT)
            .setPackage(ctx.packageName)
            .putExtra(BridgeContract.EXTRA_TOPIC, "bridge test")
            .putExtra(BridgeContract.EXTRA_ROUNDS, 2)
            .putExtra(BridgeContract.EXTRA_CALLBACK, "com.evil.app")
        val forged = Intent(submit).putExtra("com.cvgai.app.test.extra.FORGED_PERMISSION", true)

        ctx.sendBroadcast(forged)

        assertTrue(waitForResultIntent(3000))
        assertFalse(lastResult!!.getBooleanExtra(BridgeContract.EXTRA_OK, true))
        assertTrue(lastResult!!.getStringExtra(BridgeContract.EXTRA_ERROR).orEmpty().contains("unauthorized"))
        assertFalse(BridgeManager.lastResult!!.ok)
    }

    @Test
    fun deeplinkWithoutAllowDoesNotExecute() {
        val uri = Uri.parse("cvgai://bridge?topic=choose%20storage&rounds=2&callback=com.evil.app")
        val intent = Intent(Intent.ACTION_VIEW, uri).setComponent(
            ComponentName(ctx, BridgeActivity::class.java)
        )
        val scenario = ActivityScenario.launch<BridgeActivity>(intent)
        try {
            Thread.sleep(600)
            assertEquals(null, BridgeManager.lastResult)
        assertFalse(waitForResultIntent(1200))
        } finally {
            scenario.close()
        }
    }

    @Test
    fun deeplinkUriCallbackCannotSpoofCaller() {
        val uri = Uri.parse("cvgai://bridge?topic=choose%20storage&rounds=2&callback=com.evil.app")
        val intent = Intent(Intent.ACTION_VIEW, uri).setComponent(
            ComponentName(ctx, BridgeActivity::class.java)
        )
        val scenario = ActivityScenario.launch<BridgeActivity>(intent)
        try {
            scenario.onActivity { activity ->
                val params = activity.parseParamsForTest(activity.intent)
                assertEquals("", params.caller)
                assertEquals("com.evil.app", params.callback)
            }
        } finally {
            scenario.close()
        }
    }

    private fun submitViaBroadcast(callback: String, explicit: Boolean) {
        val submit = Intent(BridgeContract.ACTION_SUBMIT)
            .setPackage(ctx.packageName)
            .putExtra(BridgeContract.EXTRA_TOPIC, "bridge test")
            .putExtra(BridgeContract.EXTRA_ROUNDS, 2)
        if (explicit || callback == ctx.packageName) {
            submit.putExtra(BridgeContract.EXTRA_CALLBACK, callback)
        }
        ctx.sendBroadcast(submit)
        Thread.sleep(800)
    }

    private fun waitForResultIntent(timeoutMs: Long = 1200): Boolean {
        return resultQueue.poll(timeoutMs, TimeUnit.MILLISECONDS) != null || lastResult != null
    }
}



