package icu.windea.pls.model

import org.junit.Assert
import org.junit.Test

/**
 * `model/_extensions.kt` 中模型扩展函数的单元测试。
 */
class ModelExtensionsTest {
    @Test
    fun orSpecific_filtersNullAndCore() {
        val nullType: ParadoxGameType? = null
        Assert.assertNull(nullType.orSpecific())
        Assert.assertNull(ParadoxGameType.Core.orSpecific())
        Assert.assertEquals(ParadoxGameType.Stellaris, ParadoxGameType.Stellaris.orSpecific())
    }
}
