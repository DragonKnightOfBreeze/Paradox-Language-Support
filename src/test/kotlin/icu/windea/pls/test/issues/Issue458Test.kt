package icu.windea.pls.test.issues

import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.config.config.delegated.CwtLocaleConfig
import icu.windea.pls.core.select.one
import icu.windea.pls.lang.definitionInfo
import icu.windea.pls.lang.select.selectScope
import icu.windea.pls.lang.util.ParadoxDefinitionManager
import icu.windea.pls.lang.util.ParadoxLocalisationManager
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.test.ChronicleTestScope
import icu.windea.pls.test.dsl.expectScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * [#458](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/458) 的回归测试。
 *
 * 舰船区段模板（`common/section_templates` 中的 `ship_section_template`）的本地化关联丢失：定义侧缺少本地化提示与快速文档，本地化侧也无法反向索引到对应定义。
 *
 * Stellaris 规则仅在 `needs_locs` 子类型下声明了区段模板本地化，该子类型要求所引用的 `ship_size` 定义满足 `designable`：
 *
 * ```cwt
 * subtype[needs_locs] = { ship_size = <ship_size.designable> }
 * localisation = { subtype[needs_locs] = { name = "$" } }
 * ```
 *
 * 原因：
 * - `ParadoxDefinitionInfo` 在构造函数中提前初始化了依赖子类型的派生属性（`localisations`、`images`、`modifiers`、`primaryLocalisations`、`primaryImages`）。
 * - 其 `element` 属性由 `ParadoxDefinitionService` 在构造完成后才赋值，导致这些属性基于空元素计算子类型并永久为空。
 * - 因此，像 `section_template`（`needs_locs`）这类仅在子类型下声明本地化的定义丢失了双向本地化关联。
 *
 * @see icu.windea.pls.model.ParadoxDefinitionInfo
 * @see icu.windea.pls.lang.resolve.ParadoxDefinitionService
 * @see icu.windea.pls.lang.resolve.ParadoxLocalisationService
 * @see icu.windea.pls.config.config.delegated.CwtTypeLocalisationConfig
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class Issue458Test : BasePlatformTestCase(), ChronicleTestScope {
    private val gameType = ParadoxGameType.Stellaris

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("issues/458")
        markConfigDirectory("issues/458/.config")
        initInjectedConfigGroups(project, gameType)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region definition side

    @Test
    fun testDefinitionInfo_SectionTemplate() {
        val section = setUpSectionTemplate()

        expectScope {
            val info = section.definitionInfo.expectNotNull()
            info.type.expectEquals("section_template")
            info.name.expectEquals("lglr_tundra_a")
            "needs_locs".expectIn(info.subtypes)
            "name".expectIn(info.localisations.map { it.key })
        }
    }

    @Test
    fun testDefinition_RelatedLocalisations() {
        val section = setUpSectionTemplate()
        setUpLocalisation()

        expectScope {
            val related = ParadoxDefinitionManager.getRelatedLocalisations(section, englishLocale, onlyOne = false)
            "lglr_tundra_a".expectIn(related.map { it.name })
        }
        expectScope {
            val primaryRelated = ParadoxDefinitionManager.getRelatedLocalisations(section, englishLocale, onlyOne = false, onlyPrimary = true)
            "lglr_tundra_a".expectIn(primaryRelated.map { it.name })
        }
    }

    @Test
    fun testDefinition_PrimaryLocalisationKey() {
        val section = setUpSectionTemplate()
        setUpLocalisation()

        expectScope {
            ParadoxDefinitionManager.getPrimaryLocalisationKey(section).expectEquals("lglr_tundra_a")
        }
    }

    // endregion

    // region localisation side

    @Test
    fun testLocalisation_RelatedDefinitions() {
        val section = setUpSectionTemplate()
        setUpLocalisation()

        val localisation = findLocalisation()
        expectScope {
            val related = ParadoxLocalisationManager.getRelatedDefinitions(localisation)
            "lglr_tundra_a".expectIn(related.map { it.definitionInfo?.name })
            section.expectIn(related)
        }
    }

    // endregion

    // region helpers

    private val englishLocale: CwtLocaleConfig
        get() = ChronicleFacade.getConfigGroup(project, gameType).locales.getValue("l_english")

    private fun setUpSectionTemplate(): ParadoxScriptProperty {
        markFileInfo(gameType, "common/ship_sizes/00_ship_sizes.txt")
        myFixture.configureByFile("issues/458/common/ship_sizes/00_ship_sizes.txt")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(gameType, "common/section_templates/battleship.txt")
        myFixture.configureByFile("issues/458/common/section_templates/battleship.txt")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val file = myFixture.file as ParadoxScriptFile
        return selectScope { file.queryBy("ship_section_template").asProperty().one() }!!
    }

    private fun setUpLocalisation() {
        markFileInfo(gameType, "localisation/english/ship_sections_l_english.yml")
        myFixture.configureByFile("issues/458/localisation/english/ship_sections_l_english.yml")
        IndexingTestUtil.waitUntilIndexesAreReady(project)
    }

    private fun findLocalisation(): ParadoxLocalisationProperty {
        return PsiTreeUtil.findChildrenOfType(myFixture.file, ParadoxLocalisationProperty::class.java)
            .first { it.name == "lglr_tundra_a" }
    }

    // endregion
}
