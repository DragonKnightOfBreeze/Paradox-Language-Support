package icu.windea.pls.lang.findUsages

import com.intellij.find.findUsages.FindUsagesHandlerBase
import com.intellij.psi.PsiElement
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.script.psi.ParadoxScriptScriptedVariable
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxFindUsagesHandlerFactory
 * @see ParadoxFindUsagesHandler
 * @see ParadoxDefinitionFindUsagesHandler
 * @see ParadoxLocalisationFindUsagesHandler
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxFindUsagesHandlerFactoryTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/navigation_usages")
        markConfigDirectory("features/navigation_usages/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Handler Factory Dispatch

    @Test
    fun canFindUsages_checksParadoxLanguageOnly() {
        val factory = ParadoxFindUsagesHandlerFactory(project)
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        val scriptFile = myFixture.configureByText("00_items.txt", "alpha = { hp = 1 }")
        val scriptProp = scriptFile.findElementAt(0)!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val cwtFile = myFixture.configureByText("plain.cwt", "a = b")

        assertTrue(factory.canFindUsages(scriptProp))
        assertFalse(factory.canFindUsages(cwtFile))
    }

    @Test
    fun createFindUsagesHandler_dispatchesByElementType() {
        val factory = ParadoxFindUsagesHandlerFactory(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        val scriptFile = myFixture.configureByText(
            "00_items.txt",
            """
            @my_var = 10
            alpha_item = {
                hp = @my_var
            }
            """.trimIndent()
        )
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_test_l_english.yml")
        val locFile = myFixture.configureByText("00_test_l_english.yml", "l_english:\n alpha_item: \"Alpha\"")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val sv = scriptFile.findElementAt(scriptFile.text.indexOf("@my_var"))!!.parentOfType<ParadoxScriptScriptedVariable>(withSelf = true)!!
        val defProp = scriptFile.findElementAt(scriptFile.text.indexOf("alpha_item"))!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val plainProp = scriptFile.findElementAt(scriptFile.text.indexOf("hp"))!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val locProp = locFile.findElementAt(locFile.text.indexOf("alpha_item"))!!.parentOfType<ParadoxLocalisationProperty>(withSelf = true)!!

        val svHandler = factory.createFindUsagesHandler(sv, false)
        assertTrue(svHandler !is ParadoxDefinitionFindUsagesHandler && svHandler !is ParadoxLocalisationFindUsagesHandler)
        assertSame(factory.findOptions, svHandler.getFindUsagesOptions(null))
        val isTextSearchAvailable = FindUsagesHandlerBase::class.java
            .getDeclaredMethod("isSearchForTextOccurrencesAvailable", PsiElement::class.java, Boolean::class.javaPrimitiveType)
            .apply { isAccessible = true }
            .invoke(svHandler, sv, false) as Boolean
        assertTrue(isTextSearchAvailable)

        val plainHandler = factory.createFindUsagesHandler(plainProp, false)
        assertSame(factory.findOptions, plainHandler.getFindUsagesOptions(null))

        val defHandler = factory.createFindUsagesHandler(defProp, false)
        assertTrue(defHandler is ParadoxDefinitionFindUsagesHandler)
        assertSame(factory.findDefinitionOptions, defHandler.getFindUsagesOptions(null))

        val locHandler = factory.createFindUsagesHandler(locProp, false)
        assertTrue(locHandler is ParadoxLocalisationFindUsagesHandler)
        assertSame(factory.findLocalisationOptions, locHandler.getFindUsagesOptions(null))
        assertEquals("l_english", (locHandler as ParadoxLocalisationFindUsagesHandler).locale?.name)
    }

    // endregion

    // region Find Usages Integration

    @Test
    fun findUsages_integration_scriptedVariableDefinitionAndLocalisation() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/00_vars.txt")
        val varFile = myFixture.configureByText("00_vars.txt", "@shared_var = 5")
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        val scriptFile = myFixture.configureByText(
            "00_items.txt",
            """
            alpha_item = {
                hp = @shared_var
            }
            beta_item = {
                target = alpha_item
                loc_ref = greeting_key
            }
            """.trimIndent()
        )
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_test_l_english.yml")
        val locFile = myFixture.configureByText(
            "00_test_l_english.yml",
            """
            l_english:
             greeting_key: "Hi $@shared_var$"
             other_key: "${'$'}greeting_key$"
            """.trimIndent()
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val sharedVar = varFile.findElementAt(varFile.text.indexOf("@shared_var"))!!.parentOfType<ParadoxScriptScriptedVariable>(withSelf = true)!!
        val svUsages = myFixture.findUsages(sharedVar)
        assertEquals(2, svUsages.size)

        val alphaDef = scriptFile.findElementAt(scriptFile.text.indexOf("alpha_item"))!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val defUsages = myFixture.findUsages(alphaDef)
        assertEquals(1, defUsages.size)

        val greetingLoc = locFile.findElementAt(locFile.text.indexOf("greeting_key"))!!.parentOfType<ParadoxLocalisationProperty>(withSelf = true)!!
        val locUsages = myFixture.findUsages(greetingLoc)
        assertEquals(2, locUsages.size)
    }

    // endregion
}
