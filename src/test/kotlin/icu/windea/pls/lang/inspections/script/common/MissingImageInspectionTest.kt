package icu.windea.pls.lang.inspections.script.common

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.indexing.FileBasedIndex
import icu.windea.pls.lang.inspections.ChronicleInspectionBundle
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import icu.windea.pls.test.dsl.configureByText
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see MissingImageInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class MissingImageInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections_script")
        markConfigDirectory("features/inspections_script/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    private fun enableInspection(configure: MissingImageInspection.() -> Unit) {
        val inspection = MissingImageInspection().apply(configure)
        myFixture.enableInspections(inspection)
    }

    // region Definitions

    @Test
    fun checkForDefinitions_requiredAndPrimaryMissing_reportsWarnings() {
        enableInspection {
            checkForDefinitions = true
            checkPrimaryForDefinitions = true
            checkOptionalForDefinitions = false
            checkForModifiers = false
        }

        val m1 = ChronicleInspectionBundle.message("script.missingImage.desc.1", "gfx/test/item_a.dds")
        val m2 = ChronicleInspectionBundle.message("script.missingImage.desc.1", "gfx/test/item_a_icon.dds")
        markFileInfo(ParadoxGameType.Stellaris, "common/test_image_items/test.txt")
        myFixture.configureByText("test.txt") {
            """
            ${weakWarning(m1)}${weakWarning(m2)}item_a${weakWarningEnd()}${weakWarningEnd()} = {}
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun checkPrimaryForDefinitions_disabled_onlyReportsRequired() {
        enableInspection {
            checkForDefinitions = true
            checkPrimaryForDefinitions = false
            checkOptionalForDefinitions = false
            checkForModifiers = false
        }

        val m1 = ChronicleInspectionBundle.message("script.missingImage.desc.1", "gfx/test/item_a.dds")
        markFileInfo(ParadoxGameType.Stellaris, "common/test_image_items/test.txt")
        myFixture.configureByText("test.txt") {
            """
            ${weakWarning(m1)}item_a${weakWarningEnd()} = {}
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun checkOptionalForDefinitions_enabled_reportsOptionalToo() {
        enableInspection {
            checkForDefinitions = true
            checkPrimaryForDefinitions = false
            checkOptionalForDefinitions = true
            checkForModifiers = false
        }

        val m1 = ChronicleInspectionBundle.message("script.missingImage.desc.1", "gfx/test/item_a.dds")
        val m2 = ChronicleInspectionBundle.message("script.missingImage.desc.1", "gfx/test/item_a_icon.dds")
        val m3 = ChronicleInspectionBundle.message("script.missingImage.desc.1", "gfx/test/item_a_opt.dds")
        markFileInfo(ParadoxGameType.Stellaris, "common/test_image_items/test.txt")
        myFixture.configureByText("test.txt") {
            """
            ${weakWarning(m1)}${weakWarning(m2)}${weakWarning(m3)}item_a${weakWarningEnd()}${weakWarningEnd()}${weakWarningEnd()} = {}
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun checkForDefinitions_presentImages_noWarning() {
        enableInspection {
            checkForDefinitions = true
            checkPrimaryForDefinitions = true
            checkOptionalForDefinitions = false
            checkForModifiers = false
        }

        val img1 = myFixture.addFileToProject("gfx/test/item_a.dds", "").virtualFile
        img1.injectFileInfo(ParadoxGameType.Stellaris, "gfx/test/item_a.dds")
        FileBasedIndex.getInstance().requestReindex(img1)
        val img2 = myFixture.addFileToProject("gfx/test/item_a_icon.dds", "").virtualFile
        img2.injectFileInfo(ParadoxGameType.Stellaris, "gfx/test/item_a_icon.dds")
        FileBasedIndex.getInstance().requestReindex(img2)

        markFileInfo(ParadoxGameType.Stellaris, "common/test_image_items/test.txt")
        myFixture.configureByText("test.txt") {
            """
            item_a = {}
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun checkForDefinitions_propertyAndSpriteDescriptions() {
        enableInspection {
            checkForDefinitions = true
            checkPrimaryForDefinitions = true
            checkOptionalForDefinitions = false
            checkForModifiers = false
        }

        val refFile = myFixture.addFileToProject("00_items.txt", "item_a = {}").virtualFile
        refFile.injectFileInfo(ParadoxGameType.Stellaris, "common/test_image_items/00_items.txt")
        FileBasedIndex.getInstance().requestReindex(refFile)

        val mProp = ChronicleInspectionBundle.message("script.missingImage.desc.3", "icon")
        val mSprite = ChronicleInspectionBundle.message("script.missingImage.desc.2", "GFX_item_b")
        markFileInfo(ParadoxGameType.Stellaris, "common/test_image_prop_items/test.txt")
        myFixture.configureByText("test.txt") {
            """
            ${weakWarning(mProp)}${weakWarning(mSprite)}item_b${weakWarningEnd()}${weakWarningEnd()} = {
                icon = item_a
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    // endregion

    // region Modifiers

    @Test
    fun checkForModifiers_missingIcon_reportsWarning() {
        enableInspection {
            checkForDefinitions = false
            checkForModifiers = true
            checkModifierIcons = true
        }

        val m1 = ChronicleInspectionBundle.message("script.missingImage.desc.1", "gfx/interface/icons/modifiers/mod_pop_happiness")
        markFileInfo(ParadoxGameType.Stellaris, "common/test_image_items/test.txt")
        myFixture.configureByText("test.txt") {
            """
            item_a = {
                mod_ref = ${weakWarning(m1)}pop_happiness${weakWarningEnd()}
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun checkForModifiers_presentIcon_noWarning() {
        enableInspection {
            checkForDefinitions = false
            checkForModifiers = true
            checkModifierIcons = true
        }

        val modImg = myFixture.addFileToProject("gfx/interface/icons/modifiers/mod_pop_happiness.dds", "").virtualFile
        modImg.injectFileInfo(ParadoxGameType.Stellaris, "gfx/interface/icons/modifiers/mod_pop_happiness.dds")
        FileBasedIndex.getInstance().requestReindex(modImg)

        markFileInfo(ParadoxGameType.Stellaris, "common/test_image_items/test.txt")
        myFixture.configureByText("test.txt") {
            """
            item_a = {
                mod_ref = pop_happiness
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    // endregion
}
