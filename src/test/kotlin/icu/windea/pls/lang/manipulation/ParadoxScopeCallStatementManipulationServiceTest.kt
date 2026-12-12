package icu.windea.pls.lang.manipulation

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.util.TextRange
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.psi.properties
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxScopeCallStatementManipulationService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxScopeCallStatementManipulationServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections")
        markConfigDirectory("features/inspections/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris, ParadoxGameType.Eu5, ParadoxGameType.Hoi4)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Highlighting Range

    @Test
    fun testGetHighlightingRange_separators() {
        markFileInfo(ParadoxGameType.Eu5, "common/scripted_effects/range.test.txt")
        val file = myFixture.configureByText(
            "range.test.txt",
            """
            test_effect = {
                owner = v
                owner=v
                owner ?= v
                owner? = v
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        val props = file.properties().first().properties().toList()

        Assert.assertEquals(TextRange.create(0, "owner =".length), ParadoxScopeCallStatementManipulationService.getHighlightingRange(props[0]))
        Assert.assertEquals(TextRange.create(0, "owner=".length), ParadoxScopeCallStatementManipulationService.getHighlightingRange(props[1]))
        Assert.assertEquals(TextRange.create(0, "owner ?=".length), ParadoxScopeCallStatementManipulationService.getHighlightingRange(props[2]))
        Assert.assertEquals(TextRange.create(0, "owner? =".length), ParadoxScopeCallStatementManipulationService.getHighlightingRange(props[3]))
    }

    // endregion

    // region Form Predicates and Game Constraints

    @Test
    fun testFormPredicates_nonStringKeyAndGameTypeGating() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/core_scope.test.txt")
        val stellarisFile = myFixture.configureByText(
            "core_scope.test.txt",
            """
            test_effect = {
                owner = v
                root = v
                123 = v
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        val props = stellarisFile.properties().first().properties().toList()
        val stellarisOwner = props[0]
        val rootProp = props[1]
        val numericProp = props[2]

        Assert.assertTrue(ParadoxScopeCallStatementManipulationService.isNormalForm(stellarisOwner))
        Assert.assertTrue(ParadoxScopeCallStatementManipulationService.canConvertToSafeForm(stellarisOwner, ParadoxGameType.Stellaris))
        Assert.assertTrue(ParadoxScopeCallStatementManipulationService.canConvertToSafeForm(rootProp, ParadoxGameType.Core))
        Assert.assertFalse(ParadoxScopeCallStatementManipulationService.isNormalForm(stellarisOwner, ParadoxGameType.Core))
        Assert.assertFalse(ParadoxScopeCallStatementManipulationService.canConvertToSafeForm(stellarisOwner, ParadoxGameType.Hoi4))
        Assert.assertFalse(ParadoxScopeCallStatementManipulationService.isNormalForm(numericProp))
    }

    // endregion

    // region Boundary Conversions

    @Test
    fun testConvertToNormalForm_noOpOnNormalOrNonAssign() {
        markFileInfo(ParadoxGameType.Eu5, "common/scripted_effects/noop_normal.test.txt")
        val file = myFixture.configureByText(
            "noop_normal.test.txt",
            """
            test_effect = {
                owner = v
                owner <= v
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        val props = file.properties().first().properties().toList()

        WriteCommandAction.runWriteCommandAction(project) {
            ParadoxScopeCallStatementManipulationService.convertToNormalForm(props[0], project)
            ParadoxScopeCallStatementManipulationService.convertToNormalForm(props[1], project)
        }
        Assert.assertEquals("owner = v", props[0].text)
        Assert.assertEquals("owner <= v", props[1].text)
    }

    @Test
    fun testConvertToSafeForm_noOpOnSafeOrNonNormal() {
        markFileInfo(ParadoxGameType.Eu5, "common/scripted_effects/noop_safe.test.txt")
        val file = myFixture.configureByText(
            "noop_safe.test.txt",
            """
            test_effect = {
                owner ?= v
                owner >= v
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        val props = file.properties().first().properties().toList()

        WriteCommandAction.runWriteCommandAction(project) {
            ParadoxScopeCallStatementManipulationService.convertToSafeForm(props[0], project, ParadoxGameType.Eu5)
            ParadoxScopeCallStatementManipulationService.convertToSafeForm(props[1], project, ParadoxGameType.Eu5)
        }
        Assert.assertEquals("owner ?= v", props[0].text)
        Assert.assertEquals("owner >= v", props[1].text)
    }

    @Test
    fun testConvertToNestedForm_returnsMinusOneForSingleLinkOrBeforeFirstDot() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/nested_boundaries.test.txt")
        val file = myFixture.configureByText(
            "nested_boundaries.test.txt",
            """
            test_effect = {
                owner = v
                root.owner = v
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        val props = file.properties().first().properties().toList()
        val singleProp = props[0]
        val chainedProp = props[1]

        var singleResult = 0
        var chainedBeforeDotResult = 0
        WriteCommandAction.runWriteCommandAction(project) {
            singleResult = ParadoxScopeCallStatementManipulationService.convertToNestedForm(singleProp, project, singleProp.textRange.startOffset)
            // Caret at start of `root.owner` (before first dot) returns -1 even though conversion succeeds
            chainedBeforeDotResult = ParadoxScopeCallStatementManipulationService.convertToNestedForm(chainedProp, project, chainedProp.textRange.startOffset)
        }

        Assert.assertEquals(-1, singleResult)
        Assert.assertEquals(-1, chainedBeforeDotResult)
        Assert.assertEquals("owner = v", props[0].text)
        Assert.assertEquals(
            "root = {\nowner = v\n}",
            file.properties().first().properties().toList()[1].text.lines().joinToString("\n") { it.trim() },
        )
    }

    @Test
    fun testConvertToNestedForm_returnsPositiveCaretOffsetAfterDot() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/nested_caret.test.txt")
        val file = myFixture.configureByText(
            "nested_caret.test.txt",
            "test_effect = { root.<caret>owner = v }"
        ) as ParadoxScriptFile
        val chainedProp = file.properties().first().properties().first()
        val caretOffset = myFixture.caretOffset

        var moveTo = -1
        WriteCommandAction.runWriteCommandAction(project) {
            moveTo = ParadoxScopeCallStatementManipulationService.convertToNestedForm(chainedProp, project, caretOffset)
        }

        Assert.assertTrue(moveTo > 0)
        val innerProp = file.properties().first().properties().first().properties().first()
        Assert.assertEquals(innerProp.textRange.startOffset, moveTo)
    }

    @Test
    fun testConvertToChainedForm_noOpWhenMultipleChildrenOrNonLinkedInner() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/chained_boundaries.test.txt")
        val file = myFixture.configureByText(
            "chained_boundaries.test.txt",
            """
            test_effect = {
                root = {
                    owner = v
                    from = v
                }
                root = {
                    123 = v
                }
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        val props = file.properties().first().properties().toList()

        WriteCommandAction.runWriteCommandAction(project) {
            ParadoxScopeCallStatementManipulationService.convertToChainedForm(props[0], project)
            ParadoxScopeCallStatementManipulationService.convertToChainedForm(props[1], project)
        }

        Assert.assertEquals(2, props[0].properties().toList().size)
        Assert.assertEquals("123", props[1].properties().first().name)
    }

    // endregion
}
