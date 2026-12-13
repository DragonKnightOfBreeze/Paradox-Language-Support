package icu.windea.pls.lang.resolve

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.model.ParadoxDefineNamespaceInfo
import icu.windea.pls.model.ParadoxDefineVariableInfo
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxDefineService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxDefineServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    private val gameType = ParadoxGameType.Stellaris

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/resolve_service")
        markConfigDirectory("features/resolve_service/.config")
        initInjectedConfigGroups(project, gameType)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Resolve Define Info

    @Test
    fun resolveInfo_resolvesNamespaceVariableConfigsAndSkipsParameterizedOrDeepNesting() {
        markFileInfo(gameType, "common/defines/00_defines.txt")
        val definesFile = myFixture.configureByText(
            "00_defines.txt",
            """
            NTest = {
                TEST_INT = 10
                TEST_NESTED = {
                    nested_flag = yes
                }
                ${'$'}PARAM_VAR${'$'} = 1
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        markFileInfo(gameType, "common/other/00_not_defines.txt")
        val nonDefinesFile = myFixture.configureByText("00_not_defines.txt", "NTest = { TEST_INT = 10 }") as ParadoxScriptFile

        val nsProp = definesFile.block!!.propertyList[0]
        val nsInfo = ParadoxDefineService.resolveInfo(nsProp, definesFile) as ParadoxDefineNamespaceInfo
        assertEquals("NTest", nsInfo.namespace)
        assertNotNull(nsInfo.config)

        val varIntProp = nsProp.block!!.propertyList[0]
        val varIntInfo = ParadoxDefineService.resolveInfo(varIntProp, definesFile) as ParadoxDefineVariableInfo
        assertEquals("NTest", varIntInfo.namespace)
        assertEquals("TEST_INT", varIntInfo.variable)
        assertNotNull(varIntInfo.config)

        // Level-3 property inside TEST_NESTED is not a define variable
        val deepProp = nsProp.block!!.propertyList[1].block!!.propertyList[0]
        assertNull(ParadoxDefineService.resolveInfo(deepProp, definesFile))

        // Parameterized define variable is skipped
        val paramProp = nsProp.block!!.propertyList[2]
        assertNull(ParadoxDefineService.resolveInfo(paramProp, definesFile))

        // Non-defines path returns null
        assertNull(ParadoxDefineService.resolveInfo(nonDefinesFile.block!!.propertyList[0], nonDefinesFile))
    }

    // endregion
}
