package me.yxp.qfun.utils.dexkit

import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import me.yxp.qfun.BuildConfig
import me.yxp.qfun.utils.io.ObjectStore
import me.yxp.qfun.utils.qq.HostInfo
import me.yxp.qfun.utils.reflect.ClassUtils
import org.luckypray.dexkit.wrap.DexClass
import org.luckypray.dexkit.wrap.DexMethod
import java.io.File
import java.lang.reflect.Method

object DexKitCache {

    const val MULTI_DELIMITER = "\n"

    private const val CACHE_SCHEMA_VERSION = 2

    var cacheMap = mutableMapOf<String, String>()

    private val mapSerializer = MapSerializer(String.serializer(), String.serializer())

    val cacheFile by lazy {
        File(
            "${HostInfo.moduleDataPath}/global/dexkit",
            "CacheMap_${HostInfo.versionCode}_${BuildConfig.VERSION_CODE}_s$CACHE_SCHEMA_VERSION"
        )
    }

    fun initCache(): Boolean {
        cacheMap = ObjectStore.load(cacheFile, mapSerializer)?.toMutableMap() ?: return false
        return true
    }

    fun saveCache() = ObjectStore.save(cacheFile, cacheMap.toMap(), mapSerializer)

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
