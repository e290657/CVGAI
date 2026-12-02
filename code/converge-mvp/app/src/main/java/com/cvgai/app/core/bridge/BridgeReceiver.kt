package com.cvgai.app.core.bridge

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** M7：显式广播提交入口，受唯一签名权限保护；caller 从发送方 UID 反查。 */
class BridgeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != BridgeContract.ACTION_SUBMIT) return

        // 广播异步投递：API29+ 用 getSendingUid() 反射取真实发送方 UID；
        // 反射失败（ROM 无此方法）降级 Binder.getCallingUid()，跨进程广播可能落到 system_server，属已知局限。
        val callingUid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                java.lang.Class.forName("android.content.BroadcastReceiver")
                    .getMethod("getSendingUid").invoke(this) as Int
            }.getOrElse {
                @Suppress("DEPRECATION")
                android.os.Binder.getCallingUid()
            }
        } else {
            @Suppress("DEPRECATION")
            android.os.Binder.getCallingUid()
        }
        // API29+ 广播 PID 无意义，传 -1；低版本用 Binder.getCallingPid()。
        val callingPid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            -1
        } else {
            @Suppress("DEPRECATION")
            android.os.Binder.getCallingPid()
        }
        val caller = BridgeCallerResolver.resolveCallingPackage(context, callingUid, callingPid)
        val declared = BridgeContract.normalizePackage(
            intent.getStringExtra(BridgeContract.EXTRA_CALLBACK)
        )
        val topic = intent.getStringExtra(BridgeContract.EXTRA_TOPIC).orEmpty()
        val rounds = intent.getIntExtra(BridgeContract.EXTRA_ROUNDS, 2)
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (caller.isEmpty()) return@launch  // 不可信 caller：完全忽略，不回应
                if (!BridgeContract.isCallbackConsistent(declared, caller)) {
                    BridgeManager.reject(context, caller, "unauthorized callback")
                    return@launch
                }
                BridgeManager.submit(context, topic, rounds, caller, enforceTrust = false)
            } finally {
                pending.finish()
            }
        }
    }
}
