// Copyright 2000-2024 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
// Modified by DragonKnightOfBreeze Windea, 2026 (Paradox Chronicle, GPL-3.0-or-later).
package icu.windea.pls.images.dds

import com.intellij.icons.AllIcons
import com.intellij.openapi.fileTypes.UserBinaryFileType
import icu.windea.pls.ChronicleBundle

// org.intellij.images.fileTypes.impl.ImageFileType

object DdsFileType : UserBinaryFileType() {
    override fun getName() = "DDS"

    override fun getDefaultExtension(): String = "dds"

    override fun getDisplayName() = ChronicleBundle.message("filetype.dds.display.name")

    override fun getDescription() = ChronicleBundle.message("filetype.dds.description")

    override fun getIcon() = AllIcons.FileTypes.Image

    val contentTypeString get() = "description=${description};file_extensions=${defaultExtension}"
}
