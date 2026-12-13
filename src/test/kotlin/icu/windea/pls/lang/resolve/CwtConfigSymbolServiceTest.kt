package icu.windea.pls.lang.resolve

import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.config.CwtConfigTypes
import icu.windea.pls.core.util.ReadWriteAccess
import icu.windea.pls.cwt.psi.CwtFile
import icu.windea.pls.cwt.psi.CwtStringExpressionElement
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtConfigSymbolService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class CwtConfigSymbolServiceTest : BasePlatformTestCase(), ChronicleTestScope {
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

    // region Declarations (Write Access)

    @Test
    fun resolveInfos_scansDeclarationsWithWriteAccessAndOffsets() {
        val cwtFile = myFixture.configureByFile("features/resolve_service/.config/core/resolve_service.test.cwt") as CwtFile
        val infos = PsiTreeUtil.collectElementsOfType(cwtFile, CwtStringExpressionElement::class.java)
            .flatMap { CwtConfigSymbolService.resolveInfos(it) }

        val writes = infos.filter { it.readWriteAccess == ReadWriteAccess.Write }
        assertTrue(writes.any { it.type == CwtConfigTypes.Type.id && it.name == "test_item" })
        assertTrue(writes.any { it.type == CwtConfigTypes.Subtype.id && it.name == "special" })
        assertTrue(writes.any { it.type == CwtConfigTypes.Enum.id && it.name == "test_enum" })
        assertTrue(writes.any { it.type == CwtConfigTypes.Enum.id && it.name == "test_complex_enum" })
        assertTrue(writes.any { it.type == CwtConfigTypes.SingleAlias.id && it.name == "sa_entry" })
        assertTrue(writes.any { it.type == CwtConfigTypes.Alias.id && it.name == "test_action" })
        assertTrue(writes.any { it.type == CwtConfigTypes.Alias.id && it.name == "trigger" })
        assertTrue(writes.any { it.type == CwtConfigTypes.Trigger.id && it.name == "is_valid_flag" })
        // Non-constant trigger subname `<scripted_trigger>` must NOT emit Trigger write symbol
        assertFalse(writes.any { it.type == CwtConfigTypes.Trigger.id && it.name == "<scripted_trigger>" })
    }

    @Test
    fun resolveInfos_scansModifierTriggerEffectAndMacroDeclarationsInConfigDir() {
        val stellarisCwt = myFixture.configureByFile("features/resolve_service/.config/stellaris/resolve_service_stellaris.test.cwt") as CwtFile
        val infos = PsiTreeUtil.collectElementsOfType(stellarisCwt, CwtStringExpressionElement::class.java)
            .flatMap { CwtConfigSymbolService.resolveInfos(it) }

        val macroWrite = infos.firstOrNull { it.type == CwtConfigTypes.Macro.id && it.name == "inline_script" }
        assertNotNull(macroWrite)
        assertEquals(ReadWriteAccess.Write, macroWrite!!.readWriteAccess)
        assertEquals(ParadoxGameType.Stellaris, macroWrite.gameType)
    }

    // endregion

    // region References (Read Access) & Non-Config Isolation

    @Test
    fun resolveInfos_scansReferenceExpressionsWithReadAccess() {
        val cwtFile = myFixture.configureByFile("features/resolve_service/.config/core/resolve_service.test.cwt") as CwtFile
        val infos = PsiTreeUtil.collectElementsOfType(cwtFile, CwtStringExpressionElement::class.java)
            .flatMap { CwtConfigSymbolService.resolveInfos(it) }

        val reads = infos.filter { it.readWriteAccess == ReadWriteAccess.Read }
        assertTrue(reads.any { it.type == CwtConfigTypes.Enum.id && it.name == "test_enum" })
        assertTrue(reads.any { it.type == CwtConfigTypes.Enum.id && it.name == "test_complex_enum" })
        assertTrue(reads.any { it.type == CwtConfigTypes.DynamicValue.id && it.name == "test_dyn" })
        assertTrue(reads.any { it.type == CwtConfigTypes.SingleAlias.id && it.name == "sa_entry" })
        assertTrue(reads.any { it.type == CwtConfigTypes.Alias.id && it.name == "test_action" })
        assertTrue(reads.any { it.type == CwtConfigTypes.Alias.id && it.name == "trigger" })
        assertTrue(reads.any { it.type == CwtConfigTypes.Type.id && it.name == "sprite" })
        assertTrue(reads.any { it.type == CwtConfigTypes.Type.id && it.name == "test_item" })
        assertTrue(reads.any { it.type == CwtConfigTypes.Type.id && it.name == "scripted_trigger" })
    }

    @Test
    fun resolveInfos_returnsEmptyForStandaloneNonConfigCwtFile() {
        val standalone = myFixture.configureByText(
            "standalone.cwt",
            """
            types = {
                type[ignored_type] = {}
            }
            ref = enum[ignored_enum]
            """.trimIndent(),
        ) as CwtFile
        val infos = PsiTreeUtil.collectElementsOfType(standalone, CwtStringExpressionElement::class.java)
            .flatMap { CwtConfigSymbolService.resolveInfos(it) }
        assertEquals(emptyList<Any>(), infos)
    }

    // endregion
}
