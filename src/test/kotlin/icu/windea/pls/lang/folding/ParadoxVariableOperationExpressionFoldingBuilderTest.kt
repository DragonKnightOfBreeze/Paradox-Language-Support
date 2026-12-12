package icu.windea.pls.lang.folding

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.base.settings.ChronicleSettings
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import icu.windea.pls.test.collectMatrixFailures
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxVariableOperationExpressionFoldingBuilder
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxVariableOperationExpressionFoldingBuilderTest : BasePlatformTestCase(), ChronicleTestScope {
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

    @Test
    fun buildFoldRegions_disabledInSettings_returnsEmpty() {
        val folding = ChronicleSettings.getInstance().state.folding
        val prev = folding.variableOperationExpressions
        try {
            folding.variableOperationExpressions = false
            markFileInfo(ParadoxGameType.Stellaris, "common/test_effects/eff.txt")
            myFixture.configureByText("eff.txt", "eff_1 = {\n    set_variable = { which = foo value = 1 }\n}")
            IndexingTestUtil.waitUntilIndexesAreReady(project)

            val builder = ParadoxVariableOperationExpressionFoldingBuilder()
            assertTrue(builder.buildFoldRegions(myFixture.file, myFixture.editor.document, false).isEmpty())
        } finally {
            folding.variableOperationExpressions = prev
        }
    }

    @Test
    fun buildFoldRegions_enabled_foldsVariableOperationsWithExpectedPlaceholders() {
        val folding = ChronicleSettings.getInstance().state.folding
        val prevEnabled = folding.variableOperationExpressions
        val prevByDefault = folding.variableOperationExpressionsByDefault
        try {
            folding.variableOperationExpressions = true
            folding.variableOperationExpressionsByDefault = true
            val operations = listOf(
                "set_variable" to " = ",
                "change_variable" to " += ",
                "add_variable" to " += ",
                "subtract_variable" to " -= ",
                "multiply_variable" to " *= ",
                "divide_variable" to " /= ",
                "modulo_variable" to " %= ",
                "round_variable_to_closest" to " roundTo ",
            )
            val builder = ParadoxVariableOperationExpressionFoldingBuilder()

            collectMatrixFailures("ParadoxVariableOperationExpressionFoldingBuilder operations") {
                for ((opName, expectedOperator) in operations) {
                    runCase(opName) {
                        markFileInfo(ParadoxGameType.Stellaris, "common/test_effects/eff.txt")
                        myFixture.configureByText("eff.txt", "eff_1 = {\n    $opName = { which = my_var value = 5 }\n}")
                        IndexingTestUtil.waitUntilIndexesAreReady(project)

                        val descriptors = builder.buildFoldRegions(myFixture.file, myFixture.editor.document, false)
                        assertEquals(4, descriptors.size)
                        assertEquals(listOf("", "", expectedOperator, ""), descriptors.map { it.placeholderText })
                        assertTrue(builder.isCollapsedByDefault(descriptors.first().element))
                    }
                }
            }
        } finally {
            folding.variableOperationExpressions = prevEnabled
            folding.variableOperationExpressionsByDefault = prevByDefault
        }
    }
}
