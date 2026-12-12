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

    private fun configureScriptedVariableSources() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/sv_copy_l_english.test.yml")
        myFixture.configureByText(
            "sv_copy_l_english.test.yml",
            """
            l_english:
             hero_cost: "Hero Cost"
             k1: "Cost ${'$'}@hero_cost${'$'}"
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
    }

    private fun configureDefinitionSources() {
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
        IndexingTestUtil.waitUntilIndexesAreReady(project)
    }

    // region Scripted Variable

    @Test
    fun scriptedVariableName_fromReference() {
        configureScriptedVariableSources()
        markFileInfo(ParadoxGameType.Stellaris, "common/copy_items/sv_copy_ref.test.txt")
        myFixture.configureByText(
            "sv_copy_ref.test.txt",
            """
            item_1 = {
                cost = @<caret>hero_cost
            }
            """.trimIndent()
        )
        Assert.assertEquals("hero_cost", ParadoxCopyIntentionService.getScriptedVariableName(actionContext()))
    }

    @Test
    fun scriptedVariablePresentableName_fromResolvedLocalisation() {
        configureScriptedVariableSources()
        markFileInfo(ParadoxGameType.Stellaris, "common/copy_items/sv_copy_ref.test.txt")
        myFixture.configureByText(
            "sv_copy_ref.test.txt",
            """
            item_1 = {
                cost = @<caret>hero_cost
            }
            """.trimIndent()
        )
        Assert.assertEquals("Hero Cost", ParadoxCopyIntentionService.getScriptedVariablePresentableName(actionContext()))
    }

    @Test
    fun scriptedVariablePresentableName_withoutLocalisation_isNull() {
        configureScriptedVariableSources()
        markFileInfo(ParadoxGameType.Stellaris, "common/copy_items/sv_copy_plain.test.txt")
        myFixture.configureByText(
            "sv_copy_plain.test.txt",
            """
            item_2 = {
                cost = @<caret>plain_var
            }
            """.trimIndent()
        )
        val ctx = actionContext()
        Assert.assertEquals("plain_var", ParadoxCopyIntentionService.getScriptedVariableName(ctx))
        Assert.assertNull(ParadoxCopyIntentionService.getScriptedVariablePresentableName(ctx))
    }

    // endregion

    // region Definition

    @Test
    fun definitionName_fromSpriteNameField() {
        configureDefinitionSources()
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

        val ctx = actionContext()
        Assert.assertEquals("GFX_alpha_sprite", ParadoxCopyIntentionService.getDefinitionName(ctx))
        Assert.assertNull(ParadoxCopyIntentionService.getDefinitionPresentableName(ctx))
    }

    @Test
    fun definitionNameAndPresentableName_fromScriptReference() {
        configureDefinitionSources()
        markFileInfo(ParadoxGameType.Stellaris, "common/copy_items/def_copy_items.test.txt")
        myFixture.configureByText(
            "def_copy_items.test.txt",
            """
            item_1 = {
                target_ref = <caret>alpha_target
            }
            """.trimIndent()
        )
        val ctx = actionContext()
        Assert.assertEquals("alpha_target", ParadoxCopyIntentionService.getDefinitionName(ctx))
        Assert.assertEquals("Alpha Target", ParadoxCopyIntentionService.getDefinitionPresentableName(ctx))
    }

    // endregion

    // region Localisation

    private fun configureLocalisationSource(): ActionContext {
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
        return actionContext()
    }

    @Test
    fun localisationName_fromKey() {
        val ctx = configureLocalisationSource()
        Assert.assertEquals("main_key", ParadoxCopyIntentionService.getLocalisationName(ctx))
    }

    @Test
    fun localisationText_fromKey() {
        val ctx = configureLocalisationSource()
        Assert.assertEquals("Hello §R\$sub_val\$§! [Root.GetName]", ParadoxCopyIntentionService.getLocalisationText(ctx))
    }

    @Test
    fun localisationPlainAndHtmlText_fromKey() {
        val ctx = configureLocalisationSource()
        Assert.assertEquals("Hello World [Root.GetName]", ParadoxCopyIntentionService.getLocalisationTextAsPlain(ctx))
        Assert.assertEquals("Hello World <code>[Root.GetName]</code>", ParadoxCopyIntentionService.getLocalisationTextAsHtml(ctx))
    }

    @Test
    fun localisationOnBlankLine_returnsNull() {
        myFixture.configureByText(
            "loc_copy_blank_l_english.test.yml",
            """
            l_english:
            <caret>
             main_key: "Hello"
            """.trimIndent()
        )
        val ctx = actionContext()
        Assert.assertNull(ParadoxCopyIntentionService.getLocalisationName(ctx))
        Assert.assertNull(ParadoxCopyIntentionService.getLocalisationText(ctx))
    }

    // endregion
}
