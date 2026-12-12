package icu.windea.pls.lang.folding

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.base.settings.ChronicleSettings
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxScriptedVariableReferenceFoldingBuilder
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxScriptedVariableReferenceFoldingBuilderTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/folding")
        markConfigDirectory("features/folding/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Settings Guard & Script Folding

    @Test
    fun buildFoldRegions_disabledInSettings_returnsEmpty() {
        val folding = ChronicleSettings.getInstance().state.folding
        val prev = folding.scriptedVariableReferences
        try {
            folding.scriptedVariableReferences = false
            markFileInfo(ParadoxGameType.Stellaris, "common/test_effects/vars.txt")
            myFixture.configureByText("vars.txt", "@my_var = 10\neff = {\n    a = @my_var\n}")
            IndexingTestUtil.waitUntilIndexesAreReady(project)

            val builder = ParadoxScriptedVariableReferenceFoldingBuilder()
            val descriptors = builder.buildFoldRegions(myFixture.file, myFixture.editor.document, false)
            assertTrue(descriptors.isEmpty())
        } finally {
            folding.scriptedVariableReferences = prev
        }
    }

    @Test
    fun buildFoldRegions_inScriptAndInlineMath_foldsWithResolvedValue() {
        val folding = ChronicleSettings.getInstance().state.folding
        val prevEnabled = folding.scriptedVariableReferences
        val prevByDefault = folding.scriptedVariableReferencesByDefault
        try {
            folding.scriptedVariableReferences = true
            folding.scriptedVariableReferencesByDefault = true
            markFileInfo(ParadoxGameType.Stellaris, "common/test_effects/vars.txt")
            myFixture.configureByText(
                "vars.txt",
                """
                @base_val = 42
                eff = {
                    prop = @base_val
                    math = @[ base_val + 1 ]
                    unresolved = @missing_var
                }
                """.trimIndent(),
            )
            IndexingTestUtil.waitUntilIndexesAreReady(project)

            val builder = ParadoxScriptedVariableReferenceFoldingBuilder()
            val descriptors = builder.buildFoldRegions(myFixture.file, myFixture.editor.document, false)
            assertEquals(2, descriptors.size)
            assertTrue(descriptors.all { it.placeholderText == "42" })
            assertEquals(listOf("@base_val", "base_val"), descriptors.map { it.element.text })
            assertTrue(builder.isCollapsedByDefault(descriptors.first().element))
        } finally {
            folding.scriptedVariableReferences = prevEnabled
            folding.scriptedVariableReferencesByDefault = prevByDefault
        }
    }

    // endregion

    // region Localisation Folding

    @Test
    fun buildFoldRegions_inLocalisation_foldsWithResolvedValue() {
        val folding = ChronicleSettings.getInstance().state.folding
        val prevEnabled = folding.scriptedVariableReferences
        val prevByDefault = folding.scriptedVariableReferencesByDefault
        try {
            folding.scriptedVariableReferences = true
            folding.scriptedVariableReferencesByDefault = false
            markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/vars.txt")
            myFixture.configureByText("vars.txt", "@loc_num = 99")
            IndexingTestUtil.waitUntilIndexesAreReady(project)

            markFileInfo(ParadoxGameType.Stellaris, "localisation/test_l_english.yml")
            myFixture.configureByText(
                "test_l_english.yml",
                """
                l_english:
                 KEY:0 "Value: $@loc_num$"
                """.trimIndent(),
            )
            IndexingTestUtil.waitUntilIndexesAreReady(project)

            val builder = ParadoxScriptedVariableReferenceFoldingBuilder()
            val descriptors = builder.buildFoldRegions(myFixture.file, myFixture.editor.document, false)
            assertEquals(1, descriptors.size)
            val descriptor = descriptors.single()
            assertEquals("@loc_num", descriptor.element.text)
            assertEquals("99", descriptor.placeholderText)
            assertFalse(builder.isCollapsedByDefault(descriptor.element))
        } finally {
            folding.scriptedVariableReferences = prevEnabled
            folding.scriptedVariableReferencesByDefault = prevByDefault
        }
    }

    // endregion
}
