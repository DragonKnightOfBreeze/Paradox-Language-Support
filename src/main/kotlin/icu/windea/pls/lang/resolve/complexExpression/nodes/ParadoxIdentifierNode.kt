package icu.windea.pls.lang.resolve.complexExpression.nodes

import icu.windea.pls.lang.psi.ParadoxExpressionElement
import icu.windea.pls.lang.psi.light.ParadoxLightElementBase
import icu.windea.pls.lang.references.ParadoxConstrainedPsiReference
import icu.windea.pls.model.constraints.ParadoxReferenceConstraint

/**
 * 作为标识符的节点。
 *
 * 解析引用得到的目标可能来自规则文件、脚本文件、本地化文件，或者作为一个 [ParadoxLightElementBase]。
 */
interface ParadoxIdentifierNode : ParadoxComplexExpressionNode {
    override fun getReference(element: ParadoxExpressionElement): Reference?

    /**
     * 标识符节点的 PSI 引用基础契约。
     *
     * NOTE 3.1.1 针对可解析至定义的子实现（如 [ParadoxDataSourceNode.Reference]、[ParadoxScriptValueNode.Reference]、
     * [ParadoxDatabaseObjectNode.Reference]、[ParadoxTemplateSnippetNode.Reference]、[ParadoxNameFormatDefinitionNode.Reference]），
     * 保持不覆写 `isReferenceTo` 以兼容 `ParadoxScriptPropertyKey`：平台查找用法、重命名与调用层级均以
     * `ParadoxScriptProperty` / `ParadoxDefinitionElement` 为常规基准目标，而 `ParadoxScriptPropertyKey` 未实现 `PsiNamedElement`。
     */
    interface Reference : ParadoxConstrainedPsiReference {
        override fun canResolveFor(constraint: ParadoxReferenceConstraint): Boolean {
            return false
        }
    }
}
