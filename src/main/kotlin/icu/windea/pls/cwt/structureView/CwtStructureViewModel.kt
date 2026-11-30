package icu.windea.pls.cwt.structureView

import com.intellij.ide.structureView.StructureViewModel
import com.intellij.ide.structureView.StructureViewTreeElement
import com.intellij.ide.structureView.TextEditorBasedStructureViewModel
import com.intellij.ide.util.treeView.smartTree.Sorter
import com.intellij.openapi.editor.Editor
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import icu.windea.pls.core.psi.PsiService
import icu.windea.pls.cwt.psi.CwtFile
import icu.windea.pls.cwt.psi.CwtProperty
import icu.windea.pls.cwt.psi.CwtValue
import icu.windea.pls.cwt.psi.isDirectValue

class CwtStructureViewModel(
    editor: Editor?,
    file: PsiFile
) : TextEditorBasedStructureViewModel(editor, file), StructureViewModel.ElementInfoProvider, StructureViewModel.ExpandInfoProvider {
    private object Constants {
        val sorters = arrayOf(Sorter.ALPHA_SORTER)
    }

    override fun findAcceptableElement(element: PsiElement?): Any? {
        return PsiService.findAcceptableElementInStructureView(element, canAttachComments = true) { isSuitable(it) }
    }

    override fun isSuitable(element: PsiElement?): Boolean {
        return when (element) {
            is CwtFile -> true
            is CwtProperty -> true
            is CwtValue -> element.isDirectValue()
            else -> false
        }
    }

    override fun getRoot(): CwtFileTreeElement {
        return CwtFileTreeElement(psiFile as CwtFile)
    }

    override fun getSorters() = Constants.sorters

    override fun isAlwaysShowsPlus(element: StructureViewTreeElement) = element is CwtFileTreeElement

    override fun isAlwaysLeaf(element: StructureViewTreeElement) = false

    override fun isAutoExpand(element: StructureViewTreeElement) = element is CwtFileTreeElement

    override fun isSmartExpand() = false
}
