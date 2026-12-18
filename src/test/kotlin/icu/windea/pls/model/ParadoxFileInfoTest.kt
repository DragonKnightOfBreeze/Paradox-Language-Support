package icu.windea.pls.model

import com.intellij.testFramework.LightVirtualFile
import icu.windea.pls.core.util.DefaultStrings
import icu.windea.pls.model.paths.ParadoxPath
import org.junit.Assert
import org.junit.Test

/**
 * @see ParadoxFileInfo
 * @see ParadoxRootInfo
 */
class ParadoxFileInfoTest {
    @Test
    fun isPossible_checksFileExtensionMatchingGroup() {
        val rootInfo = ParadoxRootInfo.Injected(gameType = ParadoxGameType.Stellaris)
        val scriptInfo = ParadoxFileInfo.Default(
            path = ParadoxPath.resolve("common/test.txt"),
            entry = "",
            group = ParadoxFileGroup.Script,
            rootInfo = rootInfo,
        )
        Assert.assertTrue(scriptInfo.isPossible(LightVirtualFile("another.gui")))
        Assert.assertFalse(scriptInfo.isPossible(LightVirtualFile("another.yml")))
    }

    @Test
    fun isTopFromRoot_requiresEmptyEntryAndLengthAtMostOne() {
        val rootInfo = ParadoxRootInfo.Injected(gameType = ParadoxGameType.Stellaris)
        val top = ParadoxFileInfo.Default(ParadoxPath.resolve("descriptor.mod"), "", ParadoxFileGroup.ModDescriptor, rootInfo)
        val nested = ParadoxFileInfo.Default(ParadoxPath.resolve("common/test.txt"), "", ParadoxFileGroup.Script, rootInfo)
        val nonEmptyEntry = ParadoxFileInfo.Default(ParadoxPath.resolve("descriptor.mod"), "game", ParadoxFileGroup.ModDescriptor, rootInfo)

        Assert.assertTrue(top.isTopFromRoot())
        Assert.assertFalse(nested.isTopFromRoot())
        Assert.assertFalse(nonEmptyEntry.isTopFromRoot())
    }

    @Test
    fun inMainEntry_and_isValid_withInjectedRootInfo() {
        val rootInfo = ParadoxRootInfo.Injected(gameType = ParadoxGameType.Stellaris, gameVersion = "3.14")
        val fileInfo = ParadoxFileInfo.Default(ParadoxPath.resolve("common/test.txt"), "", ParadoxFileGroup.Script, rootInfo)

        Assert.assertEquals(ParadoxGameType.Stellaris, fileInfo.gameType)
        Assert.assertEquals("3.14", fileInfo.gameVersion)
        Assert.assertEquals(DefaultStrings.injected, rootInfo.qualifiedName)
        Assert.assertTrue(fileInfo.inMainEntry())
        Assert.assertFalse(fileInfo.inExtraEntry())
        Assert.assertTrue(fileInfo.inMainOrExtraEntry())
        Assert.assertTrue(fileInfo.isValid())

        fileInfo.invalidate()
        Assert.assertFalse(fileInfo.isValid())
        Assert.assertTrue(rootInfo.isValid())
    }
}
