package icu.windea.pls.cwt.psi

import com.intellij.psi.PsiFile
import com.intellij.psi.SmartPsiElementPointer
import icu.windea.pls.core.createPointer

/**
 * 属性（[CwtProperty]）的智能指针封装。
 *
 * 保留对属性值（[CwtValue]）的指针，便于跨线程/缓存安全地访问属性及其值。
 */
class CwtPropertyPointer(
    file: PsiFile,
    property: CwtProperty,
    propertyValue: CwtValue,
    val propertyPointer: SmartPsiElementPointer<CwtProperty> = property.createPointer(file),
    val propertyValuePointer: SmartPsiElementPointer<CwtValue> = propertyValue.createPointer(file),
) : SmartPsiElementPointer<CwtProperty> by propertyPointer {
    private val SmartPsiElementPointer<*>.originalPointer get() = if (this is CwtPropertyPointer) this.propertyPointer else this

    // NOTE 2.1.1 这里仍然使用值相等，但是为了优化性能，在调用时通常可以直接使用引用相等（如果指针是直接来自原始规则的）
    override fun equals(other: Any?) = this === other || other is SmartPsiElementPointer<*> && originalPointer.originalPointer == other.originalPointer

    override fun hashCode() = propertyPointer.hashCode()

    override fun toString() = propertyPointer.toString()
}
