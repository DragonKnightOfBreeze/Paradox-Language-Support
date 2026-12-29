package icu.windea.pls.test.issues

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.cwt.psi.CwtProperty
import icu.windea.pls.lang.definitionInfo
import icu.windea.pls.lang.psi.light.ParadoxDynamicValueLightElement
import icu.windea.pls.lang.resolve.complexExpression.nodes.*
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.test.ChronicleTestScope
import icu.windea.pls.test.dsl.expectScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * [#387](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/387) 的回归测试。
 *
 * 当多个 `localisation_links` 共享相同 `prefix` 与 `type`，且至少一个声明了 `data_source = value[something]` 时会发生冲突：值总被解析为 `value[x]` 类型，而其他类型（如 scripted loc）无法被解析。
 *
 * 原因：`value[x]` 可匹配任意值，且动态值数据源不论链接定义顺序如何均被优先解析。动态值数据源应仅作为兜底分支使用（此处为文本包含 `@` 时）。
 *
 * @see icu.windea.pls.lang.resolve.complexExpression.ParadoxCommandExpression
 * @see icu.windea.pls.lang.resolve.complexExpression.nodes.ParadoxCommandFieldValueNode.resolveDsNode
 * @see icu.windea.pls.lang.resolve.complexExpression.nodes.ParadoxDynamicValueNode
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class Issue387Test : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("issues/387")
        markConfigDirectory("issues/387/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris) // on demand
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun testReferenceResolution() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_loc/00_dk_scripted_loc.txt")
        myFixture.configureByText("00_dk_scripted_loc.txt", """
            defined_text = {
            	name = GetDragonKnightTitle
            	text = {
            		trigger = {
            			has_character_flag = dragon_tamed
            		}
            		localization_key = dk_breeze
            	}
            }
        """.trimIndent())

        markFileInfo(ParadoxGameType.Stellaris, "localisation/00_dk_l_simp_chinese.yml")
        myFixture.configureByText("00_dk_l_simp_chinese.yml", """
            l_english:
             intro: "From Windea, the Dragon Knight of Breeze."
             windea: "Windea"
             dk_breeze: "the Dragon Knight of Breeze"
             the_dragon_name: "<secret>"
        """.trimIndent())

        markFileInfo(ParadoxGameType.Stellaris, "localisation/01_dk_l_simp_chinese.yml")
        myFixture.configureByText("01_dk_l_simp_chinese.yml", """
            l_english:
             intro: "From [<caret>GetName], [GetDragonKnightTitle]."
        """.trimIndent())

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        expectScope {
            val reference = myFixture.findReferenceAtCaret().expectNotNull()
            reference.expectIs<ParadoxStaticCommandFieldNode.Reference>()
            val resolved = reference.resolve().expectNotNull()
            resolved.expectIs<CwtProperty>()
            resolved.name.expectEquals("GetName")
        }

        markFileInfo(ParadoxGameType.Stellaris, "localisation/01_dk_l_simp_chinese.yml")
        myFixture.configureByText("01_dk_l_simp_chinese.yml", """
            l_english:
             intro: "From [GetName], [<caret>GetDragonKnightTitle]."
        """.trimIndent())

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        expectScope {
            val reference = myFixture.findReferenceAtCaret().expectNotNull()
            reference.expectIs<ParadoxDataSourceNode.Reference>()
            val resolved = reference.resolve().expectNotNull()
            resolved.expectIs<ParadoxScriptProperty>()
            resolved.name.expectEquals("defined_text")
            val definitionInfo = resolved.definitionInfo.expectNotNull()
            definitionInfo.name.expectEquals("GetDragonKnightTitle")
            definitionInfo.type.expectEquals("scripted_loc")
            definitionInfo.typeKey.expectEquals("defined_text")
        }

        markFileInfo(ParadoxGameType.Stellaris, "localisation/02_dk_l_simp_chinese.yml")
        myFixture.configureByText("02_dk_l_simp_chinese.yml", """
            l_english:
             intro: "From Windea, the curious seeker who has tamed the dragon named [<caret>the_dragon_name]."
        """.trimIndent())

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        expectScope {
            val reference = myFixture.findReferenceAtCaret().expectNotNull()
            reference.expectIs<ParadoxDataSourceNode.Reference>()
            val resolved = reference.resolve().expectNotNull()
            resolved.expectIs<ParadoxDynamicValueLightElement>()
            resolved.name.expectEquals("the_dragon_name")
            resolved.presentableType.expectEquals("variable")
        }

        markFileInfo(ParadoxGameType.Stellaris, "localisation/03_dk_l_simp_chinese.yml")
        myFixture.configureByText("03_dk_l_simp_chinese.yml", """
            l_english:
             intro: "From Windea, the curious seeker who has tamed the dragon named [<caret>the_dragon_name@root]."
        """.trimIndent())

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        expectScope {
            val reference = myFixture.findReferenceAtCaret().expectNotNull()
            reference.expectIs<ParadoxDynamicValueNode.Reference>()
            val resolved = reference.resolve().expectNotNull()
            resolved.expectIs<ParadoxDynamicValueLightElement>()
            resolved.name.expectEquals("the_dragon_name")
            resolved.presentableType.expectEquals("variable")
        }
    }
}
