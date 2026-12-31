package me.yxp.qfun.hook.purify

import com.tencent.qqnt.aio.menu.ui.QQCustomMenuExpandableLayout
import me.yxp.qfun.annotation.HookCategory
import me.yxp.qfun.annotation.HookItemAnnotation
import me.yxp.qfun.conf.MenuConfig
import me.yxp.qfun.hook.base.BaseClickableHookItem
import me.yxp.qfun.hook.base.ConfigPresentation
import me.yxp.qfun.utils.hook.hookBefore
import me.yxp.qfun.utils.reflect.clazz
import me.yxp.qfun.utils.reflect.findFieldOrNull
import me.yxp.qfun.utils.reflect.findMethod
import me.yxp.qfun.utils.reflect.findMethods
import me.yxp.qfun.utils.reflect.getObjectByTypeOrNull
import java.lang.reflect.Method

@HookItemAnnotation(
    "长按菜单精简",
    "按名称或标识隐藏长按消息菜单中的按钮，多个名称用英文逗号隔开，本模块添加的功能不会被隐藏",
    HookCategory.PURIFY
)
object MessageMenuCustom : BaseClickableHookItem<MenuConfig>(MenuConfig.serializer()) {

    override val defaultConfig = MenuConfig()
    override val configPresentation: ConfigPresentation = ConfigPresentation.PAGE

    private const val MODULE_PREFIX = "[QFun]"
    private const val MENU_ITEM_BASE = "com.tencent.qqnt.aio.menu.ui.e"

    private val keyPattern = Regex("^[A-Za-z][A-Za-z0-9_]*MenuItem$")

    private lateinit var setMenu: Method
    private var keyGetters: List<Method> = emptyList()

    override fun onInit(): Boolean {
        setMenu = QQCustomMenuExpandableLayout::class.java.findMethod {
            name = "setMenu"
        }

        keyGetters = MENU_ITEM_BASE.clazz
            ?.findMethods {
                returnType = string
                paramCount = 0
            }
            .orEmpty()

        return super.onInit()
    }

    override fun onHook() {
        setMenu.hookBefore(this) { param ->
            val keywords = config.hiddenNames
                .split(',')
                .map(String::trim)
                .filter(String::isNotEmpty)
            val hiddenKeys = config.hiddenKeys

            if (keywords.isEmpty() && hiddenKeys.isEmpty()) return@hookBefore

            val items = param.args[0]?.let(::hostItems) ?: return@hookBefore

            items.removeAll { item ->
                if (isModuleItem(item)) return@removeAll false

                val texts = textsOf(item)
                val matchedByName = keywords.isNotEmpty() &&
                    keywords.any { keyword -> texts.any { it.contains(keyword) } }
                if (matchedByName) return@removeAll true

                hiddenKeys.isNotEmpty() && isHiddenByKey(item, texts, hiddenKeys)
            }
        }
    }

    private fun isModuleItem(item: Any): Boolean = runCatching {
        item.getObjectByTypeOrNull<String>()?.startsWith(MODULE_PREFIX) == true
    }.getOrDefault(false)

    private fun isHiddenByKey(item: Any, texts: List<String>, hiddenKeys: Set<String>): Boolean {
        if (texts.any { it in hiddenKeys }) return true
        return keyGetters.any { getter ->
            val key = runCatching { getter.invoke(item) as? String }.getOrNull()
            key != null && keyPattern.matches(key) && key in hiddenKeys
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun hostItems(menu: Any): MutableList<Any>? =
        generateSequence(menu.javaClass) { it.superclass }
            .firstNotNullOfOrNull { clazz ->
                clazz.findFieldOrNull { type = List::class.java }
            }
            ?.get(menu) as? MutableList<Any>

    private fun textsOf(item: Any): List<String> {
        val texts = linkedSetOf<String>()

        item.javaClass.methods
            .filter { it.parameterCount == 0 && it.returnType == String::class.java }
            .forEach { method ->
                runCatching { method.invoke(item) as? String }.getOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?.let(texts::add)
            }

        generateSequence(item.javaClass) { it.superclass }
            .takeWhile { it != Any::class.java }
            .flatMap { it.declaredFields.asSequence() }
            .filter { it.type == String::class.java }
            .forEach { field ->
                runCatching { field.apply { isAccessible = true }.get(item) as? String }.getOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?.let(texts::add)
            }

        return texts.toList()
    }
}
