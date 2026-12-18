package icu.windea.pls.script.psi

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxScriptElementFactory
 */
@RunWith(JUnit4::class)
class ParadoxScriptElementFactoryTest : BasePlatformTestCase() {
    // region createScriptedVariableValueFromText

    @Test
    fun createScriptedVariableValueFromText_number() {
        val value = ParadoxScriptElementFactory.createScriptedVariableValueFromText(project, "42")
        Assert.assertTrue(value is ParadoxScriptInt)
        Assert.assertEquals("42", value.text)
        Assert.assertEquals("42", value.value)
    }

    @Test
    fun createScriptedVariableValueFromText_string() {
        val value = ParadoxScriptElementFactory.createScriptedVariableValueFromText(project, "\"foo bar\"")
        Assert.assertTrue(value is ParadoxScriptString)
        Assert.assertEquals("\"foo bar\"", value.text)
        Assert.assertEquals("foo bar", value.value)
    }

    // endregion

    // region createProperty

    @Test
    fun createProperty_plain() {
        val property = ParadoxScriptElementFactory.createProperty(project, "foo", "bar")
        Assert.assertEquals("foo = bar", property.text)
        Assert.assertEquals("foo", property.name)
        Assert.assertEquals("bar", property.value)
    }

    @Test
    fun createProperty_quotedWhenNeededAndCustomSeparator() {
        val property = ParadoxScriptElementFactory.createProperty(project, "foo bar", "baz qux", " >= ")
        Assert.assertEquals("\"foo bar\" >= \"baz qux\"", property.text)
        Assert.assertEquals("foo bar", property.name)
        Assert.assertEquals("baz qux", property.value)
    }

    // endregion
}
