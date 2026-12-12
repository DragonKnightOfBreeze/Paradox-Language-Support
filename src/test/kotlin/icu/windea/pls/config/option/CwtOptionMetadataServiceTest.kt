package icu.windea.pls.config.option

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.config.config.CwtFileConfig
import icu.windea.pls.config.configGroup.CwtConfigGroup
import icu.windea.pls.cwt.psi.CwtFile
import icu.windea.pls.model.ParadoxGameType
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtOptionMetadataService
 * @see CwtOptionMetadata
 */
@RunWith(JUnit4::class)
class CwtOptionMetadataServiceTest : BasePlatformTestCase() {
    @Test
    fun process_flagOptions_setDistinctFlags() {
        myFixture.configureByText(
            "options.cwt",
            """
            ## inherit
            inherit_prop = int
            ## primary
            primary_prop = int
            ## required
            required_prop = int
            """.trimIndent()
        )
        val file = myFixture.file as CwtFile
        val configGroup = CwtConfigGroup.create(project, ParadoxGameType.Stellaris)
        val fileConfig = CwtFileConfig.resolve(file, configGroup, "common/options.cwt")
        val props = fileConfig.properties.associateBy { it.key }

        val inheritMeta = props.getValue("inherit_prop").optionMetadata
        Assert.assertTrue(inheritMeta.inherit)
        Assert.assertFalse(inheritMeta.primary)

        val primaryMeta = props.getValue("primary_prop").optionMetadata
        Assert.assertTrue(primaryMeta.primary)
        Assert.assertFalse(primaryMeta.inherit)

        val requiredMeta = props.getValue("required_prop").optionMetadata
        Assert.assertTrue(requiredMeta.required)
    }
}
