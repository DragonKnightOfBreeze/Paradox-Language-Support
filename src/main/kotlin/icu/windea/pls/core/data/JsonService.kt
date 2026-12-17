package icu.windea.pls.core.data

import icu.windea.pls.core.util.io.skipUtf8Bom
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream
import kotlinx.serialization.serializer
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * 用于数据处理（例如序列化和反序列化）的 JSON 服务。
 *
 * 基于 [kotlinx-serialization](https://github.com/Kotlin/kotlinx.serialization)。
 *
 * 统一提供 [read] 和 [write] 方法，作为读写 JSON 的入口：
 * - 读取时通过 [JsonOptions.skipUtf8Bom] 控制是否兼容 UTF-8 BOM（参见 [InputStream.skipUtf8Bom]）。
 * - 写入时统一使用不包含 BOM 的 UTF-8 编码。
 * - 通过选项参数 `options` 选择底层使用的 [Json] 配置（例如 [JsonOptions.JSON5]）。
 */
object JsonService {
    private val formats = ConcurrentHashMap<JsonOptions, Json>()

    /** 从输入流中读取 JSON。 */
    fun <T> read(serializer: DeserializationStrategy<T>, inputStream: InputStream, options: JsonOptions = JsonOptions.DEFAULT): T {
        return options.resolveFormat().decodeFromStream(serializer, inputStream.resolveWithUtf8Bom(options))
    }

    /** 从输入流中读取 JSON。 */
    inline fun <reified T> read(inputStream: InputStream, options: JsonOptions = JsonOptions.DEFAULT): T {
        return read(serializer(), inputStream, options)
    }

    /** 从字符串中读取 JSON。 */
    fun <T> read(serializer: DeserializationStrategy<T>, text: String, options: JsonOptions = JsonOptions.DEFAULT): T {
        return options.resolveFormat().decodeFromString(serializer, text.resolveWithUtf8Bom(options))
    }

    /** 从字符串中读取 JSON。 */
    inline fun <reified T> read(text: String, options: JsonOptions = JsonOptions.DEFAULT): T {
        return read(serializer(), text, options)
    }

    /** 将 JSON 写入输出流（不包含 BOM）。 */
    fun <T> write(serializer: SerializationStrategy<T>, value: T, outputStream: OutputStream, options: JsonOptions = JsonOptions.DEFAULT) {
        options.resolveFormat().encodeToStream(serializer, value, outputStream)
    }

    /** 将 JSON 写入输出流（不包含 BOM）。 */
    inline fun <reified T> write(value: T, outputStream: OutputStream, options: JsonOptions = JsonOptions.DEFAULT) {
        write(serializer(), value, outputStream, options)
    }

    /** 将 JSON 转为字符串。 */
    fun <T> write(serializer: SerializationStrategy<T>, value: T, options: JsonOptions = JsonOptions.DEFAULT): String {
        return options.resolveFormat().encodeToString(serializer, value)
    }

    /** 将 JSON 转为字符串。 */
    inline fun <reified T> write(value: T, options: JsonOptions = JsonOptions.DEFAULT): String {
        return write(serializer(), value, options)
    }

    /** 从可空文本安全地解析 [JsonObject]。如果输入为空白、非法 JSON 或根节点非对象，则返回 `null`。 */
    fun readObjectOrNull(text: String?, options: JsonOptions = JsonOptions.DEFAULT): JsonObject? {
        val trimmed = text?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return runCatching { read<JsonElement>(trimmed, options) as? JsonObject }.getOrNull()
    }

    private fun JsonOptions.resolveFormat(): Json {
        format?.let { return it }
        return formats.computeIfAbsent(this) { options ->
            Json {
                prettyPrint = options.prettyPrint
                // NOTE 3.1.1 `kotlinx-serialization-json` 在 `prettyPrint = false` 时禁止指定非默认（4 空格）的 `prettyPrintIndent`
                if (options.prettyPrint) prettyPrintIndent = options.prettyPrintIndent
                encodeDefaults = options.encodeDefaults
                explicitNulls = options.explicitNulls
                ignoreUnknownKeys = options.ignoreUnknownKeys
                isLenient = options.isLenient
                allowTrailingComma = options.allowTrailingComma
                allowComments = options.allowComments
            }
        }
    }

    private fun InputStream.resolveWithUtf8Bom(options: JsonOptions): InputStream {
        return if (options.skipUtf8Bom) skipUtf8Bom() else this
    }

    private fun String.resolveWithUtf8Bom(options: JsonOptions): String {
        return if (options.skipUtf8Bom) skipUtf8Bom() else this
    }

    private fun String.skipUtf8Bom(): String {
        return if (startsWith('\uFEFF')) substring(1) else this
    }
}
