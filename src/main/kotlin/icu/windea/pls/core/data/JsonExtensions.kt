@file:Suppress("unused")

package icu.windea.pls.core.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

/**
 * 读取指定键对应的字符串标量值；不存在或非字符串标量时返回 `null`。
 */
fun JsonObject.getStringOrNull(key: String): String? {
    return (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
}

/**
 * 读取指定键对应的整型数值；不存在、非原始类型或无法解析为整数时返回 `null`。
 */
fun JsonObject.getIntOrNull(key: String): Int? {
    return (this[key] as? JsonPrimitive)?.intOrNull
}

/**
 * 读取指定键对应的布尔值；不存在、非原始类型或无法解析为布尔值时返回 `null`。
 */
fun JsonObject.getBooleanOrNull(key: String): Boolean? {
    return (this[key] as? JsonPrimitive)?.booleanOrNull
}

/**
 * 读取指定键对应的子 JSON 对象；不存在或类型不匹配时返回 `null`。
 */
fun JsonObject.getObjectOrNull(key: String): JsonObject? {
    return this[key] as? JsonObject
}

/**
 * 读取指定键对应的 JSON 数组；不存在或类型不匹配时返回 `null`。
 */
fun JsonObject.getArrayOrNull(key: String): JsonArray? {
    return this[key] as? JsonArray
}

/**
 * 读取指定键对应的非空字符串列表（逐项裁剪空白并过滤空项）；不存在或非数组时返回 `null`。
 */
fun JsonObject.getStringListOrNull(key: String): List<String>? {
    val array = getArrayOrNull(key) ?: return null
    return array.mapNotNull { elem ->
        (elem as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
    }
}

/**
 * 递归深合并当前 JSON 对象与覆盖对象 [other]：同名键均为 [JsonObject] 时逐层递归合并，否则以 [other] 中的值为准。
 */
fun JsonObject.deepMerge(other: JsonObject): JsonObject {
    if (other.isEmpty()) return this
    if (this.isEmpty()) return other
    return buildJsonObject {
        for ((k, v) in this@deepMerge) {
            val over = other[k]
            if (over == null) {
                put(k, v)
            } else if (v is JsonObject && over is JsonObject) {
                put(k, v.deepMerge(over))
            } else {
                put(k, over)
            }
        }
        for ((k, v) in other) {
            if (k !in this@deepMerge) put(k, v)
        }
    }
}
