package icu.windea.pls.lang.codeInsight.hints

import icu.windea.pls.lang.codeInsight.hints.csv.ParadoxComplexEnumValueHintTextHintsProvider as CsvComplexEnumValueHintTextHintsProvider
import icu.windea.pls.lang.codeInsight.hints.csv.ParadoxDefinitionReferenceHintTextHintsProvider as CsvDefinitionReferenceHintTextHintsProvider
import icu.windea.pls.lang.codeInsight.hints.csv.ParadoxDynamicValueHintTextHintsProvider as CsvDynamicValueHintTextHintsProvider
import icu.windea.pls.lang.codeInsight.hints.localisation.ParadoxLocalisationIconHintsProvider
import icu.windea.pls.lang.codeInsight.hints.localisation.ParadoxLocalisationReferenceHintsProvider as LocalisationReferenceHintsProvider
import icu.windea.pls.lang.codeInsight.hints.script.ParadoxComplexEnumValueHintTextHintsProvider
import icu.windea.pls.lang.codeInsight.hints.script.ParadoxDefinitionHintTextHintsProvider
import icu.windea.pls.lang.codeInsight.hints.script.ParadoxDefinitionReferenceHintTextHintsProvider
import icu.windea.pls.lang.codeInsight.hints.script.ParadoxDynamicValueHintTextHintsProvider
import icu.windea.pls.lang.codeInsight.hints.script.ParadoxLocalisationReferenceHintsProvider
import icu.windea.pls.lang.codeInsight.hints.script.ParadoxModifierIconHintsProvider
import icu.windea.pls.lang.codeInsight.hints.script.ParadoxModifierPresentableNameHintsProvider
import icu.windea.pls.lang.codeInsight.hints.script.ParadoxScopeContextInfoHintsProvider
import icu.windea.pls.lang.codeInsight.hints.script.ParadoxScriptedVariableHintTextHintsProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.io.path.isDirectory
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readText

/**
 * 验证 `inlayProviders/` 下的预览目录、资源键与偏移均与当前注册的内嵌提示 Provider ID 一致。
 */
class ParadoxHintsPreviewResourcesTest {
    private val previewRoot = Path.of("src/main/resources/inlayProviders")
    private val pluginXml = Path.of("src/main/resources/META-INF/chronicle-lang.xml")

    @Test
    fun previewDirectories_matchRegisteredProviderIds() {
        val declarativeIds = readRegisteredDeclarativeProviderIds()
        val traditionalIds = listOf(
            ParadoxScriptedVariableHintTextHintsProvider(),
            ParadoxDefinitionHintTextHintsProvider(),
            ParadoxDefinitionReferenceHintTextHintsProvider(),
            ParadoxLocalisationReferenceHintsProvider(),
            ParadoxModifierIconHintsProvider(),
            ParadoxModifierPresentableNameHintsProvider(),
            ParadoxComplexEnumValueHintTextHintsProvider(),
            ParadoxDynamicValueHintTextHintsProvider(),
            ParadoxScopeContextInfoHintsProvider(),
            ParadoxLocalisationIconHintsProvider(),
            LocalisationReferenceHintsProvider(),
            CsvDefinitionReferenceHintTextHintsProvider(),
            CsvComplexEnumValueHintTextHintsProvider(),
            CsvDynamicValueHintTextHintsProvider(),
        ).map { it.key.id }.toSet()

        val allKnownIds = declarativeIds + traditionalIds
        val previewDirs = previewRoot.listDirectoryEntries()
            .filter { it.isDirectory() }
            .map { it.name }
            .toSet()

        val orphanedDirs = previewDirs - allKnownIds
        assertTrue("Orphaned inlayProviders directories: $orphanedDirs", orphanedDirs.isEmpty())
        assertTrue("All declarative providers should have preview directories", (declarativeIds - previewDirs).isEmpty())
    }

    @Test
    fun previewBundles_haveMatchingKeysAndValidOffsets() {
        val enProps = loadProperties(previewRoot.resolve("preview.properties"))
        val zhProps = loadProperties(previewRoot.resolve("preview_zh.properties"))
        assertEquals("preview.properties and preview_zh.properties keys should match", enProps.stringPropertyNames(), zhProps.stringPropertyNames())

        val previewDirs = previewRoot.listDirectoryEntries()
            .filter { it.isDirectory() }
            .associateBy { it.name }

        for (key in enProps.stringPropertyNames().sorted()) {
            val dotIndex = key.lastIndexOf('.')
            assertTrue("Invalid preview key format: $key", dotIndex > 0)
            val providerId = key.substring(0, dotIndex)
            val offset = key.substring(dotIndex + 1).toIntOrNull()
            assertTrue("Invalid preview offset in key: $key", offset != null && offset >= 0)

            val dir = previewDirs[providerId]
            assertTrue("Missing preview directory for key `$key`: $providerId", dir != null)
            val previewFile = dir!!.listDirectoryEntries().firstOrNull { Files.isRegularFile(it) }
            assertTrue("Missing preview file in directory: $providerId", previewFile != null)
            val normalizedText = previewFile!!.readText().replace("\r\n", "\n")
            assertTrue("Preview offset out of bounds for key `$key` (length=${normalizedText.length})", offset!! <= normalizedText.length)
        }
    }

    private fun readRegisteredDeclarativeProviderIds(): Set<String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(pluginXml.toFile())
        val nodes = doc.getElementsByTagName("codeInsight.declarativeInlayProvider")
        return buildSet {
            for (i in 0 until nodes.length) {
                val id = nodes.item(i).attributes.getNamedItem("providerId")?.nodeValue
                if (!id.isNullOrEmpty()) add(id)
            }
        }
    }

    private fun loadProperties(path: Path): Properties {
        val props = Properties()
        Files.newBufferedReader(path, Charsets.UTF_8).use { props.load(it) }
        return props
    }
}
