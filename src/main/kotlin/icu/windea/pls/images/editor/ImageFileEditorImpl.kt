/*
 * Copyright 2004-2005 Alexey Efimov
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
// Modified by DragonKnightOfBreeze Windea, 2026 (Paradox Chronicle, GPL-3.0-or-later).
package icu.windea.pls.images.editor

import com.intellij.openapi.fileEditor.FileEditorState
import com.intellij.openapi.fileEditor.FileEditorStateLevel
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.util.UserDataHolderBase
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.util.EventDispatcher
import org.intellij.images.editor.ImageEditor
import org.intellij.images.editor.ImageFileEditor
import org.intellij.images.options.OptionsManager
import java.beans.PropertyChangeEvent
import java.beans.PropertyChangeListener
import javax.swing.JComponent

// org.intellij.images.editor.impl.ImageFileEditorImpl

class ImageFileEditorImpl(
    project: Project,
    file: VirtualFile
) : UserDataHolderBase(), ImageFileEditor, PropertyChangeListener {
    companion object {
        private const val NAME = "Chronicle.ImageFileEditor"
    }

    private val imageEditor = ImageEditorImpl(project, file)
    private val dispatcher = EventDispatcher.create(PropertyChangeListener::class.java)

    init {
        Disposer.register(this, imageEditor)

        // Set background and grid default options
        val options = OptionsManager.getInstance().options
        val editorOptions = options.editorOptions
        val gridOptions = editorOptions.gridOptions
        val transparencyChessboardOptions = editorOptions.transparencyChessboardOptions
        imageEditor.setGridVisible(gridOptions.isShowDefault)
        imageEditor.setTransparencyChessboardVisible(transparencyChessboardOptions.isShowDefault)

        imageEditor.component.imageComponent.addPropertyChangeListener(this)
    }

    override fun getComponent(): JComponent {
        return imageEditor.component
    }

    override fun getPreferredFocusedComponent(): JComponent {
        return imageEditor.contentComponent
    }

    override fun getName(): String {
        return NAME
    }

    override fun getState(level: FileEditorStateLevel): FileEditorState {
        val zoomModel = imageEditor.zoomModel
        return ImageFileEditorState(
            imageEditor.isTransparencyChessboardVisible,
            imageEditor.isGridVisible,
            zoomModel.zoomFactor,
            zoomModel.isZoomLevelChanged
        )
    }

    override fun setState(state: FileEditorState) {
        if (state is ImageFileEditorState) {
            val options = OptionsManager.getInstance().options
            val zoomOptions = options.editorOptions.zoomOptions
            val editorState = state
            val zoomModel = imageEditor.zoomModel
            imageEditor.isTransparencyChessboardVisible = editorState.isBackgroundVisible
            imageEditor.isGridVisible = editorState.isGridVisible
            if (editorState.isZoomFactorChanged || !zoomOptions.isSmartZooming) {
                zoomModel.zoomFactor = editorState.zoomFactor
            }
            zoomModel.isZoomLevelChanged = editorState.isZoomFactorChanged
        }
    }

    override fun isModified(): Boolean {
        return false
    }

    override fun isValid(): Boolean {
        return true
    }

    override fun addPropertyChangeListener(listener: PropertyChangeListener) {
        dispatcher.addListener(listener)
    }

    override fun removePropertyChangeListener(listener: PropertyChangeListener) {
        dispatcher.removeListener(listener)
    }

    override fun propertyChange(event: PropertyChangeEvent) {
        val editorEvent = PropertyChangeEvent(this, event.propertyName, event.oldValue, event.newValue)
        dispatcher.multicaster.propertyChange(editorEvent)
    }

    override fun dispose() {}

    override fun getImageEditor(): ImageEditor {
        return imageEditor
    }

    override fun getFile(): VirtualFile {
        return imageEditor.file
    }
}
