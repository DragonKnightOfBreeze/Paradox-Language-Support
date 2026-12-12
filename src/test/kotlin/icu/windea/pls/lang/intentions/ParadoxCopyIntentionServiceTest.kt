package icu.windea.pls.lang.intentions

import com.intellij.modcommand.ActionContext
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxCopyIntentionService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxCopyIntentionServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/intentions_copy")
        markConfigDirectory("features/intentions_copy/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    private fun actionContext(): ActionContext {
        return ActionContext.from(myFixture.editor, myFixture.file)
    }

    @Test
    fun testScriptedVariableMethods_byNameAndReferenceAndLocalisation() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/sv_copy_l_english.test.yml")
        myFixture.configureByText(
            "sv_copy_l_english.test.yml",
            """
            l_english:
             hero_cost: "Hero Cost"
             k1: "Cost ${'$'}@<caret>hero_cost${'$'}"
            """.trimIndent()
        )
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/sv_copy.test.txt")
        myFixture.configureByText(
            "sv_copy.test.txt",
            """
            @hero_cost = 100
            @plain_var = 50
            """.trimIndent()
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        // By name in script
        markFileInfo(ParadoxGameType.Stellaris, "common/copy_items/sv_copy_ref.test.txt")
        myFixture.configureByText(
            "sv_copy_ref.test.txt",
            """
            item_1 = {
                cost = @<caret>hero_cost
            }
            """.trimIndent()
        )
        val ctxRef = actionContext()
        Assert.assertEquals("hero_cost", ParadoxCopyIntentionService.getScriptedVariableName(ctxRef))
        Assert.assertEquals("Hero Cost", ParadoxCopyIntentionService.getScriptedVariablePresentableName(ctxRef))

        // Without presentable localisation
        markFileInfo(ParadoxGameType.Stellaris, "common/copy_items/sv_copy_plain.test.txt")
        myFixture.configureByText(
            "sv_copy_plain.test.txt",
            """
            item_2 = {
                cost = @<caret>plain_var
            }
            """.trimIndent()
        )
        val ctxPlain = actionContext()
        Assert.assertEquals("plain_var", ParadoxCopyIntentionService.getScriptedVariableName(ctxPlain))
        Assert.assertNull(ParadoxCopyIntentionService.getScriptedVariablePresentableName(ctxPlain))
    }

    @Test
    fun testDefinitionMethods_byNameAndByReference() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/def_copy_l_english.test.yml")
        myFixture.configureByText(
            "def_copy_l_english.test.yml",
            """
            l_english:
             alpha_target: "Alpha Target"
            """.trimIndent()
        )
        markFileInfo(ParadoxGameType.Stellaris, "common/copy_targets/def_copy_targets.test.txt")
        myFixture.configureByText(
            "def_copy_targets.test.txt",
            """
            alpha_target = {
                is_s1 = yes
            }
            """.trimIndent()
        )
        markFileInfo(ParadoxGameType.Stellaris, "interface/def_copy_sprites.test.gfx")
        myFixture.configureByText(
            "def_copy_sprites.test.gfx",
            """
            spriteTypes = {
                spriteType = {
                    name = "GFX_<caret>alpha_sprite"
                }
            }
            """.trimIndent()
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        // By name_field in sprite definition
        val spriteCtx = actionContext()
        Assert.assertEquals("GFX_alpha_sprite", ParadoxCopyIntentionService.getDefinitionName(spriteCtx))
        Assert.assertNull(ParadoxCopyIntentionService.getDefinitionPresentableName(spriteCtx))

        // By reference in script
        markFileInfo(ParadoxGameType.Stellaris, "common/copy_items/def_copy_items.test.txt")
        myFixture.configureByText(
            "def_copy_items.test.txt",
            """
            item_1 = {
                target_ref = <caret>alpha_target
            }
            """.trimIndent()
        )
        val refCtx = actionContext()
        Assert.assertEquals("alpha_target", ParadoxCopyIntentionService.getDefinitionName(refCtx))
        Assert.assertEquals("Alpha Target", ParadoxCopyIntentionService.getDefinitionPresentableName(refCtx))
    }

    @Test
    fun testLocalisationMethods_nameTextPlainAndHtml() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/loc_copy_l_english.test.yml")
        myFixture.configureByText(
            "loc_copy_l_english.test.yml",
            """
            l_english:
             sub_val: "World"
             main_<caret>key: "Hello §R${'$'}sub_val${'$'}§! [Root.GetName]"
            """.trimIndent()
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val keyCtx = actionContext()
        Assert.assertEquals("main_key", ParadoxCopyIntentionService.getLocalisationName(keyCtx))
        Assert.assertEquals("Hello §R\$sub_val\$§! [Root.GetName]", ParadoxCopyIntentionService.getLocalisationText(keyCtx))
        Assert.assertEquals("Hello World [Root.GetName]", ParadoxCopyIntentionService.getLocalisationTextAsPlain(keyCtx))
        val html = ParadoxCopyIntentionService.getLocalisationTextAsHtml(keyCtx)
        Assert.assertEquals("Hello World <code>[Root.GetName]</code>", html)

        // Caret on blank line yields null
        myFixture.configureByText(
            "loc_copy_blank_l_english.test.yml",
            """
            l_english:
            <caret>
             main_key: "Hello"
            """.trimIndent()
        )
        val blankCtx = actionContext()
        Assert.assertNull(ParadoxCopyIntentionService.getLocalisationName(blankCtx))
        Assert.assertNull(ParadoxCopyIntentionService.getLocalisationText(blankCtx))
    }
}
