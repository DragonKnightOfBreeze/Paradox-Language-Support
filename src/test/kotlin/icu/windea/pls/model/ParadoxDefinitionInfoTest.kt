package icu.windea.pls.model

import icu.windea.pls.config.configExpression.CwtImageLocationExpression
import icu.windea.pls.config.configExpression.CwtLocalisationLocationExpression
import org.junit.Assert
import org.junit.Test

/**
 * @see ParadoxDefinitionInfo
 */
class ParadoxDefinitionInfoTest {
    @Test
    fun relatedImageInfo_isPrimaryKey_handlesPrimaryAndIconName() {
        val expr = CwtImageLocationExpression.resolve("icon")
        Assert.assertTrue(ParadoxDefinitionInfo.RelatedImageInfo("custom", expr, primary = true).isPrimaryKey())
        Assert.assertTrue(ParadoxDefinitionInfo.RelatedImageInfo("icon", expr).isPrimaryKey())
        Assert.assertTrue(ParadoxDefinitionInfo.RelatedImageInfo("ICON", expr).isPrimaryKey())
        Assert.assertFalse(ParadoxDefinitionInfo.RelatedImageInfo("portrait", expr).isPrimaryKey())
    }

    @Test
    fun relatedLocalisationInfo_isPrimaryKey_handlesPrimaryAndNameOrTitle() {
        val expr = CwtLocalisationLocationExpression.resolve("name")
        Assert.assertTrue(ParadoxDefinitionInfo.RelatedLocalisationInfo("custom", expr, primary = true).isPrimaryKey())
        Assert.assertTrue(ParadoxDefinitionInfo.RelatedLocalisationInfo("name", expr).isPrimaryKey())
        Assert.assertTrue(ParadoxDefinitionInfo.RelatedLocalisationInfo("TITLE", expr).isPrimaryKey())
        Assert.assertFalse(ParadoxDefinitionInfo.RelatedLocalisationInfo("desc", expr).isPrimaryKey())
    }
}
