package icu.windea.pls.lang.resolve

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.core.util.DefaultStrings
import icu.windea.pls.lang.definitionInfo
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxLocationService
 * @see ParadoxLocationResolveResult
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocationServiceTest : BasePlatformTestCase(), ChronicleTestScope {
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

    // region Localisation Location Resolution

    @Test
    fun resolveLocalisation_handlesPlaceholderStaticDynamicParameterizedAndInlined() {
        markFileInfo(gameType, "common/loc_items/00_loc.txt")
        val defFile = myFixture.configureByText(
            "00_loc.txt",
            """
            alpha_loc = {
                title_loc = "ALPHA_TITLE"
                inline_loc = "Inline Text"
                dyn_loc = 123
            }
            param_loc = {
                title_loc = "${'$'}PARAM_KEY${'$'}"
                inline_loc = unquoted_loc_key
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        markFileInfo(gameType, "localisation/00_l_english.yml")
        myFixture.configureByText(
            "00_l_english.yml",
            """
            l_english:
             alpha_loc: "Alpha"
             ALPHA_TITLE: "Alpha Title"
             unquoted_loc_key: "Unquoted"
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val alphaDef = defFile.block!!.propertyList[0]
        val alphaInfo = alphaDef.definitionInfo!!
        val locsByKey = alphaInfo.localisations.associateBy { it.key }

        // Placeholder `$`
        val nameRes = ParadoxLocationService.resolve(locsByKey["name"]!!.locationExpression, alphaDef, alphaInfo) as ParadoxLocationResolveResult.Localisation.Static
        assertEquals("alpha_loc", nameRes.name)
        assertNotNull(nameRes.element)

        // Static property `title_loc`
        val titleRes = ParadoxLocationService.resolve(locsByKey["title"]!!.locationExpression, alphaDef, alphaInfo) as ParadoxLocationResolveResult.Localisation.Static
        assertEquals("ALPHA_TITLE", titleRes.name)
        assertNotNull(titleRes.element)

        // Quoted `localisation_inline` -> Dynamic(inlined)
        val inlineRes = ParadoxLocationService.resolve(locsByKey["inline_title"]!!.locationExpression, alphaDef, alphaInfo) as ParadoxLocationResolveResult.Localisation.Dynamic
        assertEquals(DefaultStrings.inlined, inlineRes.message)

        // Non-localisation type `int` -> Dynamic(dynamic)
        val dynRes = ParadoxLocationService.resolve(locsByKey["dyn_title"]!!.locationExpression, alphaDef, alphaInfo) as ParadoxLocationResolveResult.Localisation.Dynamic
        assertEquals(DefaultStrings.dynamic, dynRes.message)

        // Parameterized -> Dynamic(parameterized); unquoted `localisation_inline` -> Static
        val paramDef = defFile.block!!.propertyList[1]
        val paramInfo = paramDef.definitionInfo!!
        val paramTitleRes = ParadoxLocationService.resolve(locsByKey["title"]!!.locationExpression, paramDef, paramInfo) as ParadoxLocationResolveResult.Localisation.Dynamic
        assertEquals(DefaultStrings.parameterized, paramTitleRes.message)

        val unquotedInlineRes = ParadoxLocationService.resolve(locsByKey["inline_title"]!!.locationExpression, paramDef, paramInfo) as ParadoxLocationResolveResult.Localisation.Static
        assertEquals("unquoted_loc_key", unquotedInlineRes.name)
        assertNotNull(unquotedInlineRes.element)
    }

    // endregion

    // region Image Location Resolution

    @Test
    fun resolveImage_handlesPlaceholderSpriteToFileDynamicAndParameterized() {
        markFileInfo(gameType, "interface/00_sprites.txt")
        myFixture.configureByText(
            "00_sprites.txt",
            """
            spriteTypes = {
                spriteType = {
                    name = "GFX_alpha_img"
                    textureFile = "gfx/icons/alpha_sprite.dds"
                }
            }
            """.trimIndent(),
        )
        val spriteTex = myFixture.createFile("alpha_sprite.dds", "").apply {
            injectFileInfo(gameType, "gfx/icons/alpha_sprite.dds")
        }.let { psiManager.findFile(it)!! }
        val fileImg = myFixture.createFile("alpha_img.dds", "").apply {
            injectFileInfo(gameType, "gfx/icons/alpha_img.dds")
        }.let { psiManager.findFile(it)!! }
        markFileInfo(gameType, "common/img_items/00_imgs.txt")
        val defFile = myFixture.configureByText(
            "00_imgs.txt",
            """
            alpha_img = {
                icon = "GFX_alpha_img"
                dyn_icon = 42
            }
            param_img = {
                icon = "${'$'}P_ICON${'$'}"
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val alphaDef = defFile.block!!.propertyList[0]
        val alphaInfo = alphaDef.definitionInfo!!
        val imgsByKey = alphaInfo.images.associateBy { it.key }

        // Property resolving to sprite definition (toFile = false -> sprite name, toFile = true -> texture file)
        val spriteRes = ParadoxLocationService.resolve(imgsByKey["icon"]!!.locationExpression, alphaDef, alphaInfo, toFile = false) as ParadoxLocationResolveResult.Image.Static
        assertEquals("GFX_alpha_img", spriteRes.name)
        val spriteFileRes = ParadoxLocationService.resolve(imgsByKey["icon"]!!.locationExpression, alphaDef, alphaInfo, toFile = true) as ParadoxLocationResolveResult.Image.Static
        assertEquals("gfx/icons/alpha_sprite.dds", spriteFileRes.name)
        assertSame(spriteTex, spriteFileRes.element)

        // Placeholder `GFX_$` with toFile = false vs toFile = true
        val phSpriteRes = ParadoxLocationService.resolve(imgsByKey["sprite"]!!.locationExpression, alphaDef, alphaInfo, toFile = false) as ParadoxLocationResolveResult.Image.Static
        assertEquals("GFX_alpha_img", phSpriteRes.name)
        val phSpriteFileRes = ParadoxLocationService.resolve(imgsByKey["sprite"]!!.locationExpression, alphaDef, alphaInfo, toFile = true) as ParadoxLocationResolveResult.Image.Static
        assertEquals("gfx/icons/alpha_sprite.dds", phSpriteFileRes.name)

        // Placeholder file path
        val phFileRes = ParadoxLocationService.resolve(imgsByKey["file_img"]!!.locationExpression, alphaDef, alphaInfo, toFile = true) as ParadoxLocationResolveResult.Image.Static
        assertEquals("gfx/icons/alpha_img.dds", phFileRes.name)
        assertSame(fileImg, phFileRes.element)

        // Dynamic (`int`) & Parameterized
        val dynRes = ParadoxLocationService.resolve(imgsByKey["dyn_img"]!!.locationExpression, alphaDef, alphaInfo) as ParadoxLocationResolveResult.Image.Dynamic
        assertEquals(DefaultStrings.dynamic, dynRes.message)

        val paramDef = defFile.block!!.propertyList[1]
        val paramRes = ParadoxLocationService.resolve(imgsByKey["icon"]!!.locationExpression, paramDef, paramDef.definitionInfo!!) as ParadoxLocationResolveResult.Image.Dynamic
        assertEquals(DefaultStrings.parameterized, paramRes.message)
    }

    // endregion
}
