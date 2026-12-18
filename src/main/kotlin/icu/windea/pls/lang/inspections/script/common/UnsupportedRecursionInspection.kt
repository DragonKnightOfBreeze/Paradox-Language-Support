package icu.windea.pls.lang.inspections.script.common

import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.ProblemsHolder
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.project.DumbAware
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiElementVisitor
import com.intellij.psi.PsiFile
import icu.windea.pls.lang.definitionInfo
import icu.windea.pls.lang.fixes.navigation.NavigateToRecursionsFix
import icu.windea.pls.lang.inspections.ChronicleInspectionBundle
import icu.windea.pls.lang.psi.ParadoxPsiFileMatchService
import icu.windea.pls.lang.util.ParadoxRecursionManager
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.script.psi.ParadoxScriptPropertyKey
import icu.windea.pls.script.psi.ParadoxScriptScriptedVariable
import icu.windea.pls.script.psi.ParadoxScriptVisitor

/**
 * 检查当前文件中是否存在不支持的递归。
 *
 * 规则如下：
 * - 不支持递归的封装变量（scripted variable）引用。
 * - 不支持递归的封装触发器（scripted trigger）调用。
 * - 不支持递归的封装效果（scripted effect）调用。
 */
class UnsupportedRecursionInspection : LocalInspectionTool(), DumbAware {
    // 目前仅做检查即可，不需要显示递归的装订线图标
    // 在封装变量声明/定义声明级别进行此代码检查

    override fun isAvailableForFile(file: PsiFile): Boolean {
        // 要求是语义上有效的脚本文件
        return ParadoxPsiFileMatchService.isScriptFile(file)
    }

    override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor {
        return object : ParadoxScriptVisitor() {
            override fun visitScriptedVariable(element: ParadoxScriptScriptedVariable) {
                ProgressManager.checkCanceled()
                checkScriptedVariable(element, holder)
            }

            override fun visitProperty(element: ParadoxScriptProperty) {
                ProgressManager.checkCanceled()
                checkDefinition(element, holder)
            }
        }
    }

    private fun checkScriptedVariable(element: ParadoxScriptScriptedVariable, holder: ProblemsHolder) {
        val name = element.name
        if (name.isNullOrEmpty()) return

        val recursions = mutableSetOf<PsiElement>()
        ParadoxRecursionManager.checkScriptedVariable(element, recursions)
        if (recursions.isEmpty()) return
        val description = ChronicleInspectionBundle.message("script.unsupportedRecursion.desc.1")
        val location = element.scriptedVariableName
        holder.registerProblem(location, description, NavigateToRecursionsFix(name, element, recursions))
    }

    private fun checkDefinition(element: ParadoxScriptProperty, holder: ProblemsHolder) {
        val definitionInfo = element.definitionInfo ?: return
        if (definitionInfo.name.isEmpty()) return // ignored for anonymous definitions
        if (definitionInfo.type != "scripted_trigger" && definitionInfo.type != "scripted_effect") return

        val recursions = mutableSetOf<PsiElement>()
        // NOTE 3.1.1 为了兼容间接递归检测，需要将 `ParadoxPsiMatchService.isDefinitionCall(element, re)` 改为 `re is ParadoxScriptPropertyKey`
        ParadoxRecursionManager.checkDefinition(element, recursions) { _, re -> re is ParadoxScriptPropertyKey }
        if (recursions.isEmpty()) return
        val description = when {
            definitionInfo.type == "scripted_trigger" -> ChronicleInspectionBundle.message("script.unsupportedRecursion.desc.2")
            definitionInfo.type == "scripted_effect" -> ChronicleInspectionBundle.message("script.unsupportedRecursion.desc.3")
            else -> return
        }
        val location = element.propertyKey
        holder.registerProblem(location, description, NavigateToRecursionsFix(definitionInfo.name, element, recursions))
    }
}
