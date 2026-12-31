package me.yxp.qfun.utils.dexkit

import android.app.Activity
import android.content.Context
import android.os.Bundle
import com.tencent.mobileqq.activity.SplashActivity
import me.yxp.qfun.common.ModuleScope
import me.yxp.qfun.generated.HookRegistry
import me.yxp.qfun.ui.host.HostUiBridge
import me.yxp.qfun.ui.host.ProgressDialogHandle
import me.yxp.qfun.utils.hook.hookAfter
import me.yxp.qfun.utils.json.MessageTool
import me.yxp.qfun.utils.log.LogUtils
import me.yxp.qfun.utils.qq.AppRestartUtils
import me.yxp.qfun.utils.qq.HostInfo
import me.yxp.qfun.utils.qq.MsgTool
import me.yxp.qfun.utils.reflect.TAG
import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.query.FindClass
import org.luckypray.dexkit.query.FindMethod
import org.luckypray.dexkit.query.base.BaseMatcher
import java.lang.reflect.Method

object DexKitFinder {

    fun doFind() {
        System.loadLibrary("dexkit")
        showFindDialog()
    }

    fun doFindManually(activity: Activity) {
        System.loadLibrary("dexkit")
        val dialog = HostUiBridge.showProgress(activity, "查找方法中", "准备开始查找...")
        startFind(activity, dialog)
    }

    @Suppress("DEPRECATION")
    private fun showFindDialog() {
        SplashActivity::class.java
            .getDeclaredMethod("doOnCreate", Bundle::class.java)
            .hookAfter {
                val context = it.thisObject as Context
                val dialog = HostUiBridge.showProgress(context, "查找方法中", "准备开始查找...")
                startFind(context, dialog)
            }
    }

    fun registeredTasks(): List<DexKitTask> {
        val tasks = HookRegistry.hookItems.filterIsInstance<DexKitTask>().toMutableList()
        tasks.add(MsgTool)
        tasks.add(MessageTool)
        return tasks
    }

    private fun startFind(context: Context, dialog: ProgressDialogHandle) {
        ModuleScope.launchIO(TAG) {
            DexKitCache.cacheMap.clear()
            val tasks = registeredTasks()
            val scannedKeys = LinkedHashSet<String>()

            val singleQueries = tasks.flatMap { task ->
                runCatching {
                    task.getQueryMap().entries.map { (name, query) -> Triple(task, name, query) }
                }.onFailure {
                    LogUtils.e(task.TAG, it)
                }.getOrDefault(emptyList())
            }
            val multiQueries = tasks.flatMap { task ->
                runCatching {
                    task.getMultiQueryMap().entries.map { (name, query) -> Triple(task, name, query) }
                }.onFailure {
                    LogUtils.e(task.TAG, it)
                }.getOrDefault(emptyList())
            }
            val customTasks = tasks.filter { it.hasCustomResolver }
            val total = singleQueries.size + multiQueries.size + customTasks.size
            var completed = 0
            var matched = 0
            dialog.updateProgress(0, total, "正在初始化索引...", 0)

            val sourceDir = HostInfo.hostContext.applicationInfo.sourceDir
            DexKitBridge.create(sourceDir).use { bridge ->
                singleQueries.forEach { (task, name, query) ->
                    val tip = "${task.TAG}->$name"
                    scannedKeys.add(tip)
                    dialog.updateProgress(completed, total, tip, matched)
                    runCatching {
                        when (query) {
                            is FindClass -> bridge.findClass(query).singleOrNull()?.let {
                                DexKitCache.cacheMap[tip] = it.descriptor
                                matched += 1
                            }

                            is FindMethod -> bridge.findMethod(query).singleOrNull()?.let {
                                DexKitCache.cacheMap[tip] = it.descriptor
                                matched += 1
                            }
                        }
                    }.onFailure { LogUtils.e(task.TAG, it) }
                    completed += 1
                    dialog.updateProgress(completed, total, tip, matched)
                }

                multiQueries.forEach { (task, name, query) ->
                    val tip = "${task.TAG}->$name"
                    scannedKeys.add(tip)
                    dialog.updateProgress(completed, total, tip, matched)
                    runCatching {
                        val descriptors = when (query) {
                            is FindClass -> bridge.findClass(query).map { it.descriptor }
                            is FindMethod -> bridge.findMethod(query).map { it.descriptor }
                            else -> emptyList()
                        }
                        if (descriptors.isNotEmpty()) {
                            DexKitCache.cacheMap[tip] = DexKitCache.encodeDescriptors(descriptors)
                            matched += 1
                        }
                    }.onFailure { LogUtils.e(task.TAG, it) }
                    completed += 1
                    dialog.updateProgress(completed, total, tip, matched)
                }

                customTasks.forEach { task ->
                    val tip = "${task.TAG}->resolve"
                    scannedKeys.add(DexKitCache.taskCustomMarkerKey(task.TAG))
                    task.customCacheKeys.forEach { keyName ->
                        if (keyName.isNotBlank()) scannedKeys.add("${task.TAG}->$keyName")
                    }
                    dialog.updateProgress(completed, total, tip, matched)
                    runCatching {
                        val resolved = task.resolveWithBridge(bridge)
                        if (resolved.isNotEmpty()) {
                            resolved.forEach { (name, encoded) ->
                                val fullKey = "${task.TAG}->$name"
                                scannedKeys.add(fullKey)
                                if (encoded.isNotBlank()) {
                                    DexKitCache.cacheMap[fullKey] = encoded
                                }
                            }
                            if (resolved.values.any(String::isNotBlank)) {
                                matched += 1
                            }
                        }
                    }.onFailure { LogUtils.e(task.TAG, it) }
                    completed += 1
                    dialog.updateProgress(completed, total, tip, matched)
                }
            }
            DexKitCache.cacheMap[DexKitCache.META_SCANNED_KEYS] = DexKitCache.encodeKeySet(scannedKeys)
            dialog.updateProgress(total, total, "查找完成，保存并重启应用", matched)
            DexKitCache.saveCache()
            ModuleScope.launchMain {
                AppRestartUtils.restartApp(context)
            }
        }
    }
}

interface DexKitTask {

    val hasCustomResolver: Boolean get() = false

    val customCacheKeys: Set<String> get() = emptySet()

    fun getQueryMap(): Map<String, BaseMatcher> = emptyMap()

    fun getMultiQueryMap(): Map<String, BaseMatcher> = emptyMap()

    fun resolveWithBridge(bridge: DexKitBridge): Map<String, String> = emptyMap()

    fun requireClass(name: String): Class<*> {
        return DexKitCache.getClass("${TAG}->$name")
    }

    fun requireClassOrNull(name: String): Class<*>? {
        return DexKitCache.getClassOrNull("${TAG}->$name")
    }

    fun requireClasses(name: String): List<Class<*>> {
        return DexKitCache.getClasses("${TAG}->$name")
    }

    fun requireMethod(name: String): Method {
        return DexKitCache.getMethod("${TAG}->$name")
    }

    fun requireMethodOrNull(name: String): Method? {
        return DexKitCache.getMethodOrNull("${TAG}->$name")
    }

    fun requireMethods(name: String): List<Method> {
        return DexKitCache.getMethods("${TAG}->$name")
    }
}
