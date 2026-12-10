package cl.udec.cocinavecina.rules;

import cl.udec.cocinavecina.model.Allergen;
import cl.udec.cocinavecina.model.RiskIngredient;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Set;

import static cl.udec.cocinavecina.support.Assertions.assertApiError;
import static org.assertj.core.api.Assertions.assertThatCode;

class OfferRulesTest {
    private final Instant now = Instant.parse("2026-01-10T12:00:00Z");

    @Test
    void timesAcceptedWhenInsideWindow() {
        assertThatCode(() -> OfferRules.validateTimes(
            now, now.minus(Duration.ofMinutes(10)), now.plus(Duration.ofMinutes(60))
        )).doesNotThrowAnyException();
    }

    @Test
    void futurePreparationRejected() {
        assertApiError(
            () -> OfferRules.validateTimes(now, now.plusSeconds(1), now.plus(Duration.ofMinutes(60))),
            422, "RB-1"
        );
    }

    @Test
    void durationShorterThan20MinutesRejected() {
        final Instant prepared = now.minus(Duration.ofMinutes(1));
        assertApiError(
            () -> OfferRules.validateTimes(now, prepared, now.plus(Duration.ofMinutes(19))), 422, "RB-1"
        );
    }

    @Test
    void durationOfExactly20MinutesAccepted() {
        final Instant prepared = now.minus(Duration.ofMinutes(1));
        assertThatCode(() -> OfferRules.validateTimes(now, prepared, now.plus(Duration.ofMinutes(20))))
            .doesNotThrowAnyException();
    }

    @Test
    void expiryBeyond210MinutesAfterPreparationRejected() {
        final Instant prepared = now.minus(Duration.ofMinutes(60));
        assertApiError(
            () -> OfferRules.validateTimes(now, prepared, now.plus(Duration.ofMinutes(151))), 422, "RB-1"
        );
    }

    @Test
    void expiryExactly210MinutesAfterPreparationAccepted() {
        final Instant prepared = now.minus(Duration.ofMinutes(60));
        assertThatCode(() -> OfferRules.validateTimes(now, prepared, now.plus(Duration.ofMinutes(150))))
            .doesNotThrowAnyException();
    }

    @Test
    void validPricesAccepted() {
        assertThatCode(() -> OfferRules.validatePrices(1000, 500)).doesNotThrowAnyException();
        assertThatCode(() -> OfferRules.validatePrices(1000, 1000)).doesNotThrowAnyException();
        assertThatCode(() -> OfferRules.validatePrices(3500, 2000)).doesNotThrowAnyException();
    }

    @Test
    void minPriceBelowHalfOfBaseRejected() {
        assertApiError(() -> OfferRules.validatePrices(1000, 400), 422, "RB-2");
    }

    @Test
    void minPriceAboveBaseRejected() {
        assertApiError(() -> OfferRules.validatePrices(1000, 1100), 422, "RB-2");
    }

    @Test
    void pricesNotMultipleOf100Rejected() {
        assertApiError(() -> OfferRules.validatePrices(1050, 600), 422, "RB-2");
        assertApiError(() -> OfferRules.validatePrices(1000, 550), 422, "RB-2");
    }

    @Test
    void nonPositiveBasePriceRejected() {
        assertApiError(() -> OfferRules.validatePrices(0, 0), 422, "RB-2");
        assertApiError(() -> OfferRules.validatePrices(-100, -100), 422, "RB-2");
    }

    @Test
    void portionsBoundaries() {
        assertThatCode(() -> OfferRules.validatePortions(1)).doesNotThrowAnyException();
        assertThatCode(() -> OfferRules.validatePortions(50)).doesNotThrowAnyException();
        assertApiError(() -> OfferRules.validatePortions(0), 422, "RF-2");
        assertApiError(() -> OfferRules.validatePortions(51), 422, "RF-2");
    }

    @Test
    void allergensMustBeDeclared() {
        assertApiError(() -> OfferRules.validateAllergens(null), 422, "RF-2");
        assertApiError(() -> OfferRules.validateAllergens(Set.of()), 422, "RF-2");
    }

    @Test
    void noneKnownCannotBeCombined() {
        assertApiError(
            () -> OfferRules.validateAllergens(EnumSet.of(Allergen.NONE_KNOWN, Allergen.MILK)), 422, "RF-2"
        );
    }

    @Test
    void validAllergenSetsAccepted() {
        assertThatCode(() -> OfferRules.validateAllergens(EnumSet.of(Allergen.NONE_KNOWN)))
            .doesNotThrowAnyException();
        assertThatCode(() -> OfferRules.validateAllergens(EnumSet.of(Allergen.MILK, Allergen.EGG)))
            .doesNotThrowAnyException();
    }

    @Test
    void excludedIngredientsRejected() {
        assertApiError(
            () -> OfferRules.validateNoExcludedIngredients(EnumSet.of(RiskIngredient.ALCOHOL)), 422, "RB-7"
        );
    }

    @Test
    void emptyOrNullExcludedIngredientsAccepted() {
        assertThatCode(() -> OfferRules.validateNoExcludedIngredients(null)).doesNotThrowAnyException();
        assertThatCode(() -> OfferRules.validateNoExcludedIngredients(Set.of())).doesNotThrowAnyException();
    }

    @Test
    void onlyAllowedRadiiAccepted() {
        for (final int radius : new int[] {500, 1500, 3000, 5000}) {
            assertThatCode(() -> OfferRules.validateRadius(radius)).doesNotThrowAnyException();
        }
        assertApiError(() -> OfferRules.validateRadius(1000), 422, "RF-4");
        assertApiError(() -> OfferRules.validateRadius(0), 422, "RF-4");
    }

    @Test
    void coordinatesRange() {
        assertThatCode(() -> OfferRules.validateCoordinates(-36.827, -73.05)).doesNotThrowAnyException();
        assertThatCode(() -> OfferRules.validateCoordinates(90, 180)).doesNotThrowAnyException();
        assertApiError(() -> OfferRules.validateCoordinates(91, 0), 400);
        assertApiError(() -> OfferRules.validateCoordinates(-91, 0), 400);
        assertApiError(() -> OfferRules.validateCoordinates(0, 181), 400);
        assertApiError(() -> OfferRules.validateCoordinates(0, -181), 400);
    }
}
