package me.yxp.qfun.hook.purify

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import me.yxp.qfun.annotation.HookCategory
import me.yxp.qfun.annotation.HookItemAnnotation
import me.yxp.qfun.hook.base.BaseSwitchHookItem
import me.yxp.qfun.utils.dexkit.DexKitTask
import me.yxp.qfun.utils.hook.ItemBindHooks
import me.yxp.qfun.utils.hook.hookBefore
import me.yxp.qfun.utils.hook.hookReplace
import me.yxp.qfun.utils.log.LogUtils
import me.yxp.qfun.utils.qq.HostInfo
import me.yxp.qfun.utils.reflect.ClassUtils
import me.yxp.qfun.utils.reflect.findMethodOrNull
import me.yxp.qfun.utils.reflect.getObjectByTypeOrNull
import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.result.MethodData
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.util.Collections
import java.util.WeakHashMap

@HookItemAnnotation(
    "屏蔽空友爱看推荐流",
    "屏蔽好友动态里的空友爱看推荐贴",
    HookCategory.PURIFY
)
object BlockPublicRecommend : BaseSwitchHookItem(), DexKitTask {

    override var isEnable: Boolean by BaseSwitchHookItem.BooleanPreference(name, true)

    override val isNeedRestart: Boolean = true
    override val hasCustomResolver: Boolean = true
    override val customCacheKeys: Set<String>
        get() = setOf(KEY_GATE, KEY_MASTER_GATE, KEY_RECO_PREDICATE)

    private const val ITEM_VIEW_BASE_CLASS = "com.qzone.reborn.feedpro.itemview.QzoneBaseFeedProItemView"
    private const val FRIEND_FEED_PRO_ACTIVITY = "com.qzone.reborn.feedpro.activity.QzoneFriendFeedProActivity"
    private const val FEED_PRO_HEAD_SECTION = "com.qzone.reborn.feedpro.section.QzoneFeedProHeadSection"

    private const val RECOMMEND_PRELOAD_AD_STRING = "handleRecommendFeedPreloadAdRequest skip, not dual tab mode"
    private const val PUBLIC_REDDOT_DISMISS_STRING = "[tryDispatchPublicRedDotDismissEvent] feed ufKey="
    private const val RECOMMEND_REASON_STRING = "[initRecommendReasonText] isRecommendFeed=true, reasonText="

    private const val KEY_GATE = "dualTabGate"
    private const val KEY_MASTER_GATE = "masterGate"
    private const val KEY_RECO_PREDICATE = "recoPredicate"

    private const val ORIGINAL_HEIGHT_TAG = 0x0F0F0001

    private const val BADGE_TEXT = "空友爱看"

    private var gate: Method? = null
    private var masterGate: Method? = null
    private var recoPredicate: Method? = null
    private var beanClass: Class<*>? = null
    private var itemViewBaseClass: Class<*>? = null

    private val collapsedItems: MutableSet<Any> = Collections.synchronizedSet(
        Collections.newSetFromMap(WeakHashMap<Any, Boolean>())
    )

    override fun onInit(): Boolean {

        if (!HostInfo.isQQ) return false

        itemViewBaseClass = runCatching { ClassUtils.loadClassOrNull(ITEM_VIEW_BASE_CLASS) }.getOrNull()

        gate = requireMethodOrNull(KEY_GATE)
        masterGate = requireMethodOrNull(KEY_MASTER_GATE)
        recoPredicate = requireMethodOrNull(KEY_RECO_PREDICATE)
        beanClass = recoPredicate?.parameterTypes?.firstOrNull() ?: findBeanClassFromItemView()

        LogUtils.d(
            "BlockPublicRecommend: masterGate=${masterGate != null}, gate=${gate != null}, " +
                "recoPredicate=${recoPredicate != null}, beanClass=${beanClass?.name}"
        )

        return masterGate != null || gate != null || (recoPredicate != null && beanClass != null) || itemViewBaseClass != null
    }

    override fun resolveWithBridge(bridge: DexKitBridge): Map<String, String> {
        val result = linkedMapOf<String, String>()

        val dualTabGate = findDualTabGate(bridge)
        if (dualTabGate != null) {
            result[KEY_GATE] = dualTabGate.descriptor
            findMasterGate(dualTabGate)?.let { result[KEY_MASTER_GATE] = it.descriptor }
        }

        findRecoPredicate(bridge)?.let { result[KEY_RECO_PREDICATE] = it.descriptor }

        return result
    }

    private fun findDualTabGate(bridge: DexKitBridge): MethodData? {
        val jumpCallees = bridge.findMethod {
            matcher {
                declaredClass(FRIEND_FEED_PRO_ACTIVITY)
                name("jumpOtherPageIfNeed")
            }
        }.singleOrNull()
            ?.invokes
            ?.filter(::isExternalBoolPredicate)
            .orEmpty()

        val preloadCallees = bridge.findMethod {
            matcher {
                usingStrings(RECOMMEND_PRELOAD_AD_STRING)
            }
        }.singleOrNull()
            ?.invokes
            ?.filter(::isExternalBoolPredicate)
            .orEmpty()

        val preloadDescriptors = preloadCallees.mapTo(mutableSetOf()) { it.descriptor }
        val intersected = jumpCallees.filter { it.descriptor in preloadDescriptors }.distinctBy { it.descriptor }

        return intersected.singleOrNull()
            ?: jumpCallees.distinctBy { it.descriptor }.singleOrNull()
            ?: preloadCallees.distinctBy { it.descriptor }.singleOrNull()
    }

    private fun findMasterGate(dualTabGate: MethodData): MethodData? =
        dualTabGate.invokes
            .filter { inv ->
                inv.className == dualTabGate.className &&
                    inv.descriptor != dualTabGate.descriptor &&
                    inv.descriptor.endsWith(")Z") &&
                    inv.paramTypeNames == dualTabGate.paramTypeNames
            }
            .distinctBy { it.descriptor }
            .singleOrNull()

    private fun findRecoPredicate(bridge: DexKitBridge): MethodData? {
        val scrollerHit = bridge.findMethod {
            searchPackages("com.qzone.reborn.feedpro.scroller")
            matcher {
                usingStrings(PUBLIC_REDDOT_DISMISS_STRING)
            }
        }.singleOrNull()
            ?.invokes
            ?.filter(::isStaticExternalFeedPredicate)
            ?.distinctBy { it.descriptor }
            ?.singleOrNull()
        if (scrollerHit != null) return scrollerHit

        val headSectionMethod = bridge.findMethod {
            matcher {
                declaredClass(FEED_PRO_HEAD_SECTION)
                usingStrings(RECOMMEND_REASON_STRING)
            }
        }.singleOrNull() ?: return null

        val callerParams = headSectionMethod.paramTypeNames.toSet()
        return headSectionMethod.invokes
            .filter { inv ->
                isStaticExternalFeedPredicate(inv) && inv.paramTypeNames.firstOrNull() in callerParams
            }
            .distinctBy { it.descriptor }
            .singleOrNull()
    }

    private fun isExternalBoolPredicate(method: MethodData): Boolean {
        if (method.paramCount != 1 || !method.descriptor.endsWith(")Z")) return false
        val normalizedClass = method.className.replace('/', '.')
        if (normalizedClass.startsWith("android.") ||
            normalizedClass.startsWith("java.") ||
            normalizedClass.startsWith("kotlin.") ||
            normalizedClass.startsWith("com.tencent.") ||
            normalizedClass.startsWith("com.qzone.")
        ) {
            return false
        }
        val paramType = method.paramTypeNames.firstOrNull()?.replace('/', '.') ?: return false
        return !paramType.startsWith("java.") && !paramType.startsWith("android.") && !paramType.startsWith("kotlin.")
    }

    private fun isStaticExternalFeedPredicate(method: MethodData): Boolean =
        Modifier.isStatic(method.modifiers) && isExternalBoolPredicate(method)

    private fun findBeanClassFromItemView(): Class<*>? {
        var cls: Class<*>? = itemViewBaseClass ?: return null
        var depth = 0
        while (cls != null && depth < 6) {
            cls.declaredFields.forEach { field ->
                val type = field.type
                val name = type.name
                if (!type.isPrimitive && !type.isArray && !type.isInterface &&
                    !name.startsWith("java.") && !name.startsWith("android.") &&
                    !name.startsWith("androidx.") && !name.startsWith("kotlin.") &&
                    !name.startsWith("com.tencent.") && !name.startsWith("com.qzone.")
                ) {
                    return type
                }
            }
            cls = cls.superclass
            depth++
        }
        return null
    }

    override fun onHook() {
        listOfNotNull(masterGate, gate)
            .distinctBy { "${it.declaringClass.name}#${it.name}(${it.parameterTypes.joinToString(",") { p -> p.name }})" }
            .forEach { it.hookReplace(this) { false } }

        installItemFilter()
    }

    private fun installItemFilter() {
        installVisibilityLock()
        ItemBindHooks.install(this) { holder, itemView -> onItemBound(holder, itemView) }
    }

    private fun onItemBound(holder: Any, itemView: View) {
        if (isRecoItem(holder, itemView)) {
            collapsedItems.add(itemView)
            collapse(itemView)
        } else if (collapsedItems.remove(itemView)) {
            expand(itemView)
        }
    }

    private fun isRecoItem(holder: Any, itemView: View): Boolean {
        if (itemViewBaseClass?.isInstance(itemView) != true) return false
        val predicate = recoPredicate
        val beanClass = beanClass
        if (predicate == null || beanClass == null) return hasExactBadge(itemView)
        val bean = itemView.getObjectByTypeOrNull(beanClass, itemViewBaseClass)
            ?: holder.getObjectByTypeOrNull(beanClass, itemViewBaseClass)
            ?: return false
        return runCatching { predicate.invoke(null, bean) as? Boolean }.getOrNull() ?: false
    }

    private fun hasExactBadge(root: View): Boolean {
        if (root is TextView) return root.text?.toString()?.trim() == BADGE_TEXT
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                if (hasExactBadge(root.getChildAt(i))) return true
            }
        }
        return false
    }

    private fun collapse(view: View) {
        runCatching {
            val params = view.layoutParams ?: return
            if (view.getTag(ORIGINAL_HEIGHT_TAG) == null) {
                view.setTag(ORIGINAL_HEIGHT_TAG, params.height)
            }
            view.visibility = View.GONE
            params.height = 0
            view.requestLayout()
        }.onFailure { LogUtils.e(this, it) }
    }

    private fun expand(view: View) {
        runCatching {
            view.visibility = View.VISIBLE
            val original = view.getTag(ORIGINAL_HEIGHT_TAG)
            if (original is Int) {
                view.layoutParams?.height = original
                view.setTag(ORIGINAL_HEIGHT_TAG, null)
                view.requestLayout()
            }
        }.onFailure { LogUtils.e(this, it) }
    }

    private fun installVisibilityLock(): Boolean = runCatching {
        View::class.java
            .findMethodOrNull {
                name = "setVisibility"
                paramTypes(Int::class.java)
            }
            ?.hookBefore(this) { param ->
                if (collapsedItems.isEmpty()) return@hookBefore
                val view = param.thisObject as? View ?: return@hookBefore
                if (view in collapsedItems && param.args.firstOrNull() != View.GONE) {
                    param.args[0] = View.GONE
                }
            } != null
    }.getOrElse { false }
}
