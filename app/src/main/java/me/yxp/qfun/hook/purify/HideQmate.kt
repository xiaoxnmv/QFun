package me.yxp.qfun.hook.purify

import me.yxp.qfun.annotation.HookCategory
import me.yxp.qfun.annotation.HookItemAnnotation
import me.yxp.qfun.hook.base.BaseSwitchHookItem
import me.yxp.qfun.utils.hook.doNothing
import me.yxp.qfun.utils.hook.returnConstant
import me.yxp.qfun.utils.qq.HostInfo
import me.yxp.qfun.utils.reflect.clazz
import me.yxp.qfun.utils.reflect.findMethodOrNull
import me.yxp.qfun.utils.reflect.findMethods
import java.lang.reflect.Method
import java.lang.reflect.Modifier

@HookItemAnnotation(
    "隐藏秋秋人",
    "屏蔽秋秋人（合养宠物）的聊天入口、浮动精灵与气泡",
    HookCategory.PURIFY
)
object HideQmate : BaseSwitchHookItem() {

    override val isNeedRestart: Boolean = true

    private const val API_IMPL = "com.tencent.mobileqq.qmate.api.impl.QmateApiImpl"
    private const val SERVICE_IMPL = "com.tencent.mobileqq.qmate.api.impl.QmateServiceImpl"
    private const val SWITCHER = "com.tencent.mobileqq.qmate.api.QmateSwitcher"
    private const val REPOSITORY = "com.tencent.ntcompose.business.qmate.home.repo.QmateRepository"

    private var isQmateEnable: Method? = null
    private var isQmateSwitchOn: Method? = null
    private var isServiceEnable: Method? = null
    private var isConversationEnable: Method? = null
    private var switcherSwitch: Method? = null
    private var getQmateInfo: Method? = null

    override fun onInit(): Boolean {

        if (!HostInfo.isQQ) return false

        val impl = API_IMPL.clazz
        isQmateEnable = impl?.findMethodOrNull {
            name = "isQmateEnable"
            returnType = boolean
        }
        isQmateSwitchOn = impl?.findMethodOrNull {
            name = "isQmateSwitchOn"
            returnType = boolean
            paramTypes(long)
        }

        val service = SERVICE_IMPL.clazz
        isServiceEnable = service?.findMethodOrNull {
            name = "isQmateEnable"
            returnType = boolean
        }
        isConversationEnable = service?.findMethodOrNull {
            name = "isQmateConversationEnable"
            returnType = boolean
        }

        switcherSwitch = SWITCHER.clazz?.findMethods {
            returnType = boolean
            paramCount = 0
        }?.let { candidates ->
            candidates.singleOrNull()
                ?: candidates.singleOrNull { Modifier.isStatic(it.modifiers) }
        }

        val function1 = "kotlin.jvm.functions.Function1".clazz
        getQmateInfo = function1?.let {
            REPOSITORY.clazz?.findMethodOrNull {
                returnType = void
                paramTypes(long, it, it)
            }
        }

        val hasAny = listOfNotNull(
            isQmateEnable,
            isQmateSwitchOn,
            isServiceEnable,
            isConversationEnable,
            switcherSwitch,
            getQmateInfo
        ).isNotEmpty()

        return hasAny && super.onInit()
    }

    override fun onHook() {
        isQmateEnable?.returnConstant(this, false)
        isQmateSwitchOn?.returnConstant(this, false)
        isServiceEnable?.returnConstant(this, false)
        isConversationEnable?.returnConstant(this, false)
        switcherSwitch?.returnConstant(this, false)
        getQmateInfo?.doNothing(this)
    }

}
