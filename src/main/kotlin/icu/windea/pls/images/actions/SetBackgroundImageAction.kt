// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
// Modified by DragonKnightOfBreeze Windea, 2026 (Paradox Chronicle, GPL-3.0-or-later).
package icu.windea.pls.images.actions

import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.project.DumbAwareAction
import icu.windea.pls.images.ImageService
import org.intellij.images.editor.actions.BackgroundImageDialog

// org.intellij.images.editor.actions.SetBackgroundImageAction

class SetBackgroundImageAction : DumbAwareAction() {
    override fun update(e: AnActionEvent) {
        val project = e.project
        val file = e.getData(CommonDataKeys.VIRTUAL_FILE)
        val image = file != null && ImageService.getInstance().isExtendedImageFileType(file.fileType)
        val visible = !e.isFromContextMenu || image
        e.presentation.isEnabled = project != null
        e.presentation.isVisible = visible
    }

    override fun getActionUpdateThread(): ActionUpdateThread {
        return ActionUpdateThread.BGT
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project
        if (project == null) return
        val file = e.getData(CommonDataKeys.VIRTUAL_FILE)
        val image = file != null && ImageService.getInstance().isExtendedImageFileType(file.fileType)
        val dialog = BackgroundImageDialog(project, if (image) file.path else null)
        dialog.showAndGet()
    }
}
