package icu.windea.pls.model.scope

import org.junit.Assert
import org.junit.Test

/**
 * @see ParadoxScopeResolver
 * @see ParadoxScope
 * @see ParadoxScopeContext
 */
class ParadoxScopeResolverTest {
    @Test
    fun getScopeId_normalizesCaseSpacesAndAllAlias() {
        Assert.assertEquals(ParadoxScopeConstants.anyScope, ParadoxScopeResolver.getScopeId("all"))
        Assert.assertEquals(ParadoxScopeConstants.anyScope, ParadoxScopeResolver.getScopeId("ALL"))
        Assert.assertEquals(ParadoxScopeConstants.anyScope, ParadoxScopeResolver.getScopeId("Any"))
        Assert.assertEquals("galactic_object", ParadoxScopeResolver.getScopeId("Galactic Object"))
    }

    @Test
    fun resolveScope_and_getScopeByIndex_handleSpecialAndDefaultScopes() {
        Assert.assertSame(ParadoxScope.Any, ParadoxScopeResolver.resolveScope("any"))
        Assert.assertSame(ParadoxScope.Any, ParadoxScopeResolver.resolveScope("all"))
        Assert.assertSame(ParadoxScope.Unknown, ParadoxScopeResolver.resolveScope("?"))
        Assert.assertSame(ParadoxScope.Any, ParadoxScopeResolver.getScopeByIndex(-1))
        Assert.assertSame(ParadoxScope.Unknown, ParadoxScopeResolver.getScopeByIndex(-2))

        val country = ParadoxScopeResolver.resolveScope("country")
        val countryAgain = ParadoxScopeResolver.resolveScope("country")
        Assert.assertSame(country, countryAgain)
        Assert.assertSame(country, ParadoxScopeResolver.getScopeByIndex(country.index))
    }

    @Test
    fun resolveScopeContext_fromMap_stopsPrevStackOnGap() {
        Assert.assertNull(ParadoxScopeResolver.resolveScopeContext(mapOf("root" to "country")))

        val ctx = ParadoxScopeResolver.resolveScopeContext(
            mapOf(
                "this" to "planet",
                "root" to "country",
                "from" to "fleet",
                "fromfrom" to "ship",
                "prev" to "system",
                "prevprevprev" to "galaxy", // prev2 missing -> prev3 ignored in contiguous stack
            )
        )!!
        Assert.assertEquals("planet", ctx.scope.id)
        Assert.assertEquals("country", ctx.rootScope?.id)
        Assert.assertEquals("fleet", ctx.fromScope?.id)
        Assert.assertEquals("ship", ctx.from2Scope?.id)
        Assert.assertEquals("system", ctx.prevScope?.id)
        Assert.assertNull(ctx.prev2Scope)
        Assert.assertNull(ctx.prev3Scope)
    }

    @Test
    fun resolveNextScopeContext_pushesPrevStackAndHandlesIsFrom() {
        val base = ParadoxScopeResolver.resolveScopeContext(
            mapOf(
                "this" to "country",
                "root" to "country",
                "from" to "planet",
            )
        )!!

        // null pushScope transfers current context directly
        Assert.assertSame(base, base.resolveNext(null as String?))

        val normalNext = base.resolveNext("fleet", isFrom = false)
        Assert.assertEquals("fleet", normalNext.scope.id)
        Assert.assertEquals("country", normalNext.rootScope?.id)
        Assert.assertEquals("planet", normalNext.fromScope?.id)
        Assert.assertSame(base, normalNext.prev)

        val fromNext = base.resolveNext("ship", isFrom = true)
        Assert.assertEquals("ship", fromNext.scope.id)
        Assert.assertNull(fromNext.rootScope)
        Assert.assertNull(fromNext.fromScope)
        Assert.assertSame(base, fromNext.prev)
    }

    @Test
    fun toScopeMap_toScopeIdMap_and_toPresentableString() {
        val ctx = ParadoxScopeResolver.resolveScopeContext(
            mapOf(
                "this" to "country",
                "root" to "country",
                "from" to "planet",
                "prev" to "system",
            )
        )!!
        Assert.assertEquals(
            mapOf("this" to "country", "root" to "country", "from" to "planet", "prev" to "system"),
            ctx.toScopeIdMap(),
        )
        Assert.assertEquals(
            mapOf("this" to "country", "root" to "country"),
            ctx.toScopeIdMap(showFrom = false, showPrev = false),
        )
        Assert.assertEquals("this = country, root = country", ctx.toPresentableString(", ", showFrom = false, showPrev = false))
    }
}
