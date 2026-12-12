package icu.windea.pls

import org.junit.After
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.lang.reflect.Method

/**
 * @see ChronicleCapabilities
 */
@RunWith(JUnit4::class)
class ChronicleCapabilitiesTest {
    private val touchedProperties = mutableListOf<String>()

    @After
    fun clearTouchedProperties() {
        touchedProperties.forEach { System.clearProperty(it) }
        touchedProperties.clear()
    }

    private fun testKey(suffix: String): String {
        return "chronicle.test.capabilities.$suffix".also { touchedProperties.add(it) }
    }

    private fun privateMethod(name: String, vararg paramTypes: Class<*>): Method {
        return ChronicleCapabilities::class.java.getDeclaredMethod(name, *paramTypes).apply {
            isAccessible = true
        }
    }

    @Test
    fun getBooleanProperty_handlesMissingTrueAndFalseValues() {
        val method = privateMethod("getBooleanProperty", String::class.java, Boolean::class.javaPrimitiveType!!)
        val missingKey = testKey("bool.missing")
        Assert.assertFalse(method.invoke(ChronicleCapabilities, missingKey, false) as Boolean)
        Assert.assertTrue(method.invoke(ChronicleCapabilities, missingKey, true) as Boolean)

        val trueKey = testKey("bool.true")
        System.setProperty(trueKey, "true")
        Assert.assertTrue(method.invoke(ChronicleCapabilities, trueKey, false) as Boolean)

        val invalidKey = testKey("bool.invalid")
        System.setProperty(invalidKey, "yes")
        Assert.assertFalse(method.invoke(ChronicleCapabilities, invalidKey, true) as Boolean)
    }

    @Test
    fun getIntProperty_parsesClampsAndFallsBackToDefault() {
        val method = privateMethod("getIntProperty", String::class.java, Int::class.javaPrimitiveType!!, ClosedRange::class.java)
        val range = 0..40

        val missingKey = testKey("int.missing")
        Assert.assertEquals(4, method.invoke(ChronicleCapabilities, missingKey, 4, range))

        val invalidKey = testKey("int.invalid")
        System.setProperty(invalidKey, "abc")
        Assert.assertEquals(4, method.invoke(ChronicleCapabilities, invalidKey, 4, range))

        val belowKey = testKey("int.below")
        System.setProperty(belowKey, "-5")
        Assert.assertEquals(0, method.invoke(ChronicleCapabilities, belowKey, 4, range))

        val aboveKey = testKey("int.above")
        System.setProperty(aboveKey, "99")
        Assert.assertEquals(40, method.invoke(ChronicleCapabilities, aboveKey, 4, range))

        val inRangeKey = testKey("int.inRange")
        System.setProperty(inRangeKey, "12")
        Assert.assertEquals(12, method.invoke(ChronicleCapabilities, inRangeKey, 4, range))

        val unboundedKey = testKey("int.unbounded")
        System.setProperty(unboundedKey, "99")
        Assert.assertEquals(99, method.invoke(ChronicleCapabilities, unboundedKey, 4, null))
    }

    @Test
    fun getStringProperty_trimsAndHandlesBlankValues() {
        val method = privateMethod("getStringProperty", String::class.java, String::class.java)

        val missingKey = testKey("str.missing")
        Assert.assertEquals("fallback", method.invoke(ChronicleCapabilities, missingKey, "fallback"))

        val blankKey = testKey("str.blank")
        System.setProperty(blankKey, "   ")
        Assert.assertEquals("fallback", method.invoke(ChronicleCapabilities, blankKey, "fallback"))

        val paddedKey = testKey("str.padded")
        System.setProperty(paddedKey, "  gc,cpu  ")
        Assert.assertEquals("gc,cpu", method.invoke(ChronicleCapabilities, paddedKey, "fallback"))
    }

    @Test
    fun generalCacheAndBenchmarkDefaults_matchExpectedConstraints() {
        Assert.assertTrue(ChronicleCapabilities.General.maxDefinitionDepth in 0..40)
        Assert.assertTrue(ChronicleCapabilities.General.maxMatchCandidateSize in 0..640)
        Assert.assertTrue(ChronicleCapabilities.General.maxProcessedMatchCandidateSize in 0..160)
        Assert.assertTrue(ChronicleCapabilities.Benchmark.reportDir.isNotBlank())
    }
}
