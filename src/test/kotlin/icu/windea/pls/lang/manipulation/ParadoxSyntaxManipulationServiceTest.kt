package icu.windea.pls.lang.manipulation

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.psi.util.siblings
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.psi.properties
import icu.windea.pls.lang.resolve.ParadoxSyntaxService
import icu.windea.pls.script.formatter.ParadoxScriptCodeStyleSettings
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxSyntaxManipulationService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxSyntaxManipulationServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    private fun firstPropertyAndSeparator(text: String): Pair<ParadoxScriptProperty, com.intellij.psi.PsiElement> {
        val file = myFixture.configureByText("syntax_manipulation.test.txt", text) as ParadoxScriptFile
        val property = file.properties().first()
        val separator = property.propertyKey.siblings(withSelf = false).first { ParadoxSyntaxService.isPropertySeparator(it) }
        return property to separator
    }

    // region reformatAroundPropertySeparator

    @Test
    fun testReformatAroundPropertySeparator_addsSpacesWhenSettingEnabled() {
        val (property, separator) = firstPropertyAndSeparator("k=v")
        val settings = ParadoxScriptCodeStyleSettings.getInstance(property.containingFile)
        val prev = settings.SPACE_AROUND_PROPERTY_SEPARATOR
        settings.SPACE_AROUND_PROPERTY_SEPARATOR = true
        try {
            WriteCommandAction.runWriteCommandAction(project) {
                ParadoxSyntaxManipulationService.reformatAroundPropertySeparator(property, separator, project)
            }
            Assert.assertEquals("k = v", property.text)
        } finally {
            settings.SPACE_AROUND_PROPERTY_SEPARATOR = prev
        }
    }

    @Test
    fun testReformatAroundPropertySeparator_safeCallAssignOmitsLeadingSpace() {
        val (property, separator) = firstPropertyAndSeparator("k ? = v")
        val settings = ParadoxScriptCodeStyleSettings.getInstance(property.containingFile)
        val prev = settings.SPACE_AROUND_PROPERTY_SEPARATOR
        settings.SPACE_AROUND_PROPERTY_SEPARATOR = true
        try {
            WriteCommandAction.runWriteCommandAction(project) {
                ParadoxSyntaxManipulationService.reformatAroundPropertySeparator(property, separator, project)
            }
            // SAFE_CALL_ASSIGN_SIGN (`? =`) keeps `?` attached to key and only inserts space after `=`
            Assert.assertEquals("k? = v", property.text)
        } finally {
            settings.SPACE_AROUND_PROPERTY_SEPARATOR = prev
        }
    }

    @Test
    fun testReformatAroundPropertySeparator_removesSpacesWhenSettingDisabled() {
        val (property, separator) = firstPropertyAndSeparator("k = v")
        val settings = ParadoxScriptCodeStyleSettings.getInstance(property.containingFile)
        val prev = settings.SPACE_AROUND_PROPERTY_SEPARATOR
        settings.SPACE_AROUND_PROPERTY_SEPARATOR = false
        try {
            WriteCommandAction.runWriteCommandAction(project) {
                ParadoxSyntaxManipulationService.reformatAroundPropertySeparator(property, separator, project)
            }
            Assert.assertEquals("k=v", property.text)
        } finally {
            settings.SPACE_AROUND_PROPERTY_SEPARATOR = prev
        }
    }

    // endregion

    // region replacePropertySeparator

    @Test
    fun testReplacePropertySeparator_normalToSafeAndBack() {
        val (property, separator) = firstPropertyAndSeparator("k = v")
        WriteCommandAction.runWriteCommandAction(project) {
            ParadoxSyntaxManipulationService.replacePropertySeparator(separator, project, "?=")
        }
        Assert.assertEquals("k ?= v", property.text)

        val updatedSeparator = property.propertyKey.siblings(withSelf = false).first { ParadoxSyntaxService.isPropertySeparator(it) }
        WriteCommandAction.runWriteCommandAction(project) {
            ParadoxSyntaxManipulationService.replacePropertySeparator(updatedSeparator, project, "=")
        }
        Assert.assertEquals("k = v", property.text)
    }

    @Test
    fun testReplacePropertySeparator_safeCallAssign() {
        val (property, separator) = firstPropertyAndSeparator("k = v")
        WriteCommandAction.runWriteCommandAction(project) {
            ParadoxSyntaxManipulationService.replacePropertySeparator(separator, project, "? =")
        }
        Assert.assertEquals("k? = v", property.text)
    }

    // endregion
}
