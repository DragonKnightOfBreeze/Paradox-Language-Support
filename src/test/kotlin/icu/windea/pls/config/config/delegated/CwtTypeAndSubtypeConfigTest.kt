package icu.windea.pls.config.config.delegated

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.config.config.CwtFileConfig
import icu.windea.pls.config.config.stringValue
import icu.windea.pls.config.configGroup.CwtConfigGroup
import icu.windea.pls.cwt.psi.CwtFile
import icu.windea.pls.model.ParadoxGameType
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtTypeConfig
 * @see CwtSubtypeConfig
 */
@RunWith(JUnit4::class)
class CwtTypeAndSubtypeConfigTest : BasePlatformTestCase() {
    @Test
    fun typeConfig_resolve_extractsFieldsOptionsAndSubtypes() {
        val fileConfig = resolveFileConfig(
            """
            types = {
                ## type_key_filter <> { ignored_key }
                ## type_key_regex = ^civic_
                ## starts_with = civic_
                ## graph_related_types = { ethic government }
                type[civic] = {
                    path = "game/common/governments/civics"
                    path_file = "00_civics.txt"
                    path_extension = .txt
                    path_strict = yes
                    path_pattern = "common/governments/civics/*.txt"
                    base_type = civic_base
                    name_field = name
                    name_from_file = yes
                    type_per_file = yes
                    skip_root_key = { root_a root_b }
                    type_key_prefix = prefix_
                    unique = yes
                    severity = warning
                    ## type_key_filter = { origin_a }
                    ## only_if_not = { civic_only }
                    ## group = origin_group
                    subtype[origin] = {
                        is_origin = yes
                    }
                }
            }
            """.trimIndent()
        )
        val typeProp = fileConfig.properties.single().properties!!.single()
        val typeConfig = CwtTypeConfig.resolve(typeProp)

        assertNotNull(typeConfig)
        typeConfig!!
        assertEquals("civic", typeConfig.name)
        assertEquals("civic_base", typeConfig.baseType)
        assertEquals(setOf("common/governments/civics"), typeConfig.paths)
        assertEquals("00_civics.txt", typeConfig.pathFile)
        assertEquals("txt", typeConfig.pathExtension)
        assertTrue(typeConfig.pathStrict)
        assertEquals(setOf("common/governments/civics/*.txt"), typeConfig.pathPatterns)
        assertEquals("name", typeConfig.nameField)
        assertTrue(typeConfig.nameFromFile)
        assertTrue(typeConfig.typePerFile)
        assertEquals(listOf(listOf("root_a", "root_b")), typeConfig.skipRootKey)
        assertEquals("prefix_", typeConfig.typeKeyPrefix)
        assertEquals("prefix_", typeConfig.typeKeyPrefixConfig?.stringValue)
        assertEquals(false, typeConfig.typeKeyFilter?.operator)
        assertEquals(setOf("ignored_key"), typeConfig.typeKeyFilter?.value)
        assertEquals("^civic_", typeConfig.typeKeyRegex?.pattern)
        assertEquals("civic_", typeConfig.startsWith)
        assertTrue(typeConfig.unique)
        assertEquals("warning", typeConfig.severity)
        assertEquals(setOf("ethic", "government"), typeConfig.graphRelatedTypes)

        val subtypeConfig = typeConfig.subtypes["origin"]
        assertNotNull(subtypeConfig)
        subtypeConfig!!
        assertEquals("origin", subtypeConfig.name)
        assertEquals(true, subtypeConfig.typeKeyFilter?.operator)
        assertEquals(setOf("origin_a"), subtypeConfig.typeKeyFilter?.value)
        assertEquals(setOf("civic_only"), subtypeConfig.onlyIfNot)
        assertEquals("origin_group", subtypeConfig.group)
    }

    @Test
    fun typeConfig_resolve_resetsSelfReferentialBaseTypeAndRejectsInvalidInputs() {
        val fileConfig = resolveFileConfig(
            """
            types = {
                type[self_ref] = {
                    base_type = self_ref
                    path = "game/common/self_ref"
                }
                type[empty] = {}
                not_a_type = {
                    path = "game/common/other"
                }
            }
            """.trimIndent()
        )
        val props = fileConfig.properties.single().properties!!

        val selfRef = CwtTypeConfig.resolve(props[0])
        assertNotNull(selfRef)
        assertNull(selfRef!!.baseType)

        assertNull(CwtTypeConfig.resolve(props[1]))
        assertNull(CwtTypeConfig.resolve(props[2]))
    }

    @Test
    fun subtypeConfig_resolve_extractsRegexStartsWithAndRejectsInvalidKey() {
        val fileConfig = resolveFileConfig(
            """
            root = {
                ## type_key_regex = ^sub_
                ## starts_with = sub_
                subtype[special] = {
                    flag = yes
                }
                plain_prop = {
                    flag = yes
                }
            }
            """.trimIndent()
        )
        val props = fileConfig.properties.single().properties!!

        val subtype = CwtSubtypeConfig.resolve(props[0])
        assertNotNull(subtype)
        assertEquals("special", subtype!!.name)
        assertEquals("^sub_", subtype.typeKeyRegex?.pattern)
        assertEquals("sub_", subtype.startsWith)
        assertFalse(props[1].key.startsWith("subtype["))
        assertNull(CwtSubtypeConfig.resolve(props[1]))
    }

    private fun resolveFileConfig(text: String): CwtFileConfig {
        myFixture.configureByText("types.cwt", text)
        val file = myFixture.file as CwtFile
        val configGroup = CwtConfigGroup.create(project, ParadoxGameType.Stellaris)
        return CwtFileConfig.resolve(file, configGroup, "common/types.cwt")
    }
}
