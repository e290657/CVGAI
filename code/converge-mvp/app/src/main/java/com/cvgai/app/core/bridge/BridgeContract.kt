package com.cvgai.app.core.bridge

import android.content.Context
import android.content.pm.PackageManager

/** M7 Converge Bridge 协议常量：外部程序提交任务、取回结果。 */
object BridgeContract {
    const val ACTION_SUBMIT = "com.cvgai.app.BRIDGE_SUBMIT"
    const val ACTION_RESULT = "com.cvgai.app.BRIDGE_RESULT"

    const val EXTRA_TOPIC = "com.cvgai.app.extra.TOPIC"
    const val EXTRA_ROUNDS = "com.cvgai.app.extra.ROUNDS"
    const val EXTRA_CALLBACK = "com.cvgai.app.extra.CALLBACK"
    const val EXTRA_REQUEST_ID = "com.cvgai.app.extra.REQUEST_ID"
    const val EXTRA_REPORT_COUNT = "com.cvgai.app.extra.REPORT_COUNT"
    const val EXTRA_SUMMARY = "com.cvgai.app.extra.SUMMARY"
    const val EXTRA_ERROR = "com.cvgai.app.extra.ERROR"
    const val EXTRA_OK = "com.cvgai.app.extra.OK"

    const val DEEP_LINK_SCHEME = "cvgai"
    const val DEEP_LINK_HOST = "bridge"

    /** 唯一权限名：随机后缀防权限抢占；广播与 DeepLink 入口共用。 */
    const val BRIDGE_PERMISSION = "com.cvgai.app.permission.BRIDGE_a1b2c3d4e5f60718"
    /** 测试结果广播 receiver 的权限限制仅用于确保只有可信 app 可接收；仪器测试 APK 与目标 APK 同签名。 */

    /** 可信来源绑定：只确认包名可解析；身份由 callingActivity / callingUid 保证，不查签名。 */
    fun isTrustedCaller(context: Context, packageName: String): Boolean {
        val name = packageName.trim()
        if (name.isEmpty()) return false
        return try {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(name, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    /** 明文 callback 只作接收声明；空表示沿用真实调用方，非空必须与真实调用方一致。 */
    fun isCallbackConsistent(callback: String?, trustedCaller: String): Boolean {
        val declared = callback?.trim().orEmpty()
        return declared.isEmpty() || declared == trustedCaller.trim()
    }

    /** DeepLink caller 只从 callingActivity 取；URI/Extra 的 callback 不参与身份判定。 */
    fun resolveDeepLinkCaller(callingActivityPackage: String?): String =
        callingActivityPackage?.trim().orEmpty()

    fun normalizePackage(value: String?): String = value?.trim().orEmpty()
}

