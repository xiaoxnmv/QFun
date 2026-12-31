package me.yxp.qfun.hook.purify

import android.view.View
import me.yxp.qfun.annotation.HookCategory
import me.yxp.qfun.annotation.HookItemAnnotation
import me.yxp.qfun.conf.AdConfig
import me.yxp.qfun.hook.base.BaseClickableHookItem
import me.yxp.qfun.hook.base.ConfigPresentation
import me.yxp.qfun.utils.dexkit.DexKitCache
import me.yxp.qfun.utils.dexkit.DexKitTask
import me.yxp.qfun.utils.hook.ItemBindHooks
import me.yxp.qfun.utils.hook.hookReplace
import me.yxp.qfun.utils.hook.invokeOriginal
import me.yxp.qfun.utils.log.LogUtils
import me.yxp.qfun.utils.qq.HostInfo
import me.yxp.qfun.utils.reflect.ClassUtils
import me.yxp.qfun.utils.reflect.clazz
import me.yxp.qfun.utils.reflect.findMethodOrNull
import me.yxp.qfun.utils.reflect.findMethods
import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.query.FindMethod
import org.luckypray.dexkit.query.base.BaseMatcher
import java.lang.reflect.Method
import java.lang.reflect.Modifier

@HookItemAnnotation(
    "广告净化",
    "按位置屏蔽广告：空间信息流 / GDT 原生与横幅 / 开屏加载页 / 动态购物红点，可分别开关",
    HookCategory.PURIFY
)
object AdBlock : BaseClickableHookItem<AdConfig>(AdConfig.serializer()), DexKitTask {

    override val defaultConfig = AdConfig()
    override val configPresentation: ConfigPresentation = ConfigPresentation.PAGE

    override val isNeedRestart: Boolean = true
    override val hasCustomResolver: Boolean = true
    override val customCacheKeys: Set<String>
        get() = setOf(KEY_FEEDX_AD_DETECTORS, KEY_FEEDPRO_AD_DETECTORS, KEY_RECOMMEND_PRELOAD_AD)

    private const val QZONE_FEED_TYPE = "com.qzone.reborn.feedx.itemview.QZoneFeedType"
    private const val QZONE_FEEDX_AD_PACKAGE = "com.qzone.reborn.feedx.itemview.ad"

    private const val FEED_PRO_TYPE = "com.qzone.reborn.feedpro.itemview.QzoneFeedProType"
    private const val QZONE_FEEDPRO_AD_PACKAGE = "com.qzone.reborn.feedpro.itemview.ad"

    private const val AD_ITEM_VIEW_PACKAGE = ".itemview.ad."

    private const val KEY_FEEDX_AD_DETECTORS = "feedxAdDetectors"
    private const val KEY_FEEDPRO_AD_DETECTORS = "feedproAdDetectors"
    private const val KEY_RECOMMEND_PRELOAD_AD = "recommendPreloadAd"

    private var feedTypeClass: Class<*>? = null
    private var hideType: Any? = null
    private var feedxAdDetectors: List<Method> = emptyList()

    private var feedProTypeClass: Class<*>? = null
    private var feedProEmptyType: Any? = null
    private var feedProAdDetectors: List<Method> = emptyList()

    private var recommendPreloadAd: Method? = null

    private fun blocked(key: String) = key in config.blocked

    override fun onInit(): Boolean {

        if (!HostInfo.isQQ) return false

        feedTypeClass = QZONE_FEED_TYPE.clazz
        hideType = feedTypeClass?.enumConstants
            ?.firstOrNull { (it as? Enum<*>)?.name == "UNIQUE_TYPE_HIDE" }
        feedxAdDetectors = requireMethods(KEY_FEEDX_AD_DETECTORS)

        feedProTypeClass = FEED_PRO_TYPE.clazz
        feedProEmptyType = feedProTypeClass?.enumConstants
            ?.firstOrNull { (it as? Enum<*>)?.name == "UNIQUE_TYPE_UNKNOWN" }
        feedProAdDetectors = requireMethods(KEY_FEEDPRO_AD_DETECTORS)

        recommendPreloadAd = requireMethodOrNull(KEY_RECOMMEND_PRELOAD_AD)

        LogUtils.d(
            "AdBlock: FeedX-detectors=${feedxAdDetectors.size} (hide=${hideType != null}), " +
                "FeedPro-detectors=${feedProAdDetectors.size} (empty=${feedProEmptyType != null}), " +
                "recommendPreloadAd=${recommendPreloadAd != null}"
        )

        return super.onInit()
    }

    override fun onHook() {

        val hidden = hideType
        if (hidden != null) {
            feedxAdDetectors.forEach { method ->
                method.hookReplace(this) { param ->
                    if (blocked(AdConfig.QZONE_FEED)) hidden else param.invokeOriginal()
                }
            }
        }

        // 注：旧版硬编码的 com.qzone.reborn.feedx.block.ad 经 9.3.25~9.3.70 字节码验证实为
        // QZoneFriendFeedXAdapter（主 FeedX 好友动态列表），并非广告 Block，故不再拦截其 getItemCount。

        "com.tencent.gdtad.aditem.GdtAdLoader".clazz
            ?.findMethodOrNull {
                name = "load"
                returnType = void
            }
            ?.hookReplace(this) { param ->
                if (blocked(AdConfig.GDT_NATIVE)) null else param.invokeOriginal()
            }

        "com.tencent.gdtad.api.banner.impl.GdtBannerAdAPIImpl".clazz
            ?.findMethodOrNull { name = "buildBannerAd" }
            ?.hookReplace(this) { param ->
                if (blocked(AdConfig.GDT_BANNER)) null else param.invokeOriginal()
            }

        "com.tencent.gdtad.aditem.GdtPreLoader".clazz
            ?.findMethods {
                returnType = void
                paramCount = 1
            }
            ?.forEach { method ->
                method.hookReplace(this) { param ->
                    if (blocked(AdConfig.GDT_PRELOAD)) null else param.invokeOriginal()
                }
            }

        "com.tencent.mobileqq.ad.api.impl.LoadingAdApiImpl".clazz?.let { api ->
            listOf("requestAd", "showAd", "preloadAd").forEach { name ->
                api.findMethodOrNull {
                    this.name = name
                    returnType = void
                }?.hookReplace(this) { param ->
                    if (blocked(AdConfig.LOADING_AD)) null else param.invokeOriginal()
                }
            }
        }

        "com.tencent.mobileqq.ad.api.impl.AdApiImpl".clazz?.let { api ->
            api.findMethodOrNull {
                name = "requestLebaShoppingRedTouchAd"
                returnType = void
            }?.hookReplace(this) { param ->
                if (blocked(AdConfig.LEBA_SHOPPING)) null else param.invokeOriginal()
            }
            api.findMethodOrNull { name = "getLebaShoppingRedTouchAd" }
                ?.hookReplace(this) { param ->
                    if (blocked(AdConfig.LEBA_SHOPPING)) null else param.invokeOriginal()
                }
        }

        val proEmpty = feedProEmptyType
        if (proEmpty != null) {
            feedProAdDetectors.forEach { method ->
                method.hookReplace(this) { param ->
                    if (blocked(AdConfig.QZONE_FEED)) proEmpty else param.invokeOriginal()
                }
            }
        }

        recommendPreloadAd?.hookReplace(this) { param ->
            if (blocked(AdConfig.QZONE_RECOMMEND_AD)) null else param.invokeOriginal()
        }

        installAdItemFilter()
    }

    private fun installAdItemFilter() {
        ItemBindHooks.install(this) { _, itemView ->
            if (!blocked(AdConfig.QZONE_FEED)) return@install
            if (!itemView.javaClass.name.contains(AD_ITEM_VIEW_PACKAGE)) return@install
            runCatching {
                itemView.visibility = View.GONE
                itemView.layoutParams?.height = 0
                itemView.requestLayout()
            }.onFailure { LogUtils.e(this, it) }
        }
    }

    override fun getQueryMap(): Map<String, BaseMatcher> = mapOf(
        KEY_RECOMMEND_PRELOAD_AD to FindMethod().apply {
            matcher {
                usingStrings("handleRecommendFeedPreloadAdRequest skip, not dual tab mode")
            }
        }
    )

    override fun resolveWithBridge(bridge: DexKitBridge): Map<String, String> {
        val result = linkedMapOf<String, String>()

        val feedxDescriptors = findAdDetectorDescriptors(
            bridge = bridge,
            adPackage = QZONE_FEEDX_AD_PACKAGE,
            returnTypeName = QZONE_FEED_TYPE
        )
        if (feedxDescriptors.isNotEmpty()) {
            result[KEY_FEEDX_AD_DETECTORS] = DexKitCache.encodeDescriptors(feedxDescriptors)
        }

        val feedproDescriptors = findAdDetectorDescriptors(
            bridge = bridge,
            adPackage = QZONE_FEEDPRO_AD_PACKAGE,
            returnTypeName = FEED_PRO_TYPE
        )
        if (feedproDescriptors.isNotEmpty()) {
            result[KEY_FEEDPRO_AD_DETECTORS] = DexKitCache.encodeDescriptors(feedproDescriptors)
        }

        return result
    }

    private fun findAdDetectorDescriptors(
        bridge: DexKitBridge,
        adPackage: String,
        returnTypeName: String
    ): List<String> {
        val inPackage = bridge.findMethod {
            searchPackages(adPackage)
            matcher {
                returnType(returnTypeName)
                paramCount(0)
            }
        }.map { it.descriptor }.distinct()

        if (inPackage.isNotEmpty()) return inPackage

        // 兜底：若检测器类被 R8 移入短包名（如 QQ 9.3.25），通过无状态检测器的 ItemView 类型识别
        return bridge.findMethod {
            matcher {
                returnType(returnTypeName)
                paramCount(0)
                modifiers(Modifier.PUBLIC)
            }
        }.filter { methodData ->
            runCatching {
                val clsData = methodData.declaredClass ?: return@runCatching false
                if (clsData.fields.any { !Modifier.isStatic(it.modifiers) }) return@runCatching false
                val cls = ClassUtils.loadClassOrNull(clsData.name) ?: return@runCatching false
                if (Modifier.isAbstract(cls.modifiers) || Modifier.isInterface(cls.modifiers)) {
                    return@runCatching false
                }
                val ctor = cls.getDeclaredConstructor().apply { isAccessible = true }
                val typeGetter = cls.declaredMethods.firstOrNull {
                    it.parameterCount == 0 &&
                        it.returnType == Class::class.java &&
                        !Modifier.isStatic(it.modifiers) &&
                        !Modifier.isAbstract(it.modifiers)
                }?.apply { isAccessible = true } ?: return@runCatching false
                val itemViewClass = typeGetter.invoke(ctor.newInstance()) as? Class<*>
                itemViewClass?.name?.contains(AD_ITEM_VIEW_PACKAGE) == true
            }.getOrDefault(false)
        }.map { it.descriptor }.distinct()
    }

}
