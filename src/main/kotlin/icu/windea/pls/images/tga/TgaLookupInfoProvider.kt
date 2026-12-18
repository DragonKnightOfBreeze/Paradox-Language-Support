/*
 * Copyright 2000-2014 JetBrains s.r.o.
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
package icu.windea.pls.images.tga

import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Couple
import com.intellij.openapi.util.Pair
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.file.FileLookupInfoProvider

// org.intellij.images.completion.ImageLookupInfoProvider

class TgaLookupInfoProvider : FileLookupInfoProvider() {
    private val fileTypes = arrayOf(TgaFileType)

    override fun getFileTypes() = fileTypes

    override fun getLookupInfo(file: VirtualFile, project: Project?): Pair<String, String>? {
        if (project == null) return null
        val metadata = TgaMetadataIndex.getInstance().getMetadata(file, project) ?: return null
        return Couple.of(file.name, "${metadata.width}x${metadata.height}")
    }
}

