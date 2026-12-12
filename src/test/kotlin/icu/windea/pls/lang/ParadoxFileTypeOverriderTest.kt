package icu.windea.pls.lang

import com.intellij.injected.editor.DocumentWindow
import com.intellij.injected.editor.VirtualFileWindow
import com.intellij.openapi.fileTypes.PlainTextFileType
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.VirtualFileWithoutContent
import com.intellij.testFramework.LightVirtualFile
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.csv.ParadoxCsvFileType
import icu.windea.pls.lang.analysis.ParadoxAnalysisInjectionManager
import icu.windea.pls.localisation.ParadoxLocalisationFileType
import icu.windea.pls.model.ParadoxFileGroup
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.ParadoxScriptFileType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxFileTypeOverrider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxFileTypeOverriderTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val overrider = ParadoxFileTypeOverrider()

    @Before
    fun doSetUp() {
        ParadoxAnalysisInjectionManager.useDefaultFileExtensions(false)
        markRootDirectory("features/vfs")
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Unsupported & Special VirtualFiles

    @Test
    fun getOverriddenFileType_directory_returnsNull() {
        val dir = myFixture.tempDirFixture.findOrCreateDir("some_dir")
        assertNull(overrider.getOverriddenFileType(dir))
    }

    @Test
    fun getOverriddenFileType_virtualFileWithoutContent_returnsNull() {
        val file = object : LightVirtualFile("test.txt", PlainTextFileType.INSTANCE, ""), VirtualFileWithoutContent {}
        file.injectFileInfo(ParadoxGameType.Stellaris, "common/traits/test.txt")

        assertNull(overrider.getOverriddenFileType(file))
    }

    @Test
    fun getOverriddenFileType_virtualFileWindow_withoutFileInfo_returnsNull() {
        val delegate = LightVirtualFile("host.md", "")
        val window = TestVirtualFileWindow("injected.txt", delegate)

        assertNull(overrider.getOverriddenFileType(window))
    }

    @Test
    fun getOverriddenFileType_virtualFileWindow_withFileInfo_returnsMappedFileType() {
        val delegate = LightVirtualFile("host.md", "")
        val scriptWindow = TestVirtualFileWindow("injected.txt", delegate)
        scriptWindow.injectFileInfo(ParadoxGameType.Stellaris, "common/traits/injected.txt", group = ParadoxFileGroup.Script)

        val locWindow = TestVirtualFileWindow("injected_l_english.yml", delegate)
        locWindow.injectFileInfo(ParadoxGameType.Stellaris, "localisation/injected_l_english.yml", group = ParadoxFileGroup.Localisation)

        assertSame(ParadoxScriptFileType, overrider.getOverriddenFileType(scriptWindow))
        assertSame(ParadoxLocalisationFileType, overrider.getOverriddenFileType(locWindow))
    }

    // endregion

    // region Extension & FileInfo Resolution

    @Test
    fun getOverriddenFileType_unsupportedExtension_returnsNull() {
        val file = LightVirtualFile("notes.md", "# title")
        file.injectFileInfo(ParadoxGameType.Stellaris, "notes.md", group = ParadoxFileGroup.Other)

        assertNull(overrider.getOverriddenFileType(file))
    }

    @Test
    fun getOverriddenFileType_supportedExtensionWithoutFileInfo_returnsNullWhenDefaultExtensionsDisabled() {
        val scriptFile = LightVirtualFile("00_traits.txt", "trait = {}")
        val locFile = LightVirtualFile("test_l_english.yml", "l_english:")
        val csvFile = LightVirtualFile("test.csv", "a;b")

        assertNull(overrider.getOverriddenFileType(scriptFile))
        assertNull(overrider.getOverriddenFileType(locFile))
        assertNull(overrider.getOverriddenFileType(csvFile))
    }

    @Test
    fun getOverriddenFileType_supportedExtensionsWithFileInfo_returnsExpectedFileTypes() {
        val scriptFile = LightVirtualFile("00_traits.txt", "trait = {}")
        scriptFile.injectFileInfo(ParadoxGameType.Stellaris, "common/traits/00_traits.txt", group = ParadoxFileGroup.Script)

        val modFile = LightVirtualFile("descriptor.mod", "name = \"mod\"")
        modFile.injectFileInfo(ParadoxGameType.Stellaris, "descriptor.mod", group = ParadoxFileGroup.ModDescriptor)

        val locFile = LightVirtualFile("test_l_english.yml", "l_english:")
        locFile.injectFileInfo(ParadoxGameType.Stellaris, "localisation/test_l_english.yml", group = ParadoxFileGroup.Localisation)

        val csvFile = LightVirtualFile("test.csv", "a;b")
        csvFile.injectFileInfo(ParadoxGameType.Stellaris, "common/test.csv", group = ParadoxFileGroup.Csv)

        assertSame(ParadoxScriptFileType, overrider.getOverriddenFileType(scriptFile))
        assertSame(ParadoxScriptFileType, overrider.getOverriddenFileType(modFile))
        assertSame(ParadoxLocalisationFileType, overrider.getOverriddenFileType(locFile))
        assertSame(ParadoxCsvFileType, overrider.getOverriddenFileType(csvFile))
    }

    @Test
    fun getOverriddenFileType_defaultFileExtensionsEnabled_overridesByExtensionWithoutFileInfo() {
        ParadoxAnalysisInjectionManager.useDefaultFileExtensions(true)

        val scriptFile = LightVirtualFile("00_traits.txt", "trait = {}")
        val locFile = LightVirtualFile("test_l_english.yml", "l_english:")
        val csvFile = LightVirtualFile("test.csv", "a;b")
        val otherFile = LightVirtualFile("readme.md", "hello")

        assertSame(ParadoxScriptFileType, overrider.getOverriddenFileType(scriptFile))
        assertSame(ParadoxLocalisationFileType, overrider.getOverriddenFileType(locFile))
        assertSame(ParadoxCsvFileType, overrider.getOverriddenFileType(csvFile))
        assertNull(overrider.getOverriddenFileType(otherFile))
    }

    // endregion

    private class TestVirtualFileWindow(
        name: String,
        private val delegateFile: VirtualFile,
    ) : LightVirtualFile(name, ""), VirtualFileWindow {
        override fun getDelegate(): VirtualFile = delegateFile
        override fun getDocumentWindow(): DocumentWindow = throw UnsupportedOperationException()
        override fun isValid(): Boolean = true
    }
}
