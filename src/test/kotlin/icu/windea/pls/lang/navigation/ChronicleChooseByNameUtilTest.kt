package icu.windea.pls.lang.navigation

import com.intellij.psi.search.GlobalSearchScope
import com.intellij.util.indexing.FindSymbolParameters
import org.junit.Assert
import org.junit.Test

/**
 * @see ChronicleChooseByNameUtil
 */
class ChronicleChooseByNameUtilTest {
    private fun params(localPattern: String) = FindSymbolParameters(localPattern, localPattern, GlobalSearchScope.EMPTY_SCOPE)

    @Test
    fun getNameToSearch_plainPatternWithoutDot_returnsOriginalName() {
        Assert.assertEquals("foo", ChronicleChooseByNameUtil.getNameToSearch("foo", params("foo")))
        Assert.assertEquals("event_1", ChronicleChooseByNameUtil.getNameToSearch("event_1", params("ev")))
    }

    @Test
    fun getNameToSearch_eventIdWithNamespacePrefix_prependsNamespacePrefix() {
        Assert.assertEquals("ns.1", ChronicleChooseByNameUtil.getNameToSearch("1", params("ns.1")))
        Assert.assertEquals("my_ns.10", ChronicleChooseByNameUtil.getNameToSearch("10", params("  my_ns.10")))
        Assert.assertEquals("ns.1", ChronicleChooseByNameUtil.getNameToSearch("1", params("\$\$ns.1")))
    }

    @Test
    fun getNameToSearch_leadingDotWithoutValidPrefix_returnsOriginalName() {
        Assert.assertEquals("1", ChronicleChooseByNameUtil.getNameToSearch("1", params(".1")))
        Assert.assertEquals("1", ChronicleChooseByNameUtil.getNameToSearch("1", params("  .1")))
        Assert.assertEquals("1", ChronicleChooseByNameUtil.getNameToSearch("1", params("\$.1")))
    }
}
