package me.yxp.qfun.utils.dexkit

import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import me.yxp.qfun.BuildConfig
import me.yxp.qfun.utils.io.ObjectStore
import me.yxp.qfun.utils.log.LogUtils
import me.yxp.qfun.utils.qq.HostInfo
import me.yxp.qfun.utils.reflect.ClassUtils
import me.yxp.qfun.utils.reflect.TAG
import org.luckypray.dexkit.wrap.DexClass
import org.luckypray.dexkit.wrap.DexMethod
import java.io.File
import java.lang.reflect.Method

object DexKitCache {

    const val MULTI_DELIMITER = "\n"
    const val META_SCANNED_KEYS = "__meta__->scannedKeys"
    const val CUSTOM_TASK_MARKER = "@custom"

    private const val CACHE_SCHEMA_VERSION = 3

    var cacheMap = mutableMapOf<String, String>()

    private val mapSerializer = MapSerializer(String.serializer(), String.serializer())

    val cacheFile by lazy {
        File(
            "${HostInfo.moduleDataPath}/global/dexkit",
            "CacheMap_${HostInfo.versionCode}_${BuildConfig.VERSION_CODE}_s$CACHE_SCHEMA_VERSION"
        )
    }

    fun initCache(tasks: Collection<DexKitTask> = emptyList()): Boolean {
        cacheMap = ObjectStore.load(cacheFile, mapSerializer)?.toMutableMap() ?: return false
        if (tasks.isNotEmpty()) {
            val missing = findMissingKeys(cacheMap, collectExpectedKeys(tasks))
            if (missing.isNotEmpty()) {
                LogUtils.d(
                    "DexKitCache: missing ${missing.size} registered keys (${missing.take(5).joinToString()}), triggering rescan."
                )
                return false
            }
        }
        return true
    }

    fun saveCache() = ObjectStore.save(cacheFile, cacheMap.toMap(), mapSerializer)

    fun taskCustomMarkerKey(taskTag: String): String = "$taskTag->$CUSTOM_TASK_MARKER"

    fun collectExpectedKeys(tasks: Collection<DexKitTask>): Set<String> {
        val expected = LinkedHashSet<String>()
        tasks.forEach { task ->
            val tag = task.TAG
            runCatching { task.getQueryMap().keys }.getOrDefault(emptySet()).forEach { name ->
                if (name.isNotBlank()) expected.add("$tag->$name")
            }
            runCatching { task.getMultiQueryMap().keys }.getOrDefault(emptySet()).forEach { name ->
                if (name.isNotBlank()) expected.add("$tag->$name")
            }
            if (task.hasCustomResolver) {
                expected.add(taskCustomMarkerKey(tag))
                runCatching { task.customCacheKeys }.getOrDefault(emptySet()).forEach { name ->
                    if (name.isNotBlank()) expected.add("$tag->$name")
                }
            }
        }
        return expected
    }

    fun findMissingKeys(cache: Map<String, String>, expectedKeys: Set<String>): Set<String> {
        if (expectedKeys.isEmpty()) return emptySet()
        val scanned = decodeKeySet(cache[META_SCANNED_KEYS])
        return expectedKeys.filterTo(LinkedHashSet()) { key ->
            key !in scanned && cache[key].isNullOrBlank()
        }
    }

    fun encodeKeySet(keys: Collection<String>): String =
        keys.asSequence()
            .filter(String::isNotBlank)
            .distinct()
            .sorted()
            .joinToString(MULTI_DELIMITER)

    fun decodeKeySet(encoded: String?): Set<String> =
        encoded?.split(MULTI_DELIMITER)
            ?.asSequence()
            ?.filter(String::isNotBlank)
            ?.toSet()
            .orEmpty()

    fun encodeDescriptors(descriptors: Collection<String>): String =
        descriptors.asSequence()
            .filter(String::isNotBlank)
            .distinct()
            .joinToString(MULTI_DELIMITER)

    fun decodeDescriptors(encoded: String?): List<String> =
        encoded?.split(MULTI_DELIMITER)
            ?.filter(String::isNotBlank)
            .orEmpty()

    fun getClass(key: String): Class<*> =
        getClassOrNull(key) ?: throw ClassNotFoundException(key)

    fun getClassOrNull(key: String): Class<*>? =
        cacheMap[key]?.takeIf(String::isNotBlank)?.let {
            runCatching { DexClass(it).getInstance(ClassUtils.hostClassLoader) }.getOrNull()
        }

    fun getClasses(key: String): List<Class<*>> =
        decodeDescriptors(cacheMap[key]).mapNotNull { descriptor ->
            runCatching { DexClass(descriptor).getInstance(ClassUtils.hostClassLoader) }.getOrNull()
        }

    fun getMethod(key: String): Method =
        getMethodOrNull(key) ?: throw NoSuchMethodException(key)

    fun getMethodOrNull(key: String): Method? =
        cacheMap[key]?.takeIf(String::isNotBlank)?.let {
            runCatching { DexMethod(it).getMethodInstance(ClassUtils.hostClassLoader) }.getOrNull()
        }

    fun getMethods(key: String): List<Method> =
        decodeDescriptors(cacheMap[key]).mapNotNull { descriptor ->
            runCatching { DexMethod(descriptor).getMethodInstance(ClassUtils.hostClassLoader) }.getOrNull()
        }
}
