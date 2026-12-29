package icu.windea.pls.lang.text

import icu.windea.pls.core.isIdentifier

/**
 * 这个文本验证器适用于各种更严格的场景。例如代码重构。
 *
 * 说明：
 * - 通常不兼容 `null` 或空字符串。
 * - 通常会逐字符验证合法性。
 */
object ParadoxTextValidator {
    // NOTE 2.1.3 部分 `RenameInputValidator` 是有必要实现的，因为对应的 `name` 也接受额外字符

    fun scriptPropertyName(text: String?): Boolean {
        if (text.isNullOrEmpty()) return false
        return text.isIdentifier(".-")
    }

    fun localisationPropertyName(text: String?): Boolean {
        if (text.isNullOrEmpty()) return false
        return text.isIdentifier(".-")
    }

    fun scriptedVariableName(text: String?): Boolean {
        if (text.isNullOrEmpty()) return false
        return text.isIdentifier()
    }

    fun definitionName(text: String?): Boolean {
        if (text.isNullOrEmpty()) return false
        return text.isIdentifier(".-")
    }

    fun localisationName(text: String?): Boolean {
        if (text.isNullOrEmpty()) return false
        return text.isIdentifier(".-'")
    }

    fun parameterName(text: String?): Boolean {
        if (text.isNullOrEmpty()) return false
        return text.isIdentifier()
    }

    fun localisationParameterName(text: String?): Boolean {
        if (text.isNullOrEmpty()) return false
        return text.isIdentifier(".-'")
    }

    // TODO 3.1.1+ add more methods on demand
}
