package me.yxp.qfun.hook.social

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.tencent.mobileqq.activity.SplashActivity
import com.tencent.qqnt.aio.activity.AIODelegate
import com.tencent.qqnt.kernel.nativeinterface.MsgConstant
import com.tencent.qqnt.kernel.nativeinterface.MsgElement
import com.tencent.qqnt.kernel.nativeinterface.MsgRecord
import com.tencent.qqnt.kernel.nativeinterface.RecentContactInfo
import com.tencent.qqnt.notification.NotificationFacade
import com.tencent.qqnt.ntrelation.friendsinfo.api.IFriendsInfoService
import com.tencent.relation.common.api.IRelationNTUinAndUidApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import me.yxp.qfun.annotation.HookCategory
import me.yxp.qfun.annotation.HookItemAnnotation
import me.yxp.qfun.common.ModuleScope
import me.yxp.qfun.conf.DndNotifyConfig
import me.yxp.qfun.hook.api.ReceiveMsgListener
import me.yxp.qfun.hook.base.BaseClickableHookItem
import me.yxp.qfun.hook.base.ConfigPresentation
import me.yxp.qfun.plugin.view.PluginViewLoader
import me.yxp.qfun.utils.hook.hookAfter
import me.yxp.qfun.utils.log.LogUtils
import me.yxp.qfun.utils.qq.HostInfo
import me.yxp.qfun.utils.qq.QQCurrentEnv
import me.yxp.qfun.utils.qq.TroopTool
import me.yxp.qfun.utils.qq.api
import me.yxp.qfun.utils.reflect.ClassUtils
import me.yxp.qfun.utils.reflect.findFieldOrNull
import me.yxp.qfun.utils.reflect.findMethodOrNull
import mqq.app.AppRuntime
import java.lang.reflect.Method
import java.lang.reflect.Proxy
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume
import kotlin.math.abs

/**
 * Match reason returned when a DND / muted message passes [DndNotifyRules].
 */
enum class NotifyMatchReason(val label: String) {
    FRIEND_WHITELIST("白名单好友"),
    GROUP_WHITELIST("白名单群聊"),
    GROUP_MEMBER_WHITELIST("群内指定成员"),
    AT_ME("有人 @ 我"),
    REPLY_ME("有人回复我"),
    GROUP_ANNOUNCEMENT("群公告")
}

/**
 * Pure Kotlin snapshot of an incoming message used by [DndNotifyRules] for unit-testable matching.
 */
data class IncomingMsgMeta(
    val chatType: Int,
    val peerUid: String,
    val peerUin: String,
    val senderUid: String,
    val senderUin: String,
    val selfUid: String,
    val selfUin: String,
    val sendType: Int,
    val msgId: Long,
    val msgSeq: Long,
    val msgTime: Long,
    val isAtMe: Boolean,
    val isReplyMe: Boolean,
    val isGroupAnnouncement: Boolean,
    val senderDisplayName: String,
    val peerDisplayName: String,
    val previewText: String
)

/**
 * Active foreground chat window snapshot used to suppress alerts when already viewing the same chat.
 */
data class ActiveChatSnapshot(
    val chatType: Int,
    val peerUid: String,
    val peerUin: String
)

/**
 * Pure Kotlin rule evaluation, UIN normalization, and active-window silence logic.
 */
object DndNotifyRules {

    const val CHAT_TYPE_C2C = 1
    const val CHAT_TYPE_GROUP = 2

    private val UIN_SPLIT_REGEX = Regex("[\\s,，;；]+")

    fun normalizeUinSet(raw: String): Set<String> =
        raw.split(UIN_SPLIT_REGEX)
            .map { token -> token.filter(Char::isDigit) }
            .filter { it.isNotEmpty() }
            .toSet()

    fun isSelfSent(msg: IncomingMsgMeta): Boolean {
        if (msg.sendType != 0) return true
        if (msg.selfUin.isNotEmpty() && msg.senderUin.isNotEmpty() && msg.senderUin == msg.selfUin) return true
        if (msg.selfUid.isNotEmpty() && msg.senderUid.isNotEmpty() && msg.senderUid == msg.selfUid) return true
        return false
    }

    fun match(msg: IncomingMsgMeta, config: DndNotifyConfig): NotifyMatchReason? {
        if (isSelfSent(msg)) return null
        return when (msg.chatType) {
            CHAT_TYPE_C2C -> {
                val peerKey = msg.peerUin
                if (config.enableFriendWhitelist && peerKey.isNotEmpty() && peerKey in config.friendWhitelistUins) {
                    NotifyMatchReason.FRIEND_WHITELIST
                } else {
                    null
                }
            }

            CHAT_TYPE_GROUP -> {
                val groupKey = msg.peerUin.ifEmpty { msg.peerUid }
                when {
                    config.enableGroupAnnouncement && msg.isGroupAnnouncement -> NotifyMatchReason.GROUP_ANNOUNCEMENT
                    config.enableAtMe && msg.isAtMe -> NotifyMatchReason.AT_ME
                    config.enableReplyMe && msg.isReplyMe -> NotifyMatchReason.REPLY_ME
                    config.enableGroupMemberWhitelist &&
                        msg.senderUin.isNotEmpty() &&
                        msg.senderUin in config.groupMemberWhitelistUins -> NotifyMatchReason.GROUP_MEMBER_WHITELIST
                    config.enableGroupWhitelist &&
                        groupKey.isNotEmpty() &&
                        groupKey in config.groupWhitelistUins -> NotifyMatchReason.GROUP_WHITELIST
                    else -> null
                }
            }

            else -> null
        }
    }

    fun shouldSilenceForActiveChat(
        msgChatType: Int,
        msgPeerUid: String,
        msgPeerUin: String,
        isScreenOn: Boolean,
        isKeyguardLocked: Boolean,
        hasResumedHostActivity: Boolean,
        activeChat: ActiveChatSnapshot?,
        silentInSameChat: Boolean
    ): Boolean {
        if (!silentInSameChat) return false
        if (!isScreenOn || isKeyguardLocked || !hasResumedHostActivity) return false
        if (activeChat == null || activeChat.chatType != msgChatType) return false
        val sameUid = msgPeerUid.isNotEmpty() && activeChat.peerUid.isNotEmpty() && msgPeerUid == activeChat.peerUid
        val sameUin = msgPeerUin.isNotEmpty() && activeChat.peerUin.isNotEmpty() && msgPeerUin == activeChat.peerUin
        return sameUid || sameUin
    }

    fun conversationKey(chatType: Int, peerUid: String, peerUin: String): String =
        "$chatType:${peerUin.ifEmpty { peerUid }}"

    fun notificationId(chatType: Int, peerUid: String, peerUin: String): Int {
        val hash = conversationKey(chatType, peerUid, peerUin).hashCode()
        val safe = if (hash == Int.MIN_VALUE) 0 else abs(hash)
        return 0x44000000 or (safe and 0x00FFFFFF)
    }

    fun isMutedGroupMaskName(maskName: String?): Boolean? = when (maskName) {
        null, "" -> null
        "NOTIFY", "UNSPECIFIED" -> false
        "RECEIVE", "ASSISTANT", "SHIELD" -> true
        else -> null
    }

    fun shouldAttemptBypass(globalDnd: Boolean, chatMuted: Boolean?): Boolean =
        globalDnd || chatMuted == true

    fun shouldRecordNativeNotify(shown: Boolean?): Boolean = shown == true

    /**
     * Matches Android NotificationManager interruption filters:
     * 0 = INTERRUPTION_FILTER_UNKNOWN, 1 = INTERRUPTION_FILTER_ALL,
     * 2/3/4 = PRIORITY / NONE / ALARMS (system DND active).
     */
    fun isSystemDndFilter(interruptionFilter: Int): Boolean =
        interruptionFilter != 0 && interruptionFilter != 1
}

/**
 * Runtime status snapshot rendered inside DndNotifyConfigPage.
 */
data class DndNotifyDiagnostics(
    val hookEnabled: Boolean,
    val notificationPermissionGranted: Boolean,
    val qqDndEnabled: Boolean,
    val systemDndEnabled: Boolean,
    val systemDndPolicyGranted: Boolean,
    val nativeGroupApiSupported: Boolean
)

/**
 * Thread-safe deduplication and per-conversation cooldown tracker.
 * Also tracks notifications recently emitted by QQ itself to avoid double banners.
 */
class DndNotifyCooldownTracker(
    private val nowMs: () -> Long = System::currentTimeMillis
) {
    private val lastAlertByConv = ConcurrentHashMap<String, Long>()
    private val seenMsgKeys = ConcurrentHashMap<String, Long>()
    private val nativeNotifiedKeys = ConcurrentHashMap<String, Long>()
    private val nativeNotifiedConv = ConcurrentHashMap<String, Long>()

    @Synchronized
    fun recordNativeNotification(chatType: Int, peerUin: String, msgSeq: Long) {
        val now = nowMs()
        pruneIfNeeded(now)
        if (peerUin.isNotEmpty()) {
            nativeNotifiedConv["$chatType:$peerUin"] = now
            if (msgSeq > 0L) {
                nativeNotifiedKeys["$chatType:$peerUin:$msgSeq"] = now
            }
        }
    }

    @Synchronized
    fun wasRecentlyNativeNotified(
        chatType: Int,
        peerUin: String,
        msgSeq: Long,
        windowMs: Long = NATIVE_DEDUP_WINDOW_MS
    ): Boolean {
        val now = nowMs()
        if (peerUin.isEmpty()) return false
        if (msgSeq > 0L) {
            val exactTs = nativeNotifiedKeys["$chatType:$peerUin:$msgSeq"]
            return exactTs != null && now - exactTs <= windowMs
        }
        val convTs = nativeNotifiedConv["$chatType:$peerUin"]
        return convTs != null && now - convTs <= windowMs
    }

    @Synchronized
    fun tryAcquireAlertSlot(
        chatType: Int,
        peerUid: String,
        peerUin: String,
        msgId: Long,
        msgSeq: Long,
        cooldownSeconds: Int
    ): Boolean {
        val now = nowMs()
        pruneIfNeeded(now)

        val msgKey = buildMsgKey(chatType, peerUid, peerUin, msgId, msgSeq)
        if (msgKey != null) {
            val prevMsgTs = seenMsgKeys[msgKey]
            if (prevMsgTs != null && now - prevMsgTs <= MSG_DEDUP_WINDOW_MS) {
                return false
            }
        }

        val convKey = DndNotifyRules.conversationKey(chatType, peerUid, peerUin)
        val cooldownMs = cooldownSeconds.coerceAtLeast(0) * 1000L
        if (cooldownMs > 0L) {
            val lastTs = lastAlertByConv[convKey]
            if (lastTs != null && now - lastTs < cooldownMs) {
                return false
            }
        }

        lastAlertByConv[convKey] = now
        if (msgKey != null) {
            seenMsgKeys[msgKey] = now
        }
        return true
    }

    private fun buildMsgKey(
        chatType: Int,
        peerUid: String,
        peerUin: String,
        msgId: Long,
        msgSeq: Long
    ): String? {
        val conv = DndNotifyRules.conversationKey(chatType, peerUid, peerUin)
        return when {
            msgId > 0L -> "$conv:id:$msgId"
            msgSeq > 0L -> "$conv:seq:$msgSeq"
            else -> null
        }
    }

    private fun pruneIfNeeded(now: Long) {
        if (seenMsgKeys.size > MAX_CACHE_ENTRIES) {
            seenMsgKeys.entries.removeIf { now - it.value > MSG_DEDUP_WINDOW_MS }
        }
        if (nativeNotifiedKeys.size > MAX_CACHE_ENTRIES) {
            nativeNotifiedKeys.entries.removeIf { now - it.value > MSG_DEDUP_WINDOW_MS }
        }
        if (nativeNotifiedConv.size > MAX_CACHE_ENTRIES) {
            nativeNotifiedConv.entries.removeIf { now - it.value > MSG_DEDUP_WINDOW_MS }
        }
        if (lastAlertByConv.size > MAX_CACHE_ENTRIES) {
            lastAlertByConv.entries.removeIf { now - it.value > MAX_CONV_RETENTION_MS }
        }
    }

    companion object {
        const val NATIVE_DEDUP_WINDOW_MS = 2_500L
        private const val MSG_DEDUP_WINDOW_MS = 60_000L
        private const val MAX_CONV_RETENTION_MS = 5 * 60_000L
        private const val MAX_CACHE_ENTRIES = 512
    }
}

/**
 * NT kernel switch IDs for QQ's native per-group "重要消息仍然通知" settings.
 * Verified across QQ 9.3.65 and QQ 9.5.5 via QGroupImportantMsgNotifyType.
 */
enum class ImportantNotifySubSwitch(
    val constantFieldName: String,
    val fallbackType: Int,
    val label: String
) {
    AT_ME("NOTIFY_TYPE_AT_ME", 1, "有人 @ 我"),
    REPLY_ME("NOTIFY_TYPE_REPLY_ME", 9, "有人回复我"),
    GROUP_NOTICE("NOTIFY_TYPE_GROUP_NOTICE", 3, "群公告");

    fun resolveNotifyType(): Int = runCatching {
        val typeClass = ClassUtils.loadClassOrNull(NativeGroupImportantNotify.TYPE_CLASS)
        val field = typeClass?.findFieldOrNull {
            name = constantFieldName
            isStatic = true
        }
        (field?.get(null) as? Int) ?: fallbackType
    }.getOrDefault(fallbackType)
}

/**
 * Snapshot of a group's native "重要消息仍然通知" switches.
 */
data class GroupImportantNotifyState(
    val groupUin: String,
    val switchStates: Map<Int, Boolean>,
    val switchMetadata: Map<Int, SwitchMetadata>
) {
    data class SwitchMetadata(
        val localListOrder: Int,
        val localSwitchName: String,
        val localUIShow: Boolean
    )

    fun isEnabled(subSwitch: ImportantNotifySubSwitch): Boolean? =
        switchStates[subSwitch.resolveNotifyType()]
}

/**
 * Summary of a batch write across multiple groups.
 */
data class BatchApplySummary(
    val total: Int,
    val succeeded: Int,
    val failures: List<Pair<String, String>>
)

/**
 * Dynamic reflection bridge to QQ NT kernel's un-obfuscated "重要消息仍然通知" APIs.
 * Contains zero obfuscated class, method, field names, or versionCode branches.
 * Verified identical across QQ 9.3.65 and QQ 9.5.5.
 */
object NativeGroupImportantNotify {

    internal const val TYPE_CLASS = "com.tencent.qqnt.kernel.nativeinterface.QGroupImportantMsgNotifyType"
    private const val SWITCH_CLASS = "com.tencent.qqnt.kernel.nativeinterface.QGroupImportantMsgNotifySwitch"
    private const val REQ_BODY_CLASS = "com.tencent.qqnt.kernel.nativeinterface.QGroupImportantMsgNotifyReqBody"
    private const val SET_CB_CLASS = "com.tencent.qqnt.kernel.nativeinterface.ISetGroupImportantMsgNotifySwitchCallback"
    private const val PAGE_REQ_CLASS = "com.tencent.qqnt.kernel.nativeinterface.QGroupConcernedSettingPageReq"
    private const val PAGE_CB_CLASS = "com.tencent.qqnt.kernel.nativeinterface.IGetGroupConcernedSettingPageInfoCallback"

    private const val OP_TIMEOUT_MS = 10_000L
    private const val BATCH_PACE_DELAY_MS = 80L

    fun isSupported(): Boolean {
        val service = QQCurrentEnv.kernelGroupService ?: return false
        val reqBodyCls = ClassUtils.loadClassOrNull(REQ_BODY_CLASS) ?: return false
        val cbCls = ClassUtils.loadClassOrNull(SET_CB_CLASS) ?: return false
        val switchCls = ClassUtils.loadClassOrNull(SWITCH_CLASS) ?: return false
        val setMethod = findSetMethod(service, reqBodyCls, cbCls)
        return setMethod != null && switchCls.declaredConstructors.isNotEmpty()
    }

    suspend fun readGroupSwitches(
        groupUin: String,
        forceFetch: Boolean = false
    ): Result<GroupImportantNotifyState> {
        val groupCode = groupUin.toLongOrNull()
            ?: return Result.failure(IllegalArgumentException("无效群号: $groupUin"))
        val service = QQCurrentEnv.kernelGroupService
            ?: return Result.failure(IllegalStateException("未获取到 IKernelGroupService（请先在 QQ 中打开页面）"))
        val reqCls = ClassUtils.loadClassOrNull(PAGE_REQ_CLASS)
            ?: return Result.failure(IllegalStateException("当前 QQ 缺少 QGroupConcernedSettingPageReq"))
        val cbCls = ClassUtils.loadClassOrNull(PAGE_CB_CLASS)
            ?: return Result.failure(IllegalStateException("当前 QQ 缺少 IGetGroupConcernedSettingPageInfoCallback"))
        val method = service.javaClass.findMethodOrNull {
            name = "getGroupConcernedSettingPageInfo"
            paramTypes(reqCls, cbCls)
        } ?: return Result.failure(IllegalStateException("当前 QQ 不支持 getGroupConcernedSettingPageInfo"))

        val req = runCatching {
            reqCls.getDeclaredConstructor().apply { isAccessible = true }.newInstance().apply {
                setFieldValue(this, "groupCode", groupCode)
                setFieldValue(this, "readCache", !forceFetch)
                setFieldValue(this, "forceFetch", forceFetch)
            }
        }.getOrElse { return Result.failure(it) }

        val result = withTimeoutOrNull(OP_TIMEOUT_MS) {
            suspendCancellableCoroutine<Result<GroupImportantNotifyState>> { cont ->
                val proxy = Proxy.newProxyInstance(
                    cbCls.classLoader,
                    arrayOf(cbCls)
                ) { _, cbMethod, args ->
                    if (cbMethod.name == "onResult" && args != null && args.size >= 3) {
                        val errCode = (args[0] as? Int) ?: -1
                        val errMsg = (args[1] as? String).orEmpty()
                        val rsp = args[2]
                        if (errCode != 0 || rsp == null) {
                            if (cont.isActive) {
                                cont.resume(Result.failure(IllegalStateException(errMsg.ifEmpty { "错误码 $errCode" })))
                            }
                        } else {
                            val parsed = parseSettingPageResponse(groupUin, rsp)
                            if (cont.isActive) cont.resume(parsed)
                        }
                    }
                    null
                }
                runCatching {
                    method.invoke(service, req, proxy)
                }.onFailure { err ->
                    if (cont.isActive) cont.resume(Result.failure(err))
                }
            }
        }
        return result ?: Result.failure(IllegalStateException("读取超时（$groupUin）"))
    }

    suspend fun applySwitchesToGroup(
        groupUin: String,
        desired: Map<ImportantNotifySubSwitch, Boolean>
    ): Result<Unit> {
        if (desired.isEmpty()) return Result.success(Unit)
        val groupCode = groupUin.toLongOrNull()
            ?: return Result.failure(IllegalArgumentException("无效群号: $groupUin"))
        val service = QQCurrentEnv.kernelGroupService
            ?: return Result.failure(IllegalStateException("未获取到 IKernelGroupService（请先在 QQ 中打开页面）"))
        val switchCls = ClassUtils.loadClassOrNull(SWITCH_CLASS)
            ?: return Result.failure(IllegalStateException("当前 QQ 缺少 QGroupImportantMsgNotifySwitch"))
        val reqBodyCls = ClassUtils.loadClassOrNull(REQ_BODY_CLASS)
            ?: return Result.failure(IllegalStateException("当前 QQ 缺少 QGroupImportantMsgNotifyReqBody"))
        val cbCls = ClassUtils.loadClassOrNull(SET_CB_CLASS)
            ?: return Result.failure(IllegalStateException("当前 QQ 缺少 ISetGroupImportantMsgNotifySwitchCallback"))
        val method = findSetMethod(service, reqBodyCls, cbCls)
            ?: return Result.failure(IllegalStateException("当前 QQ 不支持 setGroupImportantMsgNotifySwitch"))

        // Read current cached metadata best-effort so localListOrder/localSwitchName/localUIShow stay intact.
        val existingMeta = readGroupSwitches(groupUin, forceFetch = false).getOrNull()?.switchMetadata.orEmpty()

        val switchList = ArrayList<Any>()
        desired.forEach { (subSwitch, enabled) ->
            val notifyType = subSwitch.resolveNotifyType()
            val item = switchCls.getDeclaredConstructor().apply { isAccessible = true }.newInstance()
            setFieldValue(item, "notifyType", notifyType)
            setFieldValue(item, "uint32Switch", if (enabled) 1 else 0)
            existingMeta[notifyType]?.let { meta ->
                setFieldValue(item, "localListOrder", meta.localListOrder)
                setFieldValue(item, "localSwitchName", meta.localSwitchName)
                setFieldValue(item, "localUIShow", meta.localUIShow)
            }
            switchList.add(item)
        }

        val reqBody = reqBodyCls.getDeclaredConstructor().apply { isAccessible = true }.newInstance()
        setFieldValue(reqBody, "groupCode", groupCode)
        setFieldValue(reqBody, "notifySwitches", switchList)

        val result = withTimeoutOrNull(OP_TIMEOUT_MS) {
            suspendCancellableCoroutine<Result<Unit>> { cont ->
                val proxy = Proxy.newProxyInstance(
                    cbCls.classLoader,
                    arrayOf(cbCls)
                ) { _, cbMethod, args ->
                    if (cbMethod.name == "onResult" && args != null && args.size >= 2) {
                        val errCode = (args[0] as? Int) ?: -1
                        val errMsg = (args[1] as? String).orEmpty()
                        if (cont.isActive) {
                            if (errCode == 0) {
                                cont.resume(Result.success(Unit))
                            } else {
                                cont.resume(
                                    Result.failure(
                                        IllegalStateException(
                                            if (errMsg.isNotEmpty()) "$errMsg ($errCode)" else "错误码 $errCode"
                                        )
                                    )
                                )
                            }
                        }
                    }
                    null
                }
                runCatching {
                    method.invoke(service, reqBody, proxy)
                }.onFailure { err ->
                    if (cont.isActive) cont.resume(Result.failure(err))
                }
            }
        }
        return result ?: Result.failure(IllegalStateException("写入超时"))
    }

    suspend fun batchApply(
        groupUins: Collection<String>,
        desired: Map<ImportantNotifySubSwitch, Boolean>,
        onProgress: (done: Int, total: Int, groupUin: String) -> Unit = { _, _, _ -> }
    ): BatchApplySummary {
        val targets = groupUins.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        var succeeded = 0
        val failures = mutableListOf<Pair<String, String>>()
        targets.forEachIndexed { index, groupUin ->
            onProgress(index, targets.size, groupUin)
            val result = applySwitchesToGroup(groupUin, desired)
            if (result.isSuccess) {
                succeeded++
            } else {
                val msg = result.exceptionOrNull()?.message ?: "未知错误"
                failures.add(groupUin to msg)
            }
            if (index < targets.lastIndex) {
                delay(BATCH_PACE_DELAY_MS)
            }
        }
        onProgress(targets.size, targets.size, "")
        return BatchApplySummary(total = targets.size, succeeded = succeeded, failures = failures)
    }

    internal fun buildSwitchValue(enabled: Boolean): Int = if (enabled) 1 else 0

    private fun findSetMethod(service: Any, reqBodyCls: Class<*>, cbCls: Class<*>): Method? =
        service.javaClass.findMethodOrNull {
            name = "setGroupImportantMsgNotifySwitch"
            paramTypes(reqBodyCls, cbCls)
        }

    private fun parseSettingPageResponse(groupUin: String, rsp: Any): Result<GroupImportantNotifyState> {
        return runCatching {
            val switchRsp = getFieldValue(rsp, "switchRsp")
                ?: return Result.failure(IllegalStateException("响应缺少 switchRsp"))
            val switchErrCode = (getFieldValue(switchRsp, "errCode") as? Int) ?: 0
            val switchErrMsg = (getFieldValue(switchRsp, "errMsg") as? String).orEmpty()
            if (switchErrCode != 0) {
                return Result.failure(
                    IllegalStateException(
                        if (switchErrMsg.isNotEmpty()) "$switchErrMsg ($switchErrCode)" else "错误码 $switchErrCode"
                    )
                )
            }
            val switchInfo = getFieldValue(switchRsp, "switchInfo")
                ?: return Result.failure(IllegalStateException("响应缺少 switchInfo"))
            val list = (getFieldValue(switchInfo, "notifySwitches") as? List<*>).orEmpty()
            val states = linkedMapOf<Int, Boolean>()
            val metadata = linkedMapOf<Int, GroupImportantNotifyState.SwitchMetadata>()
            list.forEach { item ->
                if (item == null) return@forEach
                val type = (getFieldValue(item, "notifyType") as? Int) ?: return@forEach
                val rawSwitch = (getFieldValue(item, "uint32Switch") as? Int) ?: 0
                val order = (getFieldValue(item, "localListOrder") as? Int) ?: 0
                val switchName = (getFieldValue(item, "localSwitchName") as? String).orEmpty()
                val uiShow = (getFieldValue(item, "localUIShow") as? Boolean) ?: true
                // Verified in libkernel.so isGroupImportantMsgNotifySwitchOn: non-zero means enabled.
                states[type] = rawSwitch != 0
                metadata[type] = GroupImportantNotifyState.SwitchMetadata(order, switchName, uiShow)
            }
            GroupImportantNotifyState(
                groupUin = groupUin,
                switchStates = states,
                switchMetadata = metadata
            )
        }
    }

    private fun getFieldValue(target: Any, fieldName: String): Any? {
        val field = target.javaClass.findFieldOrNull { name = fieldName }
        return if (field != null) {
            field.isAccessible = true
            field.get(target)
        } else {
            val getterName = "get" + fieldName.replaceFirstChar { it.uppercaseChar() }
            target.javaClass.findMethodOrNull {
                name = getterName
                paramCount = 0
            }?.invoke(target)
        }
    }

    private fun setFieldValue(target: Any, fieldName: String, value: Any?) {
        val field = target.javaClass.findFieldOrNull { name = fieldName }
        if (field != null) {
            field.isAccessible = true
            field.set(target, value)
        }
    }
}

@HookItemAnnotation(
    "勿扰白名单与重要通知",
    "勿扰/免打扰下按规则强提醒，支持批量开关群「重要消息仍然通知」",
    HookCategory.MSG
)
object DndNotifyBypass :
    BaseClickableHookItem<DndNotifyConfig>(DndNotifyConfig.serializer()),
    ReceiveMsgListener {

    override val defaultConfig = DndNotifyConfig()
    override val configPresentation: ConfigPresentation = ConfigPresentation.PAGE

    private const val CHANNEL_BASE_ID = "qfun_dnd_bypass"
    private const val CHANNEL_BASE_NAME = "QFun 勿扰白名单提醒"
    private const val NATIVE_NOTIFY_GRACE_MS = 450L
    private const val FRIEND_MUTE_CACHE_TTL_MS = 5_000L

    private const val SETTING_QAGENT_API = "com.tencent.mobileqq.setting.api.ISettingQAgentApi"
    private const val SETTING_CLONE_UTIL = "com.tencent.mobileqq.msf.sdk.SettingCloneUtil"
    private const val NET_CONN_INFO_CENTER = "com.tencent.mobileqq.msf.core.NetConnInfoCenter"
    private const val MSG_NOTIFY_ITEM_CLASS = "com.tencent.qqnt.kernel.nativeinterface.MsgNotifyItem"
    private const val NOTIFICATION_COMMON_INFO_CLASS = "com.tencent.qqnt.kernel.nativeinterface.NotificationCommonInfo"
    private const val DND_SP_TAG = "no_disturb_mode"
    private const val DND_SP_KEY = "qqsetting_nodisturb_mode_key"

    private val cooldownTracker = DndNotifyCooldownTracker()

    @Volatile
    private var activeChat: ActiveChatSnapshot? = null

    @Volatile
    private var friendMuteCache: Map<String, Boolean> = emptyMap()

    @Volatile
    private var friendMuteCacheTimeMs: Long = 0L

    @Volatile
    private var cachedShownField: Pair<Class<*>, java.lang.reflect.Field>? = null

    private var nativeRecentNotifyMethod: Method? = null
    private var nativeMsgNotifyMethod: Method? = null
    private var aioShowMethod: Method? = null
    private var aioHideMethod: Method? = null

    override fun onInit(): Boolean {
        if (!HostInfo.isQQ && !HostInfo.isTIM) return false
        val commonInfoClass = ClassUtils.loadClassOrNull(NOTIFICATION_COMMON_INFO_CLASS)
        val msgNotifyItemClass = ClassUtils.loadClassOrNull(MSG_NOTIFY_ITEM_CLASS)
        nativeRecentNotifyMethod = findNativeRecentNotifyMethod(commonInfoClass)
        nativeMsgNotifyMethod = findNativeMsgNotifyMethod(msgNotifyItemClass)
        aioShowMethod = runCatching { AIODelegate::class.java.getDeclaredMethod("show") }.getOrNull()
        aioHideMethod = runCatching { AIODelegate::class.java.getDeclaredMethod("hide") }.getOrNull()
        LogUtils.d(
            "DndNotifyBypass: recentNotifyHook=${nativeRecentNotifyMethod != null}, " +
                "msgNotifyHook=${nativeMsgNotifyMethod != null}, " +
                "aioShow=${aioShowMethod != null}, aioHide=${aioHideMethod != null}"
        )
        return super.onInit()
    }

    override fun onHook() {
        nativeRecentNotifyMethod?.hookAfter(this) { param ->
            if (!DndNotifyRules.shouldRecordNativeNotify(readNativeNotifyShown(param.result))) return@hookAfter
            val info = param.args.getOrNull(2) as? RecentContactInfo ?: return@hookAfter
            val peerUin = info.peerUin.toString()
            val chatType = (readObjectField(info, "chatType") as? Int) ?: 0
            val msgSeq = (readObjectField(info, "msgSeq") as? Long) ?: 0L
            cooldownTracker.recordNativeNotification(chatType, peerUin, msgSeq)
        }

        nativeMsgNotifyMethod?.hookAfter(this) { param ->
            if (!DndNotifyRules.shouldRecordNativeNotify(readNativeNotifyShown(param.result))) return@hookAfter
            val item = param.args.getOrNull(2) ?: return@hookAfter
            val msgInfo = readObjectField(item, "msgInfo") ?: return@hookAfter
            val peerUin = (readObjectField(msgInfo, "peerUin") as? Long)?.toString().orEmpty()
            val chatType = (readObjectField(msgInfo, "chatType") as? Int) ?: 0
            val msgSeq = (readObjectField(msgInfo, "msgSeq") as? Long) ?: 0L
            cooldownTracker.recordNativeNotification(chatType, peerUin, msgSeq)
        }

        aioShowMethod?.hookAfter(this) { param ->
            val delegate = param.thisObject as? AIODelegate ?: return@hookAfter
            activeChat = parseContactString(delegate.aioContact.toString())
        }

        aioHideMethod?.hookAfter(this) {
            activeChat = null
        }
    }

    fun readDiagnostics(context: Context? = null): DndNotifyDiagnostics {
        val ctx = context ?: runCatching { HostInfo.hostContext }.getOrNull()
        val notifGranted = ctx?.let {
            runCatching { NotificationManagerCompat.from(it).areNotificationsEnabled() }.getOrDefault(false)
        } ?: false
        val nm = ctx?.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val sysDnd = nm?.let {
            runCatching { DndNotifyRules.isSystemDndFilter(it.currentInterruptionFilter) }.getOrDefault(false)
        } ?: false
        val sysPolicyGranted = nm?.let {
            runCatching { it.isNotificationPolicyAccessGranted }.getOrDefault(false)
        } ?: false
        return DndNotifyDiagnostics(
            hookEnabled = isEnable,
            notificationPermissionGranted = notifGranted,
            qqDndEnabled = isQqDndEnabled(),
            systemDndEnabled = sysDnd,
            systemDndPolicyGranted = sysPolicyGranted,
            nativeGroupApiSupported = runCatching { NativeGroupImportantNotify.isSupported() }.getOrDefault(false)
        )
    }

    override fun onReceive(msgRecord: MsgRecord) {
        if (!isEnable) return
        val meta = extractMeta(msgRecord) ?: return
        val matchReason = DndNotifyRules.match(meta, config) ?: return

        val qqDnd = isQqDndEnabled()
        val systemDnd = isSystemDndEnabled()
        val globalDnd = qqDnd || systemDnd
        val chatMuted = isChatMuted(meta.chatType, meta.peerUid, meta.peerUin)
        if (!DndNotifyRules.shouldAttemptBypass(globalDnd, chatMuted)) {
            LogUtils.d(
                "DndNotifyBypass: skip(not dnd/muted) chat=${meta.chatType}:${meta.peerUin} " +
                    "qqDnd=$qqDnd sysDnd=$systemDnd chatMuted=$chatMuted reason=${matchReason.name}"
            )
            return
        }

        if (shouldSilenceNow(meta)) {
            LogUtils.d(
                "DndNotifyBypass: skip(active chat) chat=${meta.chatType}:${meta.peerUin} reason=${matchReason.name}"
            )
            return
        }

        ModuleScope.launchIO("DndNotifyBypass") {
            delay(NATIVE_NOTIFY_GRACE_MS)
            if (!isEnable) return@launchIO
            if (cooldownTracker.wasRecentlyNativeNotified(meta.chatType, meta.peerUin, meta.msgSeq) ||
                cooldownTracker.wasRecentlyNativeNotified(0, meta.peerUin, meta.msgSeq)
            ) {
                LogUtils.d(
                    "DndNotifyBypass: skip(native notified) chat=${meta.chatType}:${meta.peerUin} seq=${meta.msgSeq}"
                )
                return@launchIO
            }
            if (shouldSilenceNow(meta)) {
                LogUtils.d(
                    "DndNotifyBypass: skip(active chat after grace) chat=${meta.chatType}:${meta.peerUin}"
                )
                return@launchIO
            }
            val slotAcquired = cooldownTracker.tryAcquireAlertSlot(
                chatType = meta.chatType,
                peerUid = meta.peerUid,
                peerUin = meta.peerUin,
                msgId = meta.msgId,
                msgSeq = meta.msgSeq,
                cooldownSeconds = config.cooldownSeconds
            )
            if (!slotAcquired) {
                LogUtils.d(
                    "DndNotifyBypass: skip(cooldown/dedup) chat=${meta.chatType}:${meta.peerUin} seq=${meta.msgSeq}"
                )
                return@launchIO
            }
            postHighPriorityNotification(meta, matchReason)
        }
    }

    private fun shouldSilenceNow(meta: IncomingMsgMeta): Boolean {
        val context = runCatching { HostInfo.hostContext }.getOrNull() ?: return false
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val isScreenOn = powerManager?.isInteractive ?: true
        val isLocked = keyguardManager?.isKeyguardLocked ?: false
        val hasResumedActivity = QQCurrentEnv.activity != null
        val snapshot = activeChat ?: PluginViewLoader.visibleGroup?.let {
            ActiveChatSnapshot(MsgConstant.KCHATTYPEGROUP, it, it)
        }
        return DndNotifyRules.shouldSilenceForActiveChat(
            msgChatType = meta.chatType,
            msgPeerUid = meta.peerUid,
            msgPeerUin = meta.peerUin,
            isScreenOn = isScreenOn,
            isKeyguardLocked = isLocked,
            hasResumedHostActivity = hasResumedActivity,
            activeChat = snapshot,
            silentInSameChat = config.silentInSameChat
        )
    }

    private fun postHighPriorityNotification(meta: IncomingMsgMeta, reason: NotifyMatchReason) {
        runCatching {
            val context = HostInfo.hostContext
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
                LogUtils.d("DndNotifyBypass: skip(POST_NOTIFICATIONS disabled) chat=${meta.chatType}:${meta.peerUin}")
                return
            }

            val channelId = ensureChannel(manager, config.enableSound, config.enableVibrate)
            val title = when (meta.chatType) {
                MsgConstant.KCHATTYPEGROUP -> meta.peerDisplayName.ifEmpty { "群聊 ${meta.peerUin}" }
                else -> meta.senderDisplayName.ifEmpty { meta.peerDisplayName.ifEmpty { meta.peerUin } }
            }
            val content = when {
                reason == NotifyMatchReason.GROUP_ANNOUNCEMENT -> "[群公告] ${meta.previewText.ifEmpty { "发布了新群公告" }}"
                meta.chatType == MsgConstant.KCHATTYPEGROUP && meta.senderDisplayName.isNotEmpty() ->
                    "${meta.senderDisplayName}: ${meta.previewText}"
                else -> meta.previewText
            }
            val launchIntent = buildChatIntent(context, meta, title)
            val notifyId = DndNotifyRules.notificationId(meta.chatType, meta.peerUid, meta.peerUin)
            val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val pendingIntent = PendingIntent.getActivity(context, notifyId, launchIntent, piFlags)

            val smallIcon = context.applicationInfo.icon.takeIf { it != 0 }
                ?: android.R.drawable.sym_def_app_icon

            val builder = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(smallIcon)
                .setContentTitle(title)
                .setContentText(content)
                .setStyle(NotificationCompat.BigTextStyle().bigText(content))
                .setSubText(reason.label)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOnlyAlertOnce(false)
                .setAutoCancel(true)
                .setWhen(System.currentTimeMillis())
                .setContentIntent(pendingIntent)

            if (config.enableSound) {
                builder.setDefaults(
                    if (config.enableVibrate) {
                        NotificationCompat.DEFAULT_SOUND or NotificationCompat.DEFAULT_VIBRATE
                    } else {
                        NotificationCompat.DEFAULT_SOUND
                    }
                )
            } else if (config.enableVibrate) {
                builder.setDefaults(NotificationCompat.DEFAULT_VIBRATE)
                builder.setSound(null)
            } else {
                builder.setSilent(true)
            }

            manager.notify(notifyId, builder.build())
            LogUtils.d(
                "DndNotifyBypass: posted id=$notifyId ch=$channelId chat=${meta.chatType}:${meta.peerUin} " +
                    "seq=${meta.msgSeq} reason=${reason.name}"
            )
        }.onFailure { err ->
            LogUtils.e(this, err)
        }
    }

    private fun ensureChannel(
        manager: NotificationManager,
        sound: Boolean,
        vibrate: Boolean
    ): String {
        val suffix = buildString {
            append(if (sound) "s" else "n")
            append(if (vibrate) "v" else "n")
        }
        val channelId = "${CHANNEL_BASE_ID}_$suffix"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager.getNotificationChannel(channelId) == null) {
            val labelSuffix = when {
                sound && vibrate -> "（响铃与震动）"
                sound -> "（仅响铃）"
                vibrate -> "（仅震动）"
                else -> "（静默横幅）"
            }
            val channel = NotificationChannel(
                channelId,
                "$CHANNEL_BASE_NAME$labelSuffix",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "QFun 在 QQ 勿扰或免打扰模式下放行的指定重要消息通知"
                enableVibration(vibrate)
                enableLights(true)
                setShowBadge(true)
                setBypassDnd(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                if (!sound) {
                    setSound(null, null)
                }
            }
            manager.createNotificationChannel(channel)
        }
        return channelId
    }

    private fun buildChatIntent(context: Context, meta: IncomingMsgMeta, title: String): Intent {
        return Intent(context, SplashActivity::class.java).apply {
            putExtra("key_peerId", meta.peerUid)
            putExtra("key_peerUin", meta.peerUin.toLongOrNull() ?: 0L)
            putExtra("key_chat_type", meta.chatType)
            putExtra("entrance", 6)
            putExtra("key_notification_click_action", true)
            putExtra("key_chat_name", title)
            putExtra("key_msg_id", meta.msgId)
            putExtra("key_msg_seq", meta.msgSeq)
            putExtra("key_msg_time", meta.msgTime)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        }
    }

    private fun extractMeta(msg: MsgRecord): IncomingMsgMeta? {
        val chatType = msg.chatType
        if (chatType != MsgConstant.KCHATTYPEC2C && chatType != MsgConstant.KCHATTYPEGROUP) return null

        val peerUid = msg.peerUid.orEmpty()
        val peerUin = when {
            msg.peerUin > 0L -> msg.peerUin.toString()
            chatType == MsgConstant.KCHATTYPEGROUP -> peerUid
            else -> runCatching { api<IRelationNTUinAndUidApi>().getUinFromUid(peerUid) }.getOrDefault("")
        }
        val senderUid = msg.senderUid.orEmpty()
        val senderUin = when {
            msg.senderUin > 0L -> msg.senderUin.toString()
            senderUid.isNotEmpty() -> runCatching { api<IRelationNTUinAndUidApi>().getUinFromUid(senderUid) }.getOrDefault("")
            else -> ""
        }
        val selfUin = runCatching { QQCurrentEnv.currentUin }.getOrDefault("")
        val selfUid = runCatching {
            if (selfUin.isNotEmpty()) api<IRelationNTUinAndUidApi>().getUidFromUin(selfUin).orEmpty() else ""
        }.getOrDefault("")

        val elements = msg.elements.orEmpty()
        val isAtMe = detectAtMe(msg, elements, selfUin, selfUid)
        val isReplyMe = detectReplyMe(elements, selfUin, selfUid)
        val isAnnouncement = detectGroupAnnouncement(elements)

        val senderName = msg.sendRemarkName.orEmpty()
            .ifEmpty { msg.sendMemberName.orEmpty() }
            .ifEmpty { msg.sendNickName.orEmpty() }
            .ifEmpty { senderUin }
        val peerName = msg.peerName.orEmpty()
        val preview = buildPreviewText(elements, isAnnouncement)

        return IncomingMsgMeta(
            chatType = chatType,
            peerUid = peerUid,
            peerUin = peerUin,
            senderUid = senderUid,
            senderUin = senderUin,
            selfUid = selfUid,
            selfUin = selfUin,
            sendType = msg.sendType,
            msgId = msg.msgId,
            msgSeq = msg.msgSeq,
            msgTime = msg.msgTime,
            isAtMe = isAtMe,
            isReplyMe = isReplyMe,
            isGroupAnnouncement = isAnnouncement,
            senderDisplayName = senderName,
            peerDisplayName = peerName,
            previewText = preview
        )
    }

    private fun detectAtMe(
        msg: MsgRecord,
        elements: List<MsgElement>,
        selfUin: String,
        selfUid: String
    ): Boolean {
        if ((msg.atType and MsgConstant.ATTYPEME) != 0) return true
        return elements.any { elem ->
            val text = elem.textElement ?: return@any false
            when (text.atType) {
                MsgConstant.ATTYPEME -> true
                MsgConstant.ATTYPEONE -> {
                    (selfUin.isNotEmpty() && text.atUid.toString() == selfUin) ||
                        (selfUid.isNotEmpty() && text.atNtUid == selfUid)
                }
                else -> false
            }
        }
    }

    private fun detectReplyMe(
        elements: List<MsgElement>,
        selfUin: String,
        selfUid: String
    ): Boolean {
        return elements.any { elem ->
            val reply = elem.replyElement ?: return@any false
            val matchesUin = selfUin.isNotEmpty() && reply.senderUid?.toString() == selfUin
            val matchesUid = selfUid.isNotEmpty() && reply.senderUidStr == selfUid
            matchesUin || matchesUid
        }
    }

    private fun detectGroupAnnouncement(elements: List<MsgElement>): Boolean {
        return elements.any { elem ->
            val gray = elem.grayTipElement
            if (gray != null &&
                (gray.proclamationElement != null ||
                    gray.subElementType == MsgConstant.GRAYTIPELEMENTSUBTYPEPROCLAMATION)
            ) {
                return@any true
            }
            val ark = elem.arkElement
            if (ark != null) {
                val sub = ark.subElementType
                if (sub == MsgConstant.KMSGSUBTYPEARKGROUPANNOUNCE ||
                    sub == MsgConstant.KMSGSUBTYPEARKGROUPANNOUNCECONFIRMREQUIRED
                ) {
                    return@any true
                }
                if (ark.bytesData.orEmpty().contains("com.tencent.mannounce")) {
                    return@any true
                }
            }
            false
        }
    }

    private fun buildPreviewText(elements: List<MsgElement>, isAnnouncement: Boolean): String {
        if (elements.isEmpty()) return if (isAnnouncement) "群公告更新" else "[消息]"
        val sb = StringBuilder()
        elements.forEach { elem ->
            when {
                elem.textElement != null -> sb.append(elem.textElement.content.orEmpty())
                elem.picElement != null -> sb.append("[图片]")
                elem.pttElement != null -> sb.append("[语音]")
                elem.videoElement != null -> sb.append("[视频]")
                elem.fileElement != null -> sb.append("[文件]")
                elem.faceElement != null || elem.marketFaceElement != null -> sb.append("[表情]")
                elem.multiForwardMsgElement != null -> sb.append("[聊天记录]")
                elem.walletElement != null -> sb.append("[红包]")
                elem.arkElement != null -> sb.append(if (isAnnouncement) "群公告更新" else "[卡片消息]")
                elem.grayTipElement != null && isAnnouncement -> sb.append("群公告更新")
            }
        }
        val text = sb.toString().replace('\n', ' ').trim()
        return if (text.isEmpty()) "[新消息]" else text.take(120)
    }

    private fun findNativeRecentNotifyMethod(commonInfoClass: Class<*>?): Method? {
        if (commonInfoClass == null) return null
        return NotificationFacade::class.java.declaredMethods.firstOrNull { method ->
            java.lang.reflect.Modifier.isStatic(method.modifiers) &&
                method.parameterCount >= 5 &&
                method.parameterTypes[0] == NotificationFacade::class.java &&
                method.parameterTypes[1] == AppRuntime::class.java &&
                method.parameterTypes[2] == RecentContactInfo::class.java &&
                method.parameterTypes[3] == commonInfoClass &&
                method.parameterTypes[4] == Boolean::class.javaPrimitiveType
        }?.apply { isAccessible = true }
    }

    private fun findNativeMsgNotifyMethod(msgNotifyItemClass: Class<*>?): Method? {
        if (msgNotifyItemClass == null) return null
        return NotificationFacade::class.java.declaredMethods.firstOrNull { method ->
            java.lang.reflect.Modifier.isStatic(method.modifiers) &&
                method.parameterCount >= 4 &&
                method.parameterTypes[0] == NotificationFacade::class.java &&
                method.parameterTypes[1] == AppRuntime::class.java &&
                method.parameterTypes[2] == msgNotifyItemClass &&
                method.parameterTypes[3] == Boolean::class.javaPrimitiveType
        }?.apply { isAccessible = true }
    }

    private fun readNativeNotifyShown(result: Any?): Boolean? {
        if (result == null) return null
        val cls = result.javaClass
        val cached = cachedShownField
        val field = if (cached != null && cached.first === cls) {
            cached.second
        } else {
            val found = cls.declaredFields.singleOrNull {
                !java.lang.reflect.Modifier.isStatic(it.modifiers) &&
                    it.type == Boolean::class.javaPrimitiveType
            }?.apply { isAccessible = true } ?: return null
            cachedShownField = cls to found
            found
        }
        return runCatching { field.getBoolean(result) }.getOrNull()
    }

    private fun readObjectField(target: Any, fieldName: String): Any? {
        val field = target.javaClass.findFieldOrNull { name = fieldName } ?: return null
        field.isAccessible = true
        return runCatching { field.get(target) }.getOrNull()
    }

    private fun isSystemDndEnabled(): Boolean = runCatching {
        val nm = HostInfo.hostContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return@runCatching false
        DndNotifyRules.isSystemDndFilter(nm.currentInterruptionFilter)
    }.getOrDefault(false)

    private fun isQqDndEnabled(): Boolean {
        // Primary: un-obfuscated QRoute ISettingQAgentApi (verified in 9.3.65 & 9.5.5)
        val fromQAgent = runCatching {
            val apiClass = ClassUtils.loadClassOrNull(SETTING_QAGENT_API) ?: return@runCatching null
            val qRouteClass = ClassUtils.loadClassOrNull("com.tencent.mobileqq.qroute.QRoute")
                ?: return@runCatching null
            val qRouteApi = qRouteClass.findMethodOrNull {
                name = "api"
                paramTypes(Class::class.java)
                isStatic = true
            }?.invoke(null, apiClass) ?: return@runCatching null
            apiClass.findMethodOrNull {
                name = "isDndEnabled"
                paramCount = 0
            }?.invoke(qRouteApi) as? Boolean
        }.getOrNull()
        if (fromQAgent != null) return fromQAgent

        // Fallback: SettingCloneUtil keys verified identical in 9.3.65 & 9.5.5
        return runCatching {
            val utilClass = ClassUtils.loadClassOrNull(SETTING_CLONE_UTIL) ?: return@runCatching false
            val readMethod = utilClass.findMethodOrNull {
                name = "readValueForInt"
                paramTypes(Context::class.java, String::class.java, String::class.java, String::class.java, Int::class.javaPrimitiveType)
                isStatic = true
            } ?: return@runCatching false
            val expireAt = (readMethod.invoke(null, HostInfo.hostContext, null, DND_SP_TAG, DND_SP_KEY, 0) as? Int) ?: 0
            if (expireAt <= 0) return@runCatching false
            val serverSec = runCatching {
                val center = ClassUtils.loadClassOrNull(NET_CONN_INFO_CENTER)
                val sec = center?.findMethodOrNull {
                    name = "getServerTime"
                    paramCount = 0
                    isStatic = true
                }?.invoke(null) as? Long
                sec?.toInt()
            }.getOrNull() ?: (System.currentTimeMillis() / 1000L).toInt()
            serverSec <= expireAt
        }.getOrDefault(false)
    }

    private fun isChatMuted(chatType: Int, peerUid: String, peerUin: String): Boolean? {
        return when (chatType) {
            MsgConstant.KCHATTYPEGROUP -> isGroupMuted(peerUin.ifEmpty { peerUid })
            MsgConstant.KCHATTYPEC2C -> isFriendMuted(peerUid, peerUin)
            else -> null
        }
    }

    private fun isGroupMuted(groupUin: String): Boolean? {
        if (groupUin.isEmpty()) return null
        return runCatching {
            val info = TroopTool.getGroupInfo(groupUin)
            val maskField = info.javaClass.findFieldOrNull { name = "troopmask" }
            val maskValue = maskField?.let {
                it.isAccessible = true
                it.get(info)
            }
            val maskName = (maskValue as? Enum<*>)?.name
            DndNotifyRules.isMutedGroupMaskName(maskName)
        }.getOrNull()
    }

    private fun isFriendMuted(friendUid: String, friendUin: String): Boolean? {
        val now = System.currentTimeMillis()
        if (now - friendMuteCacheTimeMs > FRIEND_MUTE_CACHE_TTL_MS || friendMuteCache.isEmpty()) {
            refreshFriendMuteCache(now)
        }
        val cache = friendMuteCache
        return (if (friendUid.isNotEmpty()) cache[friendUid] else null)
            ?: (if (friendUin.isNotEmpty()) cache[friendUin] else null)
    }

    private fun refreshFriendMuteCache(nowMs: Long) {
        try {
            val next = HashMap<String, Boolean>()
            api<IFriendsInfoService>().getAllFriend("").forEach { bean ->
                if (bean == null) return@forEach
                val disturb = readFriendDisturb(bean) ?: return@forEach
                readFriendStringField(bean, "uid")?.takeIf { it.isNotEmpty() }?.let { next[it] = disturb }
                readFriendStringField(bean, "uin")?.takeIf { it.isNotEmpty() }?.let { next[it] = disturb }
            }
            friendMuteCache = next
            friendMuteCacheTimeMs = nowMs
        } catch (_: Throwable) {
        }
    }

    private fun readFriendDisturb(bean: Any): Boolean? {
        val method = bean.javaClass.findMethodOrNull {
            name = "isMsgDisturb"
            paramCount = 0
        }
        if (method != null) {
            return method.invoke(bean) as? Boolean
        }
        val field = bean.javaClass.findFieldOrNull { name = "isMsgDisturb" } ?: return null
        field.isAccessible = true
        return field.get(bean) as? Boolean
    }

    private fun readFriendStringField(bean: Any, fieldName: String): String? {
        val field = bean.javaClass.findFieldOrNull { name = fieldName }
        if (field != null) {
            field.isAccessible = true
            return field.get(bean) as? String
        }
        val getter = "get" + fieldName.replaceFirstChar { it.uppercaseChar() }
        return bean.javaClass.findMethodOrNull {
            name = getter
            paramCount = 0
        }?.invoke(bean) as? String
    }

    private fun parseContactString(input: String): ActiveChatSnapshot? {
        val pairs = Regex("""(\w+)=([^,)]*)""").findAll(input).associate {
            it.groupValues[1] to it.groupValues[2].trim('\'')
        }
        val chatType = pairs["chatType"]?.toIntOrNull() ?: return null
        val peerUid = pairs["peerUid"].orEmpty()
        val peerUin = if (chatType == MsgConstant.KCHATTYPEGROUP) {
            peerUid
        } else {
            runCatching { api<IRelationNTUinAndUidApi>().getUinFromUid(peerUid) }.getOrDefault("")
        }
        return ActiveChatSnapshot(chatType, peerUid, peerUin)
    }
}
