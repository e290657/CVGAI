package com.cvgai.app.core.bridge

import android.content.Context
import android.content.pm.PackageManager

/** 调用方身份解析：只接受 Manifest 唯一权限的持有者，并从 callingUid 反查真实包名。 */
object BridgeCallerResolver {

    /**
     * @param callingUid 发送方 UID；API29+ 取 BroadcastReceiver.getSendingUid()，低版本降级 Binder.getCallingUid()。<=0 表示不可用。
     * @param callingPid 与 UID 配套的 PID；API29+ 广播场景无效传 -1，只按 UID 校验；低版本用 Binder.getCallingPid()。
     * @return 真实调用方包名；无权限或 UID 无法解析时返回空串。
     */
    fun resolveCallingPackage(context: Context, callingUid: Int, callingPid: Int): String {
        val uid = callingUid.takeIf { it > 0 } ?: return ""
        val packages = context.packageManager.getPackagesForUid(uid).orEmpty()
        val caller = packages.firstOrNull { BridgeContract.isTrustedCaller(context, it) }.orEmpty()
        if (caller.isEmpty()) return ""

        // PID 由调用方传入，与 UID 配套；广播场景 PID=-1 无意义，签名级权限已由 Manifest receiver/activity 强制。
        if (callingPid > 0) {
            val granted = context.checkPermission(
                BridgeContract.BRIDGE_PERMISSION,
                callingPid,
                callingUid
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return ""
        }
        return caller
    }
}
