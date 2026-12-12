package icu.windea.pls.config.config.delegated

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.config.config.CwtFileConfig
import icu.windea.pls.config.config.CwtLinkType
import icu.windea.pls.config.configGroup.CwtConfigGroup
import icu.windea.pls.cwt.psi.CwtFile
import icu.windea.pls.model.ParadoxGameType
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtLinkConfig
 */
@RunWith(JUnit4::class)
class CwtLinkConfigTest : BasePlatformTestCase() {
    @Test
    fun resolveForLocalisation_fromLinkConfig_setsFlagAndPreservesFields() {
        myFixture.configureByText(
            "links.cwt",
            """
            links = {
                owner = {
                    type = scope
                    input_scopes = { ship fleet }
                    output_scope = country
                }
            }
            """.trimIndent()
        )
        val file = myFixture.file as CwtFile
        val configGroup = CwtConfigGroup.create(project, ParadoxGameType.Stellaris)
        val fileConfig = CwtFileConfig.resolve(file, configGroup, "common/links.cwt")
        val prop = fileConfig.properties.single().properties!!.single()
        val regularLink = CwtLinkConfig.resolve(prop)!!
        Assert.assertFalse(regularLink.isLocalisationLink)

        val localisationLink = CwtLinkConfig.resolveForLocalisation(regularLink)

        Assert.assertNotSame(regularLink, localisationLink)
        Assert.assertTrue(localisationLink.isLocalisationLink)
        Assert.assertEquals(regularLink.name, localisationLink.name)
        Assert.assertEquals(CwtLinkType.Scope, localisationLink.type)
        Assert.assertEquals(regularLink.inputScopes, localisationLink.inputScopes)
        Assert.assertEquals(regularLink.outputScope, localisationLink.outputScope)
    }
}
