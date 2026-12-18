package icu.windea.pls.lang.fixes.navigation

import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.inspections.ChronicleInspectionBundle
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.ParadoxGameTypeInfo
import icu.windea.pls.model.ParadoxModSource
import icu.windea.pls.model.ParadoxRootInfo
import icu.windea.pls.model.analysis.ParadoxRootMetadata
import icu.windea.pls.model.analysis.ParadoxRootMetadataInfo
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.nio.file.Path

/**
 * @see NavigateToRecursionsFix
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class NavigateToRecursionsFixTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections_localisation_csv")
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun popupMetadata_injectedAndMetadataBasedRoot() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        val injectedFile = myFixture.configureByText("test_l_english.yml", "l_english:\n KEY_A: \"A\"\n KEY_B: \"B\"")
        val propB = injectedFile.findElementAt(injectedFile.text.indexOf("KEY_B"))!!.parentOfType<ParadoxLocalisationProperty>(withSelf = true)!!
        val propA = injectedFile.findElementAt(injectedFile.text.indexOf("KEY_A"))!!.parentOfType<ParadoxLocalisationProperty>(withSelf = true)!!

        val fix = NavigateToRecursionsFix("KEY_A", propA, listOf(propB))
        assertEquals(ChronicleInspectionBundle.message("fix.navigateTo.recursions.name"), fix.text)
        assertEquals(ChronicleInspectionBundle.message("fix.navigateTo.recursions.popup.title", "KEY_A"), fix.getPopupTitle(myFixture.editor))
        assertEquals(ChronicleInspectionBundle.message("fix.navigate.popup.text.0", "KEY_A"), fix.getPopupText(myFixture.editor, propB))

        val modMetadata = object : ParadoxRootMetadata.Mod {
            override val name = "TestMod"
            override val version = "1.0"
            override val rootPath: Path = Path.of("test-mod")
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
        val modRootInfo = ParadoxRootInfo.Mod(injectedFile.virtualFile.parent, modMetadata)
        val modFile = myFixture.configureByText("mod_l_english.yml", "l_english:\n KEY_C: \"C\"")
        modFile.virtualFile.injectFileInfo(modRootInfo, "localisation/english/mod_l_english.yml")
        val propC = modFile.findElementAt(modFile.text.indexOf("KEY_C"))!!.parentOfType<ParadoxLocalisationProperty>(withSelf = true)!!

        assertEquals(
            ChronicleInspectionBundle.message("fix.navigate.popup.text.2", "KEY_A", "localisation/english/mod_l_english.yml", modRootInfo.qualifiedName),
            fix.getPopupText(myFixture.editor, propC),
        )
    }

    @Test
    fun invoke_singleRecursionInSameFile_movesCaret() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        val file = myFixture.configureByText("test_l_english.yml", "l_english:\n KEY_A: \"A\"\n KEY_B: \"B\"")
        val propA = file.findElementAt(file.text.indexOf("KEY_A"))!!.parentOfType<ParadoxLocalisationProperty>(withSelf = true)!!
        val propB = file.findElementAt(file.text.indexOf("KEY_B"))!!.parentOfType<ParadoxLocalisationProperty>(withSelf = true)!!

        val fix = NavigateToRecursionsFix("KEY_A", propA, listOf(propB))
        myFixture.editor.caretModel.moveToOffset(0)
        fix.invoke(project, file, myFixture.editor, propA, propA)

        val caretProp = myFixture.findElementAtCaret()?.parentOfType<ParadoxLocalisationProperty>(withSelf = true)
        assertSame(propB, caretProp)
    }
}
