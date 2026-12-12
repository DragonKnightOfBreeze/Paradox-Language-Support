package icu.windea.pls.lang.fixes.navigation

import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.inspections.ChronicleInspectionBundle
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.ParadoxGameTypeInfo
import icu.windea.pls.model.ParadoxModSource
import icu.windea.pls.model.ParadoxRootInfo
import icu.windea.pls.model.analysis.ParadoxRootMetadata
import icu.windea.pls.model.analysis.ParadoxRootMetadataInfo
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.script.psi.ParadoxScriptScriptedVariable
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.nio.file.Path

/**
 * @see NavigateToOverridingFilesFix
 * @see NavigateToOverridingDefinitionsFix
 * @see NavigateToOverridingScriptedVariablesFix
 * @see NavigateToOverridingDefineVariablesFix
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class NavigateToOverridingFixesTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections_localisation_csv")
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Setup Helpers

    private fun createModRootInfo(file: com.intellij.openapi.vfs.VirtualFile): ParadoxRootInfo.Mod {
        val metadata = object : ParadoxRootMetadata.Mod {
            override val name = "OverrideMod"
            override val version = "1.0"
            override val rootPath: Path = Path.of("override-mod")
            override val infoPath: Path? = null
            override val info: ParadoxRootMetadataInfo? = null
            override val infoPresentablePath: String? = null
            override val gameTypeInfo: ParadoxGameTypeInfo = ParadoxGameTypeInfo(ParadoxGameType.Stellaris) { "" }
            override val supportedVersion: String? = null
            override val picture: String? = null
            override val tags: Set<String> = emptySet()
            override val remoteId: String? = null
            override val source: ParadoxModSource = ParadoxModSource.Local
        }
        return ParadoxRootInfo.Mod(file.parent, metadata)
    }

    // endregion

    // region Overriding Fixes

    @Test
    fun overridingFilesFix_metadataAndNavigation() {
        val baseFile = myFixture.configureByText("base.txt", "a = 1")
        baseFile.virtualFile.injectFileInfo(ParadoxGameType.Stellaris, "common/test/base.txt")

        val modFile = myFixture.configureByText("override.txt", "a = 2")
        val modRootInfo = createModRootInfo(modFile.virtualFile)
        modFile.virtualFile.injectFileInfo(modRootInfo, "common/test/base.txt")

        val fix = NavigateToOverridingFilesFix("common/test/base.txt", baseFile, listOf(modFile))
        assertEquals(ChronicleInspectionBundle.message("fix.navigateTo.overridingFiles.name"), fix.text)
        assertEquals(ChronicleInspectionBundle.message("fix.navigateTo.overridingFiles.popup.title", "common/test/base.txt"), fix.getPopupTitle(myFixture.editor))
        assertEquals(ChronicleInspectionBundle.message("fix.navigate.popup.text.0", "common/test/base.txt"), fix.getPopupText(myFixture.editor, baseFile))
        assertEquals(
            ChronicleInspectionBundle.message("fix.navigate.popup.text.1", "common/test/base.txt", modRootInfo.qualifiedName),
            fix.getPopupText(myFixture.editor, modFile),
        )
        assertTrue(fix.isAvailable(project, baseFile, baseFile, baseFile))

        fix.invoke(project, baseFile, myFixture.editor, baseFile, baseFile)
    }

    @Test
    fun overridingDefinitionsFix_metadataAndCrossFileNavigation() {
        val baseFile = myFixture.configureByText("00_defs.txt", "my_def = {}")
        baseFile.virtualFile.injectFileInfo(ParadoxGameType.Stellaris, "common/test/00_defs.txt")
        val baseDef = baseFile.findElementAt(0)!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!

        val modFile = myFixture.configureByText("99_defs.txt", "my_def = {}")
        val modRootInfo = createModRootInfo(modFile.virtualFile)
        modFile.virtualFile.injectFileInfo(modRootInfo, "common/test/99_defs.txt")
        val modDef = modFile.findElementAt(0)!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!

        val fix = NavigateToOverridingDefinitionsFix("my_def", baseDef, listOf(modDef))
        assertEquals(ChronicleInspectionBundle.message("fix.navigateTo.overridingDefinitions.name"), fix.text)
        assertEquals(ChronicleInspectionBundle.message("fix.navigateTo.overridingDefinitions.popup.title", "my_def"), fix.getPopupTitle(myFixture.editor))
        assertEquals(ChronicleInspectionBundle.message("fix.navigate.popup.text.0", "my_def"), fix.getPopupText(myFixture.editor, baseDef))
        assertEquals(
            ChronicleInspectionBundle.message("fix.navigate.popup.text.2", "my_def", "common/test/99_defs.txt", modRootInfo.qualifiedName),
            fix.getPopupText(myFixture.editor, modDef),
        )

        fix.invoke(project, baseFile, myFixture.editor, baseDef, baseDef)
    }

    @Test
    fun overridingScriptedVariablesFix_metadata() {
        val baseFile = myFixture.configureByText("00_vars.txt", "@my_var = 1")
        baseFile.virtualFile.injectFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/00_vars.txt")
        val baseVar = baseFile.findElementAt(0)!!.parentOfType<ParadoxScriptScriptedVariable>(withSelf = true)!!

        val modFile = myFixture.configureByText("99_vars.txt", "@my_var = 2")
        val modRootInfo = createModRootInfo(modFile.virtualFile)
        modFile.virtualFile.injectFileInfo(modRootInfo, "common/scripted_variables/99_vars.txt")
        val modVar = modFile.findElementAt(0)!!.parentOfType<ParadoxScriptScriptedVariable>(withSelf = true)!!

        val fix = NavigateToOverridingScriptedVariablesFix("my_var", baseVar, listOf(modVar))
        assertEquals(ChronicleInspectionBundle.message("fix.navigateTo.overridingScriptedVariables.name"), fix.text)
        assertEquals(ChronicleInspectionBundle.message("fix.navigateTo.overridingScriptedVariables.popup.title", "my_var"), fix.getPopupTitle(myFixture.editor))
        assertEquals(ChronicleInspectionBundle.message("fix.navigate.popup.text.0", "my_var"), fix.getPopupText(myFixture.editor, baseVar))
        assertEquals(
            ChronicleInspectionBundle.message("fix.navigate.popup.text.2", "my_var", "common/scripted_variables/99_vars.txt", modRootInfo.qualifiedName),
            fix.getPopupText(myFixture.editor, modVar),
        )
    }

    @Test
    fun overridingDefineVariablesFix_metadata() {
        val baseFile = myFixture.configureByText("00_defines.txt", "NGroup = { MY_KEY = 1 }")
        baseFile.virtualFile.injectFileInfo(ParadoxGameType.Stellaris, "common/defines/00_defines.txt")
        val baseProp = baseFile.findElementAt(baseFile.text.indexOf("MY_KEY"))!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!

        val modFile = myFixture.configureByText("99_defines.txt", "NGroup = { MY_KEY = 2 }")
        val modRootInfo = createModRootInfo(modFile.virtualFile)
        modFile.virtualFile.injectFileInfo(modRootInfo, "common/defines/99_defines.txt")
        val modProp = modFile.findElementAt(modFile.text.indexOf("MY_KEY"))!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!

        val fix = NavigateToOverridingDefineVariablesFix("MY_KEY", baseProp, listOf(modProp))
        assertEquals(ChronicleInspectionBundle.message("fix.navigateTo.overridingDefineVariables.name"), fix.text)
        assertEquals(ChronicleInspectionBundle.message("fix.navigateTo.overridingDefineVariables.popup.title", "MY_KEY"), fix.getPopupTitle(myFixture.editor))
        assertEquals(ChronicleInspectionBundle.message("fix.navigate.popup.text.0", "MY_KEY"), fix.getPopupText(myFixture.editor, baseProp))
        assertEquals(
            ChronicleInspectionBundle.message("fix.navigate.popup.text.2", "MY_KEY", "common/defines/99_defines.txt", modRootInfo.qualifiedName),
            fix.getPopupText(myFixture.editor, modProp),
        )
    }

    // endregion
}
