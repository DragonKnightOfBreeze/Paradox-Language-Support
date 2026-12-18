package icu.windea.pls.csv.psi

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxCsvElementFactory
 */
@RunWith(JUnit4::class)
class ParadoxCsvElementFactoryTest : BasePlatformTestCase() {
    // region createColumn

    @Test
    fun createColumn_plain() {
        val column = ParadoxCsvElementFactory.createColumn(project, "foo")
        Assert.assertEquals("foo", column.text)
        Assert.assertEquals("foo", column.value)
    }

    @Test
    fun createColumn_quotedWhenNeeded() {
        val column = ParadoxCsvElementFactory.createColumn(project, "a;b")
        Assert.assertEquals("\"a;b\"", column.text)
        Assert.assertEquals("a;b", column.value)
    }

    // endregion

    // region createSeparator

    @Test
    fun createSeparator() {
        val separator = ParadoxCsvElementFactory.createSeparator(project)
        Assert.assertEquals(";", separator.text)
        Assert.assertEquals(ParadoxCsvElementTypes.SEPARATOR, separator.node.elementType)
    }

    // endregion
}
