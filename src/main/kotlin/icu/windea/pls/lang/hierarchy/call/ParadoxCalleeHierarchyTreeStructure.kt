package icu.windea.pls.lang.hierarchy.call

import com.intellij.ide.hierarchy.HierarchyNodeDescriptor
import com.intellij.ide.hierarchy.HierarchyTreeStructure
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiRecursiveElementWalkingVisitor
import com.intellij.psi.PsiReference
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.ui.tree.LeafState
import icu.windea.pls.base.settings.ChronicleSettings
import icu.windea.pls.core.collections.toArray
import icu.windea.pls.lang.definitionInfo
import icu.windea.pls.lang.psi.ParadoxDefinitionElement
import icu.windea.pls.lang.psi.ParadoxScriptedVariableReference
import icu.windea.pls.lang.psi.isComplexExpression
import icu.windea.pls.lang.resolve.ParadoxInlineService
import icu.windea.pls.lang.search.scope.ParadoxSearchScopeTypes
import icu.windea.pls.lang.selectFile
import icu.windea.pls.localisation.ParadoxLocalisationLanguage
import icu.windea.pls.localisation.psi.ParadoxLocalisationExpressionElement
import icu.windea.pls.localisation.psi.ParadoxLocalisationParameter
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty
import icu.windea.pls.localisation.psi.ParadoxLocalisationPsiService
import icu.windea.pls.model.ParadoxDefinitionInfo
import icu.windea.pls.model.constraints.ParadoxReferenceConstraint
import icu.windea.pls.script.ParadoxScriptLanguage
import icu.windea.pls.script.psi.ParadoxScriptExpressionElement
import icu.windea.pls.script.psi.ParadoxScriptInlineMath
import icu.windea.pls.script.psi.ParadoxScriptMember
import icu.windea.pls.script.psi.ParadoxScriptPsiService
import icu.windea.pls.script.psi.ParadoxScriptScriptedVariable
import icu.windea.pls.script.psi.isDataExpression

// com.intellij.ide.hierarchy.call.CallerMethodsTreeStructure

class ParadoxCalleeHierarchyTreeStructure(
    project: Project,
    baseDescriptor: ParadoxCallHierarchyNodeDescriptor,
    val baseDefinitionInfo: ParadoxDefinitionInfo?
) : HierarchyTreeStructure(project, baseDescriptor) {
    override fun buildChildren(descriptor: HierarchyNodeDescriptor): Array<out HierarchyNodeDescriptor> {
        descriptor as ParadoxCallHierarchyNodeDescriptor
        val element = descriptor.psiElement ?: return HierarchyNodeDescriptor.EMPTY_ARRAY
        val descriptors = mutableMapOf<String, ParadoxCallHierarchyNodeDescriptor>()
        when {
            element is ParadoxDefinitionElement -> {
                searchElement(element, descriptor, descriptors)
            }
            element is ParadoxLocalisationProperty -> {
                searchElement(element, descriptor, descriptors)
            }
        }
        return descriptors.values.toArray(HierarchyNodeDescriptor.EMPTY_ARRAY)
    }

    private fun searchElement(element: PsiElement, descriptor: HierarchyNodeDescriptor, descriptors: MutableMap<String, ParadoxCallHierarchyNodeDescriptor>) {
        val hierarchySettings = ChronicleSettings.getInstance().state.hierarchy
        val scopeType = getHierarchySettings().scopeType
        val scope = ParadoxSearchScopeTypes.get(scopeType).getGlobalSearchScope(myProject, element)
            ?: GlobalSearchScope.allScope(myProject)
        element.acceptChildren(object : PsiRecursiveElementWalkingVisitor() {
            var inInlineMath = false

            override fun visitElement(element: PsiElement) {
                // 兼容向下内联的情况（即使内联后为自身，或者出现递归）
                run {
                    if (element !is ParadoxScriptMember) return@run
                    val inlined = ParadoxInlineService.getInlinedElement(element) ?: return@run
                    searchElement(inlined, descriptor, descriptors)
                    return
                }

                when {
                    element is ParadoxScriptedVariableReference -> {
                        addDescriptor(element) // scripted variable
                    }
                    element is ParadoxScriptExpressionElement && element.isDataExpression() -> {
                        addDescriptor(element) // definition | localisation
                    }
                    element is ParadoxLocalisationExpressionElement && element.isComplexExpression() -> {
                        addDescriptor(element) // definition | localisation
                    }
                    element is ParadoxLocalisationParameter -> {
                        addDescriptor(element) // localisation
                    }
                }
                if (element is ParadoxScriptInlineMath) {
                    inInlineMath = true
                }
                val canWalkChildren = when (element.language) {
                    ParadoxScriptLanguage -> inInlineMath || ParadoxScriptPsiService.isStrictMemberContext(element)
                    ParadoxLocalisationLanguage -> ParadoxLocalisationPsiService.isStrictRichTextContext(element)
                    else -> false
                }
                if (!canWalkChildren) return // optimize
                super.visitElement(element)
            }

            override fun elementFinished(element: PsiElement?) {
                if (element is ParadoxScriptInlineMath) {
                    inInlineMath = false
                }
            }

            private fun addDescriptor(element: PsiElement) {
                ProgressManager.checkCanceled()
                val references = element.references
                if (references.isEmpty()) return
                for (reference in references) {
                    var canResolve = false
                    canResolve = canResolve || (ParadoxReferenceConstraint.ScriptedVariable.canResolve(reference) && hierarchySettings.showScriptedVariablesInCallHierarchy)
                    canResolve = canResolve || (ParadoxReferenceConstraint.Definition.canResolve(reference) && hierarchySettings.showDefinitionsInCallHierarchy)
                    canResolve = canResolve || (ParadoxReferenceConstraint.Localisation.canResolve(reference) && hierarchySettings.showLocalisationsInCallHierarchy)
                    if (!canResolve) continue

                    processReference(reference, scope, descriptor, descriptors, hierarchySettings)
                }
            }
        })
    }

    private fun processReference(
        reference: PsiReference,
        scope: GlobalSearchScope,
        descriptor: HierarchyNodeDescriptor,
        descriptors: MutableMap<String, ParadoxCallHierarchyNodeDescriptor>,
        settings: ChronicleSettings.HierarchyState
    ) {
        val resolved = reference.resolve()
        when (resolved) {
            is ParadoxScriptScriptedVariable -> {
                if (!settings.showScriptedVariablesInCallHierarchy) return // 不显示
                val key = "sv:${resolved.name}"
                if (descriptors.containsKey(key)) return // 去重
                val resolvedFile = selectFile(resolved)
                if (resolvedFile != null && !scope.contains(resolvedFile)) return
                ProgressManager.checkCanceled()
                synchronized(descriptors) {
                    descriptors.put(key, ParadoxCallHierarchyNodeDescriptor(myProject, descriptor, resolved, false, false))
                }
            }
            is ParadoxDefinitionElement -> {
                if (!settings.showDefinitionsInCallHierarchy) return // 不显示
                val definitionInfo = resolved.definitionInfo ?: return
                if (!settings.showDefinitionsInCallHierarchyByBindings(baseDefinitionInfo, definitionInfo)) return // 不显示
                val key = "d:${definitionInfo.name}: ${definitionInfo.type}"
                if (descriptors.containsKey(key)) return // 去重
                val resolvedFile = selectFile(resolved)
                if (resolvedFile != null && !scope.contains(resolvedFile)) return
                ProgressManager.checkCanceled()
                synchronized(descriptors) {
                    descriptors.put(key, ParadoxCallHierarchyNodeDescriptor(myProject, descriptor, resolved, false, false))
                }
            }
            is ParadoxLocalisationProperty -> {
                if (!settings.showLocalisationsInCallHierarchy) return // 不显示
                val localisationType = resolved.type
                if (localisationType == null) return
                val key = "l:${resolved.name}"
                if (descriptors.containsKey(key)) return // 去重
                val resolvedFile = selectFile(resolved)
                if (resolvedFile != null && !scope.contains(resolvedFile)) return
                ProgressManager.checkCanceled()
                synchronized(descriptors) {
                    descriptors.put(key, ParadoxCallHierarchyNodeDescriptor(myProject, descriptor, resolved, false, false))
                }
            }
        }
    }

    override fun getLeafState(element: Any) = LeafState.ASYNC

    private fun getHierarchySettings() = ParadoxCallHierarchyBrowserSettings.getInstance(myProject)
}
