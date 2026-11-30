package icu.windea.pls.script.structureView

import com.intellij.ide.structureView.StructureViewModel
import com.intellij.ide.structureView.StructureViewTreeElement
import com.intellij.ide.structureView.TextEditorBasedStructureViewModel
import com.intellij.ide.util.treeView.smartTree.Grouper
import com.intellij.ide.util.treeView.smartTree.Sorter
import com.intellij.openapi.editor.Editor
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import icu.windea.pls.core.psi.PsiService
import icu.windea.pls.script.psi.ParadoxScriptConditionalBlock
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.script.psi.ParadoxScriptScriptedVariable
import icu.windea.pls.script.psi.ParadoxScriptValue
import icu.windea.pls.script.psi.isDirectValue
import icu.windea.pls.script.structureView.ParadoxScriptStructureFilters.*

class ParadoxScriptStructureViewModel(
    editor: Editor?,
    file: PsiFile,
) : TextEditorBasedStructureViewModel(editor, file), StructureViewModel.ElementInfoProvider, StructureViewModel.ExpandInfoProvider {
    private object Constants {
        val groups = Grouper.EMPTY_ARRAY
        val sorters = arrayOf(Sorter.ALPHA_SORTER)
        val filters = arrayOf(VariablesFilter, DefinitionsFilter, PropertiesFilter, ValuesFilter)
    }

    override fun findAcceptableElement(element: PsiElement?): Any? {
        return PsiService.findAcceptableElementInStructureView(element, canAttachComments = true) { isSuitable(it) }
    }

    override fun isSuitable(element: PsiElement?): Boolean {
        return when (element) {
            is ParadoxScriptFile -> true
            is ParadoxScriptProperty -> true
            is ParadoxScriptValue -> element.isDirectValue()
            is ParadoxScriptScriptedVariable -> true
            is ParadoxScriptConditionalBlock -> true
            else -> false
        }
    }

    override fun getRoot() = ParadoxScriptFileTreeElement(psiFile as ParadoxScriptFile)

    override fun getGroupers() = Constants.groups

    override fun getSorters() = Constants.sorters

    override fun getFilters() = Constants.filters

    override fun isAlwaysShowsPlus(element: StructureViewTreeElement) = element is ParadoxScriptFileTreeElement

    override fun isAlwaysLeaf(element: StructureViewTreeElement) = false

    override fun isAutoExpand(element: StructureViewTreeElement) = element is ParadoxScriptFileTreeElement

    override fun isSmartExpand() = false

    // do not expand definitions at top level by default
    @Suppress("UnstableApiUsage")
    override fun getMinimumAutoExpandDepth() = 1
}
