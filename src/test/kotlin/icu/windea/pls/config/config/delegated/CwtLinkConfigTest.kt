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

    @Test
    fun resolve_returnsNullWhenFromDataOrFromArgumentMissingDataSources() {
        myFixture.configureByText(
            "links_invalid.cwt",
            """
            links = {
                bad_data = {
                    from_data = yes
                }
                bad_arg = {
                    from_argument = yes
                }
                scalar_link = scalar
            }
            """.trimIndent()
        )
        val file = myFixture.file as CwtFile
        val configGroup = CwtConfigGroup.create(project, ParadoxGameType.Stellaris)
        val fileConfig = CwtFileConfig.resolve(file, configGroup, "common/links_invalid.cwt")
        val props = fileConfig.properties.single().properties!!

        Assert.assertNull(CwtLinkConfig.resolve(props[0]))
        Assert.assertNull(CwtLinkConfig.resolve(props[1]))
        Assert.assertNull(CwtLinkConfig.resolve(props[2]))
    }

    @Test
    fun delegatedWith_selectsRequestedDataSourceIndexOrReturnsNullOnOutOfBounds() {
        myFixture.configureByText(
            "links_multi.cwt",
            """
            links = {
                target = {
                    type = scope
                    from_data = yes
                    prefix = target:
                    data_source = <ship>
                    data_source = <planet>
                    for_definition_type = ship
                }
            }
            """.trimIndent()
        )
        val file = myFixture.file as CwtFile
        val configGroup = CwtConfigGroup.create(project, ParadoxGameType.Stellaris)
        val fileConfig = CwtFileConfig.resolve(file, configGroup, "common/links_multi.cwt")
        val prop = fileConfig.properties.single().properties!!.single()
        val link = CwtLinkConfig.resolve(prop)!!

        Assert.assertEquals(0, link.dataSourceIndex)
        Assert.assertEquals("<ship>", link.dataSourceExpression?.expressionString)
        Assert.assertSame(link, CwtLinkConfig.delegatedWith(link, 0))

        val second = CwtLinkConfig.delegatedWith(link, 1)!!
        Assert.assertEquals(1, second.dataSourceIndex)
        Assert.assertEquals("<planet>", second.dataSourceExpression?.expressionString)
        Assert.assertEquals(second.dataSourceExpression, second.configExpression)
        Assert.assertEquals("ship", second.forDefinitionType)

        Assert.assertNull(CwtLinkConfig.delegatedWith(link, -1))
        Assert.assertNull(CwtLinkConfig.delegatedWith(link, 2))
    }
}
