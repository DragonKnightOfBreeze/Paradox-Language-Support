package icu.windea.pls.lang.refactoring.rename

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.psi.properties
import icu.windea.pls.localisation.psi.ParadoxLocalisationFile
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
 * @see ParadoxNameSuggestionProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxNameSuggestionProviderTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val provider = ParadoxNameSuggestionProvider()

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections")
        markConfigDirectory("features/inspections/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris, ParadoxGameType.Vic3)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Name Suggestions

    @Test
    fun testNonParadoxLanguageAndUnsupportedElement_returnsNull() {
        val cwtFile = myFixture.configureByText("suggestion.test.cwt", "foo_bar = scalar")
        val cwtLeaf = cwtFile.firstChild
        val result = linkedSetOf<String>()

        Assert.assertNull(provider.getSuggestedNames(cwtLeaf, null, result))
        Assert.assertTrue(result.isEmpty())

        markFileInfo(ParadoxGameType.Stellaris, "common/unmatched/plain.test.txt")
        val scriptFile = myFixture.configureByText("plain.test.txt", "plain_prop = 1") as ParadoxScriptFile
        val plainProp = scriptFile.properties().first()
        Assert.assertNull(provider.getSuggestedNames(plainProp, null, result))
        Assert.assertTrue(result.isEmpty())
    }

    @Test
    fun testUnderscoreAndDotPrefixSplitting_forScriptedVariableAndLocalisation() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/vars.test.txt")
        val scriptFile = myFixture.configureByText(
            "vars.test.txt",
            """
            @alpha_beta_gamma = 1
            @simple = 2
            """.trimIndent()
        ) as ParadoxScriptFile
        val vars = scriptFile.block!!.scriptedVariableList

        val result1 = linkedSetOf<String>()
        Assert.assertNotNull(provider.getSuggestedNames(vars[0], null, result1))
        Assert.assertEquals(setOf("beta_gamma", "gamma"), result1)

        val result2 = linkedSetOf<String>()
        Assert.assertNull(provider.getSuggestedNames(vars[1], null, result2))
        Assert.assertTrue(result2.isEmpty())

        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/locs_l_english.test.yml")
        val locFile = myFixture.configureByText(
            "locs_l_english.test.yml",
            """
            l_english:
             ns.part_one_two: "Text"
            """.trimIndent()
        ) as ParadoxLocalisationFile
        val loc = locFile.properties.first()
        val locResult = linkedSetOf<String>()
        Assert.assertNotNull(provider.getSuggestedNames(loc, null, locResult))
        Assert.assertEquals(setOf("ns.one_two", "ns.two"), locResult)
    }

    @Test
    fun testEventDefinitionIsFilteredOut() {
        markFileInfo(ParadoxGameType.Stellaris, "events/test_events.txt")
        val file = myFixture.configureByText(
            "test_events.txt",
            """
            namespace = foo
            event = {
                id = foo.my_event_1
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        val eventProp = file.properties().drop(1).first()
        val result = linkedSetOf<String>()

        Assert.assertNull(provider.getSuggestedNames(eventProp, null, result))
        Assert.assertTrue(result.isEmpty())
    }

    @Test
    fun testParentDefinitionPrefix_addedForNonDefinitionTargetAndSkippedForEventOrDefinitionTarget() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/parent_def.test.txt")
        val defFile = myFixture.configureByText(
            "parent_def.test.txt",
            """
            my_parent_effect = {
                @local_var = 1
                a = @local_var
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        val parentDef = defFile.properties().first()
        val localVar = parentDef.block!!.scriptedVariableList.first()
        val contextLeaf = parentDef.properties().first().propertyValue!!

        val varResult = linkedSetOf<String>()
        Assert.assertNotNull(provider.getSuggestedNames(localVar, contextLeaf, varResult))
        Assert.assertEquals(setOf("var", "my_parent_effect_local_var", "my_parent_effect_var"), varResult)

        // When target itself is a Definition, parentDefinition prefix is excluded
        val defResult = linkedSetOf<String>()
        Assert.assertNotNull(provider.getSuggestedNames(parentDef, contextLeaf, defResult))
        Assert.assertEquals(setOf("parent_effect", "effect"), defResult)

        // When context parent definition is an Event, event prefix is filtered out
        markFileInfo(ParadoxGameType.Stellaris, "events/parent_event.test.txt")
        val eventFile = myFixture.configureByText(
            "parent_event.test.txt",
            """
            namespace = foo
            event = {
                id = foo.1
                immediate = {
                    a = @local_var
                }
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        val eventContext = eventFile.properties().drop(1).first().properties().first { it.name == "immediate" }
        val eventContextResult = linkedSetOf<String>()
        Assert.assertNotNull(provider.getSuggestedNames(localVar, eventContext, eventContextResult))
        Assert.assertEquals(setOf("var"), eventContextResult)
    }

    @Test
    fun testParentDefinitionInjectionPrefix_addedForNonInjectionTarget() {
        markFileInfo(ParadoxGameType.Vic3, "common/scripted_effects/parent_inject.test.txt")
        val file = myFixture.configureByText(
            "parent_inject.test.txt",
            """
            INJECT:target_effect = {
                @sub_flag = 1
                a = @sub_flag
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        val injectProp = file.properties().first()
        val subVar = injectProp.block!!.scriptedVariableList.first()
        val contextLeaf = injectProp.properties().first().propertyValue!!

        val varResult = linkedSetOf<String>()
        Assert.assertNotNull(provider.getSuggestedNames(subVar, contextLeaf, varResult))
        Assert.assertEquals(setOf("flag", "target_effect_sub_flag", "target_effect_flag"), varResult)

        // DefinitionInjection target itself uses its target name for underscore splitting, without duplicating itself
        val injectResult = linkedSetOf<String>()
        Assert.assertNotNull(provider.getSuggestedNames(injectProp, contextLeaf, injectResult))
        Assert.assertEquals(setOf("effect"), injectResult)
    }

    // endregion
}
