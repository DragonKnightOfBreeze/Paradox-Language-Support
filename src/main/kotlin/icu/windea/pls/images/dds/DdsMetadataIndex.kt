// Copyright 2000-2024 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
// Modified by DragonKnightOfBreeze Windea, 2026 (Paradox Chronicle, GPL-3.0-or-later).
package icu.windea.pls.images.dds

import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.registry.Registry
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.util.gist.GistManager
import com.intellij.util.gist.VirtualFileGist
import com.intellij.util.io.DataExternalizer
import icu.windea.pls.core.util.io.readIntFast
import icu.windea.pls.core.util.io.readUTFFast
import icu.windea.pls.core.util.io.writeIntFast
import icu.windea.pls.core.util.io.writeUTFFast
import java.io.DataInput
import java.io.DataOutput

// org.intellij.images.index.ImageInfoIndex

@Service
class DdsMetadataIndex {
    private val valueExternalizer: DataExternalizer<DdsMetadata> = object : DataExternalizer<DdsMetadata> {
        override fun save(storage: DataOutput, metadata: DdsMetadata) {
            storage.writeIntFast(metadata.width)
            storage.writeIntFast(metadata.height)
            storage.writeUTFFast(metadata.format)
        }

        override fun read(storage: DataInput): DdsMetadata {
            return DdsMetadata(
                width = storage.readIntFast(),
                height = storage.readIntFast(),
                format = storage.readUTFFast(),
            )
        }
    }

    private val gist: VirtualFileGist<DdsMetadata> by lazy {
        GistManager.getInstance().newVirtualFileGist("DdsMetadata", 5, valueExternalizer) c@{ _, file ->
            if (!file.isInLocalFileSystem) return@c null
            if (file.fileType !== DdsFileType) return@c null
            if (file.length > Registry.get("ide.index.image.max.size").asDouble() * 1024 * 1024) return@c null
            DdsMetadataReader.readOrNull(file)
        }
    }

    fun getMetadata(file: VirtualFile, project: Project): DdsMetadata? {
        return gist.getFileData(project, file)
    }

    companion object {
        @JvmStatic
        fun getInstance(): DdsMetadataIndex = service()
    }
}
