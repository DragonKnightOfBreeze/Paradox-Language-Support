package icu.windea.pls.lang.codeInsight.hints

import com.intellij.codeInsight.hints.InlayHintsSink
import com.intellij.codeInsight.hints.SettingsKey
import com.intellij.codeInsight.hints.presentation.InlayPresentation
import com.intellij.openapi.editor.Editor
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.SyntaxTraverser
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.images.ImageContext
import icu.windea.pls.lang.psi.ParadoxFile
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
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
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.lang.reflect.Proxy
import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.io.path.extension
import kotlin.io.path.isDirectory
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readText

/**
 * 验证 `inlayProviders/` 下的预览目录、资源键与偏移锚点均与当前注册的内嵌提示 Provider 一致。
 */
@RunWith(Enclosed::class)
class ParadoxHintsPreviewResourcesTest {
    private companion object {
        val previewRoot: Path = Path.of("src/main/resources/inlayProviders")
        val pluginXml: Path = Path.of("src/main/resources/META-INF/chronicle-lang.xml")

        // 传统 `InlayHintsProvider` 不在 `codeInsight.declarativeInlayProvider` 注册项中，此处显式列出以与预览资源对齐
        fun createTraditionalProviders(): List<ParadoxHintsProvider> = listOf(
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
        )

        fun readRegisteredDeclarativeProviderIds(): Set<String> {
            val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(pluginXml.toFile())
            val nodes = doc.getElementsByTagName("codeInsight.declarativeInlayProvider")
            return buildSet {
                for (i in 0 until nodes.length) {
                    val id = nodes.item(i).attributes.getNamedItem("providerId")?.nodeValue
                    if (!id.isNullOrEmpty()) add(id)
                }
            }
        }

        fun loadProperties(path: Path): Properties {
            val props = Properties()
            Files.newBufferedReader(path, Charsets.UTF_8).use { props.load(it) }
            return props
        }
    }

    @RunWith(JUnit4::class)
    class ResourceStructureTest {
        @Test
        fun previewDirectories_matchAllRegisteredProviderIds() {
            val declarativeIds = readRegisteredDeclarativeProviderIds()
            val traditionalIds = createTraditionalProviders().map { it.key.id }.toSet()

            val allKnownIds = declarativeIds + traditionalIds
            val previewDirs = previewRoot.listDirectoryEntries()
                .filter { it.isDirectory() }
                .map { it.name }
                .toSet()

            // 静态校验预览目录与声明式/传统 Provider ID 一一对应，防止重命名后遗留孤儿目录或漏建目录
            val orphanedDirs = previewDirs - allKnownIds
            val missingDeclarativeDirs = declarativeIds - previewDirs
            val missingTraditionalDirs = traditionalIds - previewDirs
            assertTrue("Orphaned inlayProviders directories: $orphanedDirs", orphanedDirs.isEmpty())
            assertTrue("Missing declarative preview directories: $missingDeclarativeDirs", missingDeclarativeDirs.isEmpty())
            assertTrue("Missing traditional preview directories: $missingTraditionalDirs", missingTraditionalDirs.isEmpty())
        }

        @Test
        fun previewBundles_haveMatchingKeysValidOffsetsAndCoverAllTraditionalProviders() {
            // 静态校验中英键一致、键格式合法、值非空且 LF 归一化后不越界，但不验证偏移是否真正命中目标 PSI 锚点
            val enProps = loadProperties(previewRoot.resolve("preview.properties"))
            val zhProps = loadProperties(previewRoot.resolve("preview_zh.properties"))
            assertEquals("preview.properties and preview_zh.properties keys should match", enProps.stringPropertyNames(), zhProps.stringPropertyNames())

            val previewDirs = previewRoot.listDirectoryEntries()
                .filter { it.isDirectory() }
                .associateBy { it.name }
            val coveredTraditionalIds = mutableSetOf<String>()

            for (key in enProps.stringPropertyNames().sorted()) {
                val dotIndex = key.lastIndexOf('.')
                assertTrue("Invalid preview key format: $key", dotIndex > 0)
                val providerId = key.substring(0, dotIndex)
                val offset = key.substring(dotIndex + 1).toIntOrNull()
                assertTrue("Invalid preview offset in key: $key", offset != null && offset >= 0)
                assertTrue("Empty EN value for key: $key", !enProps.getProperty(key).isNullOrEmpty())
                assertTrue("Empty ZH value for key: $key", !zhProps.getProperty(key).isNullOrEmpty())

                val dir = previewDirs[providerId]
                assertTrue("Missing preview directory for key `$key`: $providerId", dir != null)
                val previewFile = dir!!.listDirectoryEntries().firstOrNull { Files.isRegularFile(it) }
                assertTrue("Missing preview file in directory: $providerId", previewFile != null)
                val normalizedText = previewFile!!.readText().replace("\r\n", "\n")
                assertTrue("Preview offset out of bounds for key `$key` (length=${normalizedText.length})", offset!! <= normalizedText.length)
                coveredTraditionalIds += providerId
            }

            val traditionalIds = createTraditionalProviders().map { it.key.id }.toSet()
            val missingEntries = traditionalIds - coveredTraditionalIds
            assertTrue("Traditional providers missing preview bundle entries: $missingEntries", missingEntries.isEmpty())
        }
    }

    @RunWith(JUnit4::class)
    @Suppress("UnstableApiUsage")
    class PreviewOffsetAnchorTest : BasePlatformTestCase(), ChronicleTestScope {
        @Before
        fun doSetUp() {
            // 预览图标通过 DDS ImageIO SPI 直接解码并带缓存，前置注册与清缓存以保证用例独立
            ImageContext.registerImageIOSpi()
            ParadoxHintsService.clearPreviewIconCacheForTests()
            markIntegrationTest()
        }

        @After
        fun doTearDown() = clearIntegrationTest()

        @Test
        fun previewDdsIconResource_decodesDirectlyWithRegisteredSpi() {
            val icon = ParadoxHintsService.loadPreviewIcon("/inlayProviders/travel_blessing.dds")
            assertTrue("Expected /inlayProviders/travel_blessing.dds to decode directly via DDS ImageIO SPI", icon != null)
            assertTrue("Expected positive icon dimensions, got ${icon!!.iconWidth}x${icon.iconHeight}", icon.iconWidth > 0 && icon.iconHeight > 0)
        }

        @Test
        fun preparePreview_marksFileAndRoutesCollectorToCollectForPreview() {
            markFileInfo(ParadoxGameType.Stellaris, "common/preview.txt")
            val psiFile = myFixture.configureByText("preview.txt", "key = value") as ParadoxFile
            var collectFromElementCalled = false
            var collectForPreviewCalled = false
            val provider = object : ParadoxHintsProvider() {
                override val name = "Test"
                override val description = "Test"
                override val key = SettingsKey<ParadoxHintsSettings>("test.hints.preview")

                override fun isAvailable(file: PsiFile, editor: Editor): Boolean = false

                context(context: ParadoxHintsContext)
                override fun collectFromElement(element: PsiElement, sink: InlayHintsSink) {
                    collectFromElementCalled = true
                }

                context(context: ParadoxHintsContext)
                override fun collectForPreview(element: PsiElement, sink: InlayHintsSink) {
                    collectForPreviewCalled = true
                }
            }
            val settings = provider.createSettings()
            val sink = Proxy.newProxyInstance(
                InlayHintsSink::class.java.classLoader,
                arrayOf(InlayHintsSink::class.java),
            ) { _, _, _ -> Unit } as InlayHintsSink

            assertTrue("Expected file not to be marked as preview initially", !ParadoxHintsService.isPreview(psiFile))
            assertTrue("Expected non-preview collector to respect isAvailable() == false", provider.getCollectorFor(psiFile, myFixture.editor, settings, sink) == null)

            provider.preparePreview(myFixture.editor, psiFile, settings)
            assertTrue("Expected preparePreview to mark file via userData", ParadoxHintsService.isPreview(psiFile))

            val collector = provider.getCollectorFor(psiFile, myFixture.editor, settings, sink)
            assertTrue("Expected preview collector to bypass isAvailable()", collector != null)
            collector!!.collect(psiFile, myFixture.editor, sink)
            assertTrue("Expected collectForPreview to be called", collectForPreviewCalled)
            assertTrue("Expected collectFromElement not to be called in preview mode", !collectFromElementCalled)
        }

        @Test
        fun previewBundleOffsets_matchExactPsiAnchorsCollectedForPreview() {
            // 动态校验 `preview.properties` 中每个偏移都能经 `preparePreview` → `getCollectorFor` → `collectForPreview` 实际收集到
            //  相比静态 `offset <= length` 检查，可捕获改写预览文件后的未越界偏移漂移以及 PSI 过滤条件失配
            //  注意：`fillPreview*` 本身按偏移反查 `preview.properties`，故本测试实际仅验证偏移落在候选 PSI 的 `endOffset` 集合内
            //  它不校验文案是否挂错同类型元素、`preview_zh.properties` 文案语义或真实 `collectFromElement` 条件
            val enProps = loadProperties(previewRoot.resolve("preview.properties"))
            val expectedOffsetsByProvider = enProps.stringPropertyNames()
                .groupBy(
                    keySelector = { it.substringBeforeLast('.') },
                    valueTransform = { it.substringAfterLast('.').toInt() },
                )
                .mapValues { it.value.toSet() }

            for (provider in createTraditionalProviders()) {
                val providerId = provider.key.id
                val dir = previewRoot.resolve(providerId)
                val previewFile = dir.listDirectoryEntries().first { Files.isRegularFile(it) }
                // 编辑器文档统一使用 LF，归一化后再比对 PSI `endOffset`，避免 CRLF 导致偏移错位
                val normalizedText = previewFile.readText().replace("\r\n", "\n")

                val virtualPath = when (previewFile.extension) {
                    "yml" -> "localisation/preview_l_english.yml"
                    "csv" -> "common/preview.csv"
                    else -> "common/preview.txt"
                }
                // 按扩展名挂载虚拟路径元数据；当前各 `collectForPreview` 仅做纯 PSI 类型判断，未消费 `fileInfo` 或 `gameType`
                markFileInfo(ParadoxGameType.Stellaris, virtualPath)
                val psiFile = myFixture.configureByText(previewFile.name, normalizedText)
                val collectedOffsets = mutableSetOf<Int>()
                // 用动态代理拦截 `addInlineElement`，仅记录真正产出了 `InlayPresentation` 的偏移
                val sink = Proxy.newProxyInstance(
                    InlayHintsSink::class.java.classLoader,
                    arrayOf(InlayHintsSink::class.java),
                ) { _, method, args ->
                    if (method.name == "addInlineElement" && args != null) {
                        val offset = args[0] as Int
                        val presentation = args.filterIsInstance<InlayPresentation>().firstOrNull()
                        if (presentation != null) collectedOffsets += offset
                    }
                    Unit
                } as InlayHintsSink
                val settings = provider.createSettings()
                provider.preparePreview(myFixture.editor, psiFile, settings)
                val collector = provider.getCollectorFor(psiFile, myFixture.editor, settings, sink)
                assertTrue("Expected preview collector for `$providerId`", collector != null)

                SyntaxTraverser.psiTraverser(psiFile).forEach { element ->
                    collector!!.collect(element, myFixture.editor, sink)
                }

                // 任一偏移未命中候选 PSI 的 `endOffset` 或未能成功构建 presentation 时，集合对比即会失败
                val expectedOffsets = expectedOffsetsByProvider[providerId].orEmpty()
                assertEquals(
                    "Preview offset anchors drifted for `$providerId` (${previewFile.name})",
                    expectedOffsets,
                    collectedOffsets,
                )
            }
        }
    }
}
