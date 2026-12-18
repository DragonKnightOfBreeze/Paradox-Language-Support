package icu.windea.pls.config.config

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.config.configGroup.CwtConfigGroup
import icu.windea.pls.cwt.psi.CwtFile
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.type.CwtExpressionType
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtFileConfig
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class CwtFileConfigTest : BasePlatformTestCase() {
    override fun getTestDataPath() = "src/test/testData"

    @Test
    fun testResolve_fileMetadataAndIntProperty() {
        val (file, fileConfig) = resolveBasicFile()

        assertEquals(file.name, fileConfig.name)
        assertEquals("common/test/file_config_basic.cwt", fileConfig.path)

        val prop = fileConfig.properties.associateBy { it.key }.getValue("prop_int")
        assertEquals("1", prop.value)
        assertEquals(CwtExpressionType.Int, prop.valueType)
        assertNull(prop.configs)
        assertEquals(CwtExpressionType.Int, prop.valueConfig!!.valueType)
    }

    @Test
    fun testResolve_scalarPropertyTypes() {
        val (_, fileConfig) = resolveBasicFile()
        val props = fileConfig.properties.associateBy { it.key }

        assertEquals("1.5", props.getValue("prop_float").value)
        assertEquals(CwtExpressionType.Float, props.getValue("prop_float").valueType)
        assertNull(props.getValue("prop_float").configs)
        assertEquals(CwtExpressionType.Float, props.getValue("prop_float").valueConfig!!.valueType)

        assertEquals("abc", props.getValue("prop_string").value)
        assertEquals(CwtExpressionType.String, props.getValue("prop_string").valueType)

        assertEquals("int", props.getValue("prop_ident").value)
        assertEquals(CwtExpressionType.String, props.getValue("prop_ident").valueType)

        assertEquals("yes", props.getValue("prop_bool_yes").value)
        assertEquals(CwtExpressionType.Boolean, props.getValue("prop_bool_yes").valueType)

        assertEquals("no", props.getValue("prop_bool_no").value)
        assertEquals(CwtExpressionType.Boolean, props.getValue("prop_bool_no").valueType)
    }

    @Test
    fun testResolve_blockPropertyAndOptions() {
        val (_, fileConfig) = resolveBasicFile()
        val p = fileConfig.properties.associateBy { it.key }.getValue("prop_block")

        assertEquals(CwtExpressionType.Block, p.valueType)
        assertNotNull(p.configs)
        assertEquals(3, p.configs!!.size)

        val v = p.valueConfig!!
        assertSame(p, v.propertyConfig)
        assertEquals(CwtExpressionType.Block, v.valueType)
        assertEquals(p.configs!!.size, v.configs!!.size)

        assertTrue(p.optionMetadata.required)
        assertEquals("warning", p.optionMetadata.severity)
    }

    @Test
    fun testResolve_topLevelValuesAndOptions() {
        val (_, fileConfig) = resolveBasicFile()
        assertEquals(2, fileConfig.values.size)
        val vMap = fileConfig.values.groupBy { it.value }

        val tagged = vMap.getValue("top_value1").single()
        assertEquals(CwtExpressionType.String, tagged.valueType)
        assertTrue(tagged.optionMetadata.tag)

        val quoted = vMap.getValue("top quoted").single()
        assertEquals(CwtExpressionType.String, quoted.valueType)
    }

    @Test
    fun testResolve_emptyBlockBoundary() {
        val (_, fileConfig) = resolveBoundariesFile()
        val p = fileConfig.properties.associateBy { it.key }.getValue("empty_block_prop")

        assertEquals(CwtExpressionType.Block, p.valueType)
        assertNotNull(p.configs)
        assertTrue(p.configs!!.isEmpty())
        val v = p.valueConfig!!
        assertNotNull(v.configs)
        assertTrue(v.configs!!.isEmpty())
    }

    @Test
    fun testResolve_numericFormatBoundaries() {
        val (_, fileConfig) = resolveBoundariesFile()
        val props = fileConfig.properties.associateBy { it.key }

        assertEquals(CwtExpressionType.Float, props.getValue("prop_float_no_leading_zero").valueType)
        assertEquals(".5", props.getValue("prop_float_no_leading_zero").value)
        assertEquals(CwtExpressionType.Int, props.getValue("prop_int_leading_zero").valueType)
        assertEquals("007", props.getValue("prop_int_leading_zero").value)
        assertEquals(CwtExpressionType.Int, props.getValue("prop_int_negative").valueType)
        assertEquals("-3", props.getValue("prop_int_negative").value)
        assertEquals(CwtExpressionType.Float, props.getValue("prop_float_negative").valueType)
        assertEquals("-0.75", props.getValue("prop_float_negative").value)
    }

    private fun resolveBasicFile(): Pair<CwtFile, CwtFileConfig> {
        myFixture.configureByFile("features/config/file_config_basic.test.cwt")
        val file = myFixture.file as CwtFile
        val configGroup = CwtConfigGroup.create(project, ParadoxGameType.Stellaris)
        return file to CwtFileConfig.resolve(file, configGroup, "common/test/file_config_basic.cwt")
    }

    private fun resolveBoundariesFile(): Pair<CwtFile, CwtFileConfig> {
        myFixture.configureByFile("features/config/file_config_boundaries.test.cwt")
        val file = myFixture.file as CwtFile
        val configGroup = CwtConfigGroup.create(project, ParadoxGameType.Stellaris)
        return file to CwtFileConfig.resolve(file, configGroup, "common/test/file_config_boundaries.cwt")
    }
}
