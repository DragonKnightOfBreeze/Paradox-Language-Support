package icu.windea.pls.model

import org.junit.Assert
import org.junit.Test

/**
 * @see ReferenceLinkType
 */
class ReferenceLinkTypeTest {
    @Test
    fun cwtConfig_createLink_formatsDefaultAndExplicitGameType() {
        Assert.assertEquals("cwt:core:types/event", ReferenceLinkType.CwtConfig.createLink("types", "event"))
        Assert.assertEquals(
            "cwt:stellaris:types/civic_or_origin/origin",
            ReferenceLinkType.CwtConfig.createLink("types", "civic_or_origin/origin", ParadoxGameType.Stellaris),
        )
    }

    @Test
    fun scriptedVariable_createLink_handlesOptionalGameType() {
        Assert.assertEquals("pdx.sv:var_1", ReferenceLinkType.ScriptedVariable.createLink("var_1"))
        Assert.assertEquals("pdx.sv:stellaris:var_1", ReferenceLinkType.ScriptedVariable.createLink("var_1", ParadoxGameType.Stellaris))
    }

    @Test
    fun definition_createLink_handlesTypeExpressionAndGameType() {
        Assert.assertEquals("pdx.d:origin_default", ReferenceLinkType.Definition.createLink("origin_default"))
        Assert.assertEquals(
            "pdx.d:stellaris:origin_default",
            ReferenceLinkType.Definition.createLink("origin_default", gameType = ParadoxGameType.Stellaris),
        )
        Assert.assertEquals(
            "pdx.d:civic_or_origin.origin/origin_default",
            ReferenceLinkType.Definition.createLink("origin_default", typeExpression = "civic_or_origin.origin"),
        )
        Assert.assertEquals(
            "pdx.d:stellaris:civic_or_origin.origin/origin_default",
            ReferenceLinkType.Definition.createLink("origin_default", typeExpression = "civic_or_origin.origin", gameType = ParadoxGameType.Stellaris),
        )
    }

    @Test
    fun localisation_filePath_modifier_createLink() {
        Assert.assertEquals("pdx.l:loc_key", ReferenceLinkType.Localisation.createLink("loc_key", null))
        Assert.assertEquals("pdx.l:vic3:loc_key", ReferenceLinkType.Localisation.createLink("loc_key", ParadoxGameType.Vic3))

        Assert.assertEquals("pdx.p:common/test.txt", ReferenceLinkType.FilePath.createLink("common/test.txt"))
        Assert.assertEquals("pdx.p:ck3:common/test.txt", ReferenceLinkType.FilePath.createLink("common/test.txt", ParadoxGameType.Ck3))

        Assert.assertEquals("pdx.m:job_miner_add", ReferenceLinkType.Modifier.createLink("job_miner_add"))
        Assert.assertEquals("pdx.m:hoi4:army_org", ReferenceLinkType.Modifier.createLink("army_org", ParadoxGameType.Hoi4))
    }
}
