package icu.windea.pls.core.match.similarity

import icu.windea.pls.test.collectMatrixFailures
import org.junit.Assert
import org.junit.Test

/**
 * @see SimilarityMatchService
 */
class SimilarityMatchServiceExtraTest {
    @Test
    fun planetModifier_test_1() {
        val inputs = listOf(
            "planet_modifier",
            "planet_modifie",
            "planet_modifer",
            "planet_modifir",
        )
        val candidates = listOf("planet_limit", "planet_modifier")
        collectMatrixFailures("planetModifier_test_1 matrix") {
            for (input in inputs) {
                runCase(input) {
                    val results = SimilarityMatchService.findBestMatches(input, candidates)
                    Assert.assertEquals("planet_modifier", results.firstOrNull()?.value)
                }
            }
        }
    }

    @Test
    fun triggeredPlanetModifier_test_1() {
        val inputs = listOf(
            "triggerred_planet_modifier",
            "triggerred_planet_modifie",
            "triggerred_planet_modifer",
            "triggerred_planet_modifir",
        )
        val candidates = listOf("triggerred_army_modifier", "triggerred_planet_modifier", "triggerred_country_modifier")
        collectMatrixFailures("triggeredPlanetModifier_test_1 matrix") {
            for (input in inputs) {
                runCase(input) {
                    val results = SimilarityMatchService.findBestMatches(input, candidates)
                    Assert.assertEquals("triggerred_planet_modifier", results.firstOrNull()?.value)
                }
            }
        }
    }

    @Test
    fun triggeredPlanetModifier_test_2() {
        val inputs = listOf(
            "triggerred_planet_modifier",
            "triggerred_planet_modifie",
            "triggerred_planet_modifer",
            "triggerred_planet_modifir",
        )
        val candidates = listOf("triggerred_army_modifier", "triggerred_planet_modifier", "triggerred_country_modifier")
        collectMatrixFailures("triggeredPlanetModifier_test_2 matrix") {
            for (input in inputs) {
                runCase(input) {
                    val results = SimilarityMatchService.findBestMatches(input, candidates)
                    Assert.assertEquals(
                        listOf("triggerred_planet_modifier", "triggerred_army_modifier", "triggerred_country_modifier"),
                        results.map { it.value },
                    )
                }
            }
        }
    }
}
