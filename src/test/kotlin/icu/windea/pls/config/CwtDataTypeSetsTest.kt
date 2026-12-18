package icu.windea.pls.config

import org.junit.Assert
import org.junit.Test

/**
 * @see CwtDataTypeSets
 */
class CwtDataTypeSetsTest {
    @Test
    fun expandable_hasNoDuplicates() {
        val values = CwtDataTypeSets.Expandable
        Assert.assertEquals(values.size, values.distinct().size)
    }
}
