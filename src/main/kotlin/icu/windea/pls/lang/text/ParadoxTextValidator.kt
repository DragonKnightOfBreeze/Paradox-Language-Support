package icu.windea.pls.lang.text

import icu.windea.pls.core.isIdentifier

/**
 * 这个文本验证器适用于各种默认场景（如，代码重构）。
 *
 * 说明：
 * - 通常不兼容空字符串。
 * - 通常会逐字符验证合法性。
 */
object ParadoxTextValidator {
    // NOTE 2.1.3 部分 `RenameInputValidator` 是有必要实现的，因为对应的 `name` 也接受额外字符

    fun scriptPropertyName(name: String): Boolean {
        return name.isNotEmpty() && name.isIdentifier(".-")
    }

    fun localisationPropertyName(name: String): Boolean {
        return name.isNotEmpty() && name.isIdentifier(".-")
    }

    fun scriptedVariableName(name: String): Boolean {
        return name.isNotEmpty() && name.isIdentifier()
    }

    fun definitionName(name: String): Boolean {
        return name.isNotEmpty() && name.isIdentifier(".-")
    }

    fun localisationName(name: String): Boolean {
        return name.isNotEmpty() && name.isIdentifier(".-'")
    }

    fun parameterName(name: String): Boolean {
        return name.isNotEmpty() && name.isIdentifier()
    }

    fun localisationParameterName(name: String): Boolean {
        return name.isNotEmpty() && name.isIdentifier(".-'")
    }

    // TODO 3.1.1+ add more methods on demand
}
