@file:Suppress("unused")

package icu.windea.pls.lang.text

import icu.windea.pls.lang.isParameterized

/**
 * 这个文本验证器适用于语义匹配和解析等场景。
 *
 * 说明：
 * - 通常相比 [ParadoxTextValidator] 更加宽松。
 * - 通常不兼容空字符串。
 * - 通常不兼容带参数的情况。
 */
object ParadoxResolutionTextValidator {
    fun scriptVariableName(text: String): Boolean {
        if (text.isEmpty() || text.isParameterized()) return false
        return true
    }

    fun definitionName(text: String): Boolean {
        if (text.isEmpty() || text.isParameterized()) return false
        return true
    }

    fun localisationName(text: String): Boolean {
        if (text.isEmpty() || text.isParameterized()) return false
        return true
    }

    fun inlineScriptExpression(text: String): Boolean {
        if (text.isEmpty() || text.isParameterized()) return false
        return true
    }

    fun parameterName(text: String, forInlineScript: Boolean = false): Boolean {
        if (forInlineScript && text == "script") return false
        if (text.isEmpty() || text.isParameterized()) return false
        return true
    }

    fun localisationParameterName(text: String): Boolean {
        if (text.isEmpty() || text.isParameterized()) return false
        return true
    }

    // TODO 3.1.1+ add more methods on demand
}
