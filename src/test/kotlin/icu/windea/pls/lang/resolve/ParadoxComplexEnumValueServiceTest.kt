package icu.windea.pls.lang.resolve

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.csv.psi.ParadoxCsvFile
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxComplexEnumValueService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxComplexEnumValueServiceTest : BasePlatformTestCase(), ChronicleTestScope {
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

    // region Script & CSV Complex Enum Resolution

    @Test
    fun resolveInfo_forScriptExcludesParameterizedAndInlineScript() {
        markFileInfo(gameType, "common/ce_items/00_ce.txt")
        val ceFile = myFixture.configureByText(
            "00_ce.txt",
            """
            valid_ce = { value = 1 }
            ${'$'}PARAM_CE${'$'} = { value = 2 }
            inline_script = { value = 3 }
            """.trimIndent(),
        ) as ParadoxScriptFile

        val props = ceFile.block!!.propertyList
        val validInfo = ParadoxComplexEnumValueService.resolveInfo(props[0].propertyKey, ceFile)!!
        assertEquals("valid_ce", validInfo.name)
        assertEquals("test_complex_enum", validInfo.enumName)

        assertNull(ParadoxComplexEnumValueService.resolveInfo(props[1].propertyKey, ceFile))
        assertNull(ParadoxComplexEnumValueService.resolveInfo(props[2].propertyKey, ceFile))
    }

    @Test
    fun resolveInfo_forCsvResolvesDeclaredColumnEnumAndExcludesParameterized() {
        markFileInfo(gameType, "common/csv_items/00_ce.csv")
        val csvFile = myFixture.configureByText(
            "00_ce.csv",
            """
            id;count;enum_col;ref_item
            r1;1;csv_ce_val;x
            r2;2;${'$'}P${'$'};x
            """.trimIndent(),
        ) as ParadoxCsvFile

        val row1 = csvFile.rows[0]
        val row2 = csvFile.rows[1]
        val validInfo = ParadoxComplexEnumValueService.resolveInfo(row1.columnList[2])!!
        assertEquals("csv_ce_val", validInfo.name)
        assertEquals("csv_enum", validInfo.enumName)

        assertNull(ParadoxComplexEnumValueService.resolveInfo(row1.columnList[0])) // not declare_complex_enum
        assertNull(ParadoxComplexEnumValueService.resolveInfo(row2.columnList[2])) // parameterized
    }

    // endregion
}
