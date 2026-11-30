package icu.windea.pls.localisation.structureView

import com.intellij.ide.structureView.StructureViewModel
import com.intellij.ide.structureView.StructureViewTreeElement
import com.intellij.ide.structureView.TextEditorBasedStructureViewModel
import com.intellij.ide.util.treeView.smartTree.Sorter
import com.intellij.openapi.editor.Editor
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import icu.windea.pls.core.psi.PsiService
import icu.windea.pls.localisation.psi.ParadoxLocalisationFile
import icu.windea.pls.localisation.psi.ParadoxLocalisationLocale
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty
import icu.windea.pls.localisation.psi.ParadoxLocalisationPropertyList

class ParadoxLocalisationStructureViewModel(
    editor: Editor?,
    file: PsiFile,
) : TextEditorBasedStructureViewModel(editor, file), StructureViewModel.ElementInfoProvider, StructureViewModel.ExpandInfoProvider {
    private object Constants {
        val sorters = arrayOf(Sorter.ALPHA_SORTER)
    }

    override fun findAcceptableElement(element: PsiElement?): Any? {
        return PsiService.findAcceptableElementInStructureView(element, canAttachComments = true) { isSuitable(it) }
    }

    override fun isSuitable(element: PsiElement?): Boolean {
        return when (element) {
            is ParadoxLocalisationFile -> true
            is ParadoxLocalisationLocale -> true
            is ParadoxLocalisationPropertyList -> true
            is ParadoxLocalisationProperty -> true
            else -> false
        }
    }

    override fun getRoot() = ParadoxLocalisationFileTreeElement(psiFile as ParadoxLocalisationFile)

    override fun getSorters() = Constants.sorters

    override fun isAlwaysShowsPlus(element: StructureViewTreeElement) = isAutoExpandElement(element)

    override fun isAlwaysLeaf(element: StructureViewTreeElement) = false

    override fun isAutoExpand(element: StructureViewTreeElement) = isAutoExpandElement(element)

    override fun isSmartExpand() = false

    private fun isAutoExpandElement(element: StructureViewTreeElement): Boolean {
        return element is ParadoxLocalisationFileTreeElement || element is ParadoxLocalisationPropertyListTreeElement
    }
}
