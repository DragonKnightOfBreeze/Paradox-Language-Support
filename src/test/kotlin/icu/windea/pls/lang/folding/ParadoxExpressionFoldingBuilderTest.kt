package icu.windea.pls.lang.folding

import com.intellij.lang.ASTNode
import com.intellij.openapi.editor.FoldingGroup
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.config.config.internal.CwtFoldingSettingsConfig
import icu.windea.pls.core.collections.CaseInsensitiveStringKeyMap
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxExpressionFoldingBuilder
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxExpressionFoldingBuilderTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private class TestExpressionFoldingBuilder(
        private val groupNameValue: String,
    ) : ParadoxExpressionFoldingBuilder() {
        private val group = FoldingGroup.newGroup(groupNameValue)
        override fun getGroupName() = groupNameValue
        override fun getFoldingGroup() = group
        override fun getPlaceholderText(node: ASTNode) = ""
        override fun isCollapsedByDefault(node: ASTNode) = false
    }

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/folding")
        markConfigDirectory("features/folding/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun buildFoldRegions_quickMode_returnsEmpty() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_effects/eff.txt")
        myFixture.configureByText("eff.txt", "eff_1 = {\n    set_variable = { which = foo value = 1 }\n}")
        val builder = TestExpressionFoldingBuilder("variable_operation_expressions")

        val descriptors = builder.buildFoldRegions(myFixture.file, myFixture.editor.document, true)
        assertTrue(descriptors.isEmpty())
    }

    @Test
    fun buildFoldRegions_nonScriptFileOrUnknownGroup_returnsEmpty() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml", "l_english:\n KEY:0 \"val\"")
        val builder = TestExpressionFoldingBuilder("variable_operation_expressions")
        assertTrue(builder.buildFoldRegions(myFixture.file, myFixture.editor.document, false).isEmpty())

        markFileInfo(ParadoxGameType.Stellaris, "common/test_effects/eff.txt")
        myFixture.configureByText("eff.txt", "eff_1 = {\n    set_variable = { which = foo value = 1 }\n}")
        val missingGroupBuilder = TestExpressionFoldingBuilder("non_existent_group")
        assertTrue(missingGroupBuilder.buildFoldRegions(myFixture.file, myFixture.editor.document, false).isEmpty())
    }

    @Test
    fun buildFoldRegions_singleKeyPropertyValue_foldsPrefixAroundKeptValue() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val groupKey = "test_single_key_group"
        val map = CaseInsensitiveStringKeyMap<CwtFoldingSettingsConfig>()
        map["plain_prop"] = CwtFoldingSettingsConfig("plain_prop", key = "val", keys = null, placeholder = "val = \$val$")
        configGroup.initializer.foldingSettings[groupKey] = map
        try {
            markFileInfo(ParadoxGameType.Stellaris, "common/test_effects/eff.txt")
            myFixture.configureByText("eff.txt", "eff_1 = {\n    plain_prop = 42\n}")
            IndexingTestUtil.waitUntilIndexesAreReady(project)

            val builder = TestExpressionFoldingBuilder(groupKey)
            val descriptors = builder.buildFoldRegions(myFixture.file, myFixture.editor.document, false)
            assertEquals(1, descriptors.size)
            assertEquals("val = ", descriptors[0].placeholderText)
            assertEquals("plain_prop = ", myFixture.editor.document.getText(descriptors[0].range))
        } finally {
            configGroup.initializer.foldingSettings.remove(groupKey)
        }
    }

    @Test
    fun buildFoldRegions_mismatchedKeyOrderOrUnmatchedConfig_returnsEmpty() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_effects/eff.txt")
        myFixture.configureByText(
            "eff.txt",
            """
            eff_1 = {
                set_variable = { value = 1 which = foo }
                unmatched_prop = {
                    set_variable = { which = foo value = 1 }
                }
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val builder = TestExpressionFoldingBuilder("variable_operation_expressions")
        val descriptors = builder.buildFoldRegions(myFixture.file, myFixture.editor.document, false)
        assertTrue(descriptors.isEmpty())
    }
}
