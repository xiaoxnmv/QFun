package me.yxp.qfun.hook.troop

import android.widget.FrameLayout
import com.tencent.mvi.base.route.MsgIntent
import com.tencent.qqnt.aio.activity.AIODelegate
import com.tencent.qqnt.kernel.nativeinterface.MsgRecord
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import me.yxp.qfun.annotation.HookCategory
import me.yxp.qfun.annotation.HookItemAnnotation
import me.yxp.qfun.common.ModuleScope
import me.yxp.qfun.conf.RememberLastReadConfig
import me.yxp.qfun.hook.api.AIOViewUpdateListener
import me.yxp.qfun.hook.base.BaseClickableHookItem
import me.yxp.qfun.hook.base.ConfigPresentation
import me.yxp.qfun.plugin.view.PluginViewLoader
import me.yxp.qfun.utils.hook.hookAfter
import me.yxp.qfun.utils.io.ObjectStore
import me.yxp.qfun.utils.qq.QQCurrentEnv
import me.yxp.qfun.utils.reflect.ClassUtils
import me.yxp.qfun.utils.reflect.findMethodOrNull
import java.io.File
import java.lang.reflect.Constructor
import java.lang.reflect.Method

@HookItemAnnotation(
    "记住上次查看位置",
    "记住群聊上次查看位置，进入聊天界面可自动跳转或点击跳转",
    HookCategory.GROUP
)
object RememberLastRead :
    BaseClickableHookItem<RememberLastReadConfig>(RememberLastReadConfig.serializer()),
    AIOViewUpdateListener {

    override val defaultConfig = RememberLastReadConfig()
    override val configPresentation: ConfigPresentation = ConfigPresentation.SHEET

    private const val VM_MESSENGER_CLASS = "com.tencent.mvi.base.route.VMMessenger"
    private const val NAVIGATE_EVENT_CLASS = "com.tencent.mobileqq.aio.event.MsgNavigationEvent\$NavigateBySeqEvent"
    private const val DEFAULT_MARKER_CLASS = "kotlin.jvm.internal.DefaultConstructorMarker"

    private var sendIntent: Method? = null
    private var cotr: Constructor<*>? = null
    private var navEventClass: Class<*>? = null
    private var hideMethod: Method? = null

    private val seqSerializer = MapSerializer(String.serializer(), Long.serializer())
    private var seqMap = mutableMapOf<String, Long>()

    private var messenger: Any? = null
    private var chip: RememberLastReadChip? = null

    private var pendingSeq: Long? = null

    private val seqKey get() = "${name}_seq"

    override fun onUpdate(
        frameLayout: FrameLayout,
        msgRecord: MsgRecord
    ) {
        if (msgRecord.chatType != 2 || isFromHistory()) return
        seqMap[msgRecord.peerUid] = msgRecord.msgSeq
    }

    override fun onInit(): Boolean {

        loadSeqMap()

        val vmMessenger = ClassUtils.loadClassOrNull(VM_MESSENGER_CLASS) ?: return false
        cotr = vmMessenger.constructors.singleOrNull {
            it.parameterCount == 2 && it.parameterTypes.contains(Boolean::class.javaPrimitiveType)
        } ?: vmMessenger.constructors.firstOrNull {
            it.parameterTypes.contains(Boolean::class.javaPrimitiveType) &&
                it.parameterTypes.none { t -> t.name == DEFAULT_MARKER_CLASS }
        } ?: return false
        sendIntent = vmMessenger.findMethodOrNull {
            returnType = void
            paramTypes(MsgIntent::class.java)
        } ?: return false
        navEventClass = ClassUtils.loadClassOrNull(NAVIGATE_EVENT_CLASS) ?: return false
        hideMethod = runCatching { AIODelegate::class.java.getDeclaredMethod("hide") }.getOrNull()

        return super.onInit()
    }

    override fun onHook() {
        val targetCtor = cotr ?: return
        targetCtor.hookAfter(this) { param ->
            val contact = PluginViewLoader.currentContact
            val seq = seqMap[contact.peerUid]
            if (contact.chatType != 2 || seq == null) return@hookAfter

            ObjectStore.save("data", seqKey, seqMap, seqSerializer)

            if (isFromHistory()) return@hookAfter

            messenger = param.thisObject

            if (config.manualJump) {
                pendingSeq = seq
                showChip(contact.peerUid)
            } else {
                navigate(param.thisObject, seq, 150L)
            }
        }

        hideMethod?.hookAfter(this) {
            dismissChip()
        }
    }

    private fun loadSeqMap() {
        val legacy = File("${QQCurrentEnv.currentDir}data", name)
        val old = ObjectStore.load(legacy, seqSerializer)
        if (old != null) {
            seqMap = old.toMutableMap()
            ObjectStore.save("data", seqKey, seqMap, seqSerializer)
            legacy.delete()
            return
        }
        ObjectStore.load("data", seqKey, seqSerializer)?.let { seqMap = it.toMutableMap() }
    }

    private fun navigate(target: Any, seq: Long, delay: Long) {
        val eventClass = navEventClass ?: return
        val sender = sendIntent ?: return
        val intent = createNavigateEvent(eventClass, seq) ?: return

        if (delay <= 0) {
            if (isFromHistory()) return
            runCatching { sender.invoke(target, intent) }
            return
        }

        ModuleScope.launchMainDelayed(delay) {
            if (isFromHistory()) return@launchMainDelayed
            runCatching { sender.invoke(target, intent) }
        }
    }

    private fun createNavigateEvent(eventClass: Class<*>, seq: Long): Any? {
        val ctors = eventClass.declaredConstructors
        val defaultCtors = ctors.filter { ctor ->
            val params = ctor.parameterTypes
            params.size >= 4 &&
                params[0] == String::class.java &&
                params.last().name == DEFAULT_MARKER_CLASS &&
                params[params.lastIndex - 1] == Int::class.javaPrimitiveType
        }
        defaultCtors.forEach { ctor ->
            runCatching {
                val args = buildDefaultCtorArgs(ctor.parameterTypes, seq)
                ctor.isAccessible = true
                return ctor.newInstance(*args)
            }
        }

        val primaryCtors = ctors.filter { ctor ->
            val params = ctor.parameterTypes
            params.size >= 2 &&
                params[0] == String::class.java &&
                params.any { it == Long::class.javaPrimitiveType || it == Long::class.javaObjectType } &&
                params.none { it.name == DEFAULT_MARKER_CLASS }
        }.sortedBy { it.parameterCount }
        primaryCtors.forEach { ctor ->
            runCatching {
                val args = buildPrimaryCtorArgs(ctor.parameterTypes, seq)
                ctor.isAccessible = true
                return ctor.newInstance(*args)
            }
        }

        return null
    }

    internal fun buildDefaultCtorArgs(paramTypes: Array<Class<*>>, seq: Long): Array<Any?> {
        val argCount = paramTypes.size - 2
        // 保持 9.3.25~9.3.70 已知 8 业务参数构造器的精确掩码 (228 = 4|32|64|128)
        if (argCount == 8 &&
            paramTypes[0] == String::class.java &&
            paramTypes[1] == Long::class.javaPrimitiveType &&
            paramTypes[2] == Long::class.javaPrimitiveType &&
            paramTypes[3] == Boolean::class.javaPrimitiveType &&
            paramTypes[5] == Boolean::class.javaPrimitiveType &&
            paramTypes[6] == Boolean::class.javaPrimitiveType
        ) {
            return arrayOf("", seq, 0L, false, null, false, false, null, 228, null)
        }

        val args = arrayOfNulls<Any?>(paramTypes.size)
        var usedSeq = false
        var mask = 0
        for (i in 0 until argCount) {
            val type = paramTypes[i]
            when {
                type == String::class.java -> {
                    args[i] = ""
                    if (i != 0) mask = mask or (1 shl i)
                }

                type == Long::class.javaPrimitiveType || type == Long::class.javaObjectType -> {
                    if (!usedSeq) {
                        args[i] = seq
                        usedSeq = true
                    } else {
                        args[i] = 0L
                        mask = mask or (1 shl i)
                    }
                }

                type == Boolean::class.javaPrimitiveType || type == Boolean::class.javaObjectType -> {
                    args[i] = false
                    mask = mask or (1 shl i)
                }

                type == Int::class.javaPrimitiveType || type == Int::class.javaObjectType -> {
                    args[i] = 0
                    mask = mask or (1 shl i)
                }

                type == Double::class.javaPrimitiveType || type == Double::class.javaObjectType -> {
                    args[i] = 0.0
                    mask = mask or (1 shl i)
                }

                type == Float::class.javaPrimitiveType || type == Float::class.javaObjectType -> {
                    args[i] = 0f
                    mask = mask or (1 shl i)
                }

                type == Short::class.javaPrimitiveType || type == Short::class.javaObjectType -> {
                    args[i] = 0.toShort()
                    mask = mask or (1 shl i)
                }

                type == Byte::class.javaPrimitiveType || type == Byte::class.javaObjectType -> {
                    args[i] = 0.toByte()
                    mask = mask or (1 shl i)
                }

                else -> {
                    args[i] = null
                    mask = mask or (1 shl i)
                }
            }
        }
        args[argCount] = mask
        args[argCount + 1] = null
        return args
    }

    internal fun buildPrimaryCtorArgs(paramTypes: Array<Class<*>>, seq: Long): Array<Any?> {
        val args = arrayOfNulls<Any?>(paramTypes.size)
        var usedSeq = false
        for (i in paramTypes.indices) {
            val type = paramTypes[i]
            args[i] = when {
                type == String::class.java -> ""
                type == Long::class.javaPrimitiveType || type == Long::class.javaObjectType -> {
                    if (!usedSeq) {
                        usedSeq = true
                        seq
                    } else 0L
                }
                type == Boolean::class.javaPrimitiveType || type == Boolean::class.javaObjectType -> false
                type == Int::class.javaPrimitiveType || type == Int::class.javaObjectType -> 0
                type == Double::class.javaPrimitiveType || type == Double::class.javaObjectType -> 0.0
                type == Float::class.javaPrimitiveType || type == Float::class.javaObjectType -> 0f
                type == Short::class.javaPrimitiveType || type == Short::class.javaObjectType -> 0.toShort()
                type == Byte::class.javaPrimitiveType || type == Byte::class.javaObjectType -> 0.toByte()
                else -> null
            }
        }
        return args
    }

    private fun showChip(peerUid: String, retry: Int = 0) {
        val activity = QQCurrentEnv.activity
        if (activity == null) {
            if (retry < 5) ModuleScope.launchMainDelayed(200) { showChip(peerUid, retry + 1) }
            return
        }
        dismissChip()
        chip = RememberLastReadChip(activity) { jumpToLast(peerUid) }.also { it.show() }
    }

    private fun jumpToLast(peerUid: String) {
        val target = messenger ?: return
        val seq = pendingSeq ?: seqMap[peerUid] ?: return
        navigate(target, seq, 0L)
    }

    private fun dismissChip() {
        chip?.dismiss()
        chip = null
    }

    private fun isFromHistory(): Boolean {
        val intent = QQCurrentEnv.activity?.intent ?: return false
        return intent.getStringExtra("preAct") == "NTChatHistoryActivity"
    }

}
