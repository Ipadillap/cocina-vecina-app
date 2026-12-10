package cl.udec.cocinavecina.rules;

import org.junit.jupiter.api.Test;

import static cl.udec.cocinavecina.support.Assertions.assertApiError;
import static org.assertj.core.api.Assertions.assertThatCode;

class NegotiationRulesTest {
    @Test
    void portionsWithinLimitsAccepted() {
        assertThatCode(() -> NegotiationRules.validatePortions(1, 10)).doesNotThrowAnyException();
        assertThatCode(() -> NegotiationRules.validatePortions(5, 5)).doesNotThrowAnyException();
    }

    @Test
    void portionsOutOfRangeRejected() {
        assertApiError(() -> NegotiationRules.validatePortions(0, 10), 422, "RB-4");
        assertApiError(() -> NegotiationRules.validatePortions(6, 10), 422, "RB-4");
    }

    @Test
    void portionsAboveStockRejected() {
        assertApiError(() -> NegotiationRules.validatePortions(3, 2), 422, "RB-4");
    }

    @Test
    void buyerProposalInsideRangeAccepted() {
        assertThatCode(() -> NegotiationRules.validateBuyerProposal(800, 500, 1000)).doesNotThrowAnyException();
        assertThatCode(() -> NegotiationRules.validateBuyerProposal(500, 500, 1000)).doesNotThrowAnyException();
        assertThatCode(() -> NegotiationRules.validateBuyerProposal(1000, 500, 1000)).doesNotThrowAnyException();
    }

    @Test
    void buyerProposalOutsideRangeRejected() {
        assertApiError(() -> NegotiationRules.validateBuyerProposal(400, 500, 1000), 422, "RB-2");
        assertApiError(() -> NegotiationRules.validateBuyerProposal(1100, 500, 1000), 422, "RB-2");
    }

    @Test
    void buyerProposalMustBeMultipleOf100AndPositive() {
        assertApiError(() -> NegotiationRules.validateBuyerProposal(850, 500, 1000), 422, "RB-2");
        assertApiError(() -> NegotiationRules.validateBuyerProposal(0, 0, 1000), 422, "RB-2");
        assertApiError(() -> NegotiationRules.validateBuyerProposal(-100, 0, 1000), 422, "RB-2");
    }

    @Test
    void counterofferBetweenCurrentAndBaseAccepted() {
        assertThatCode(() -> NegotiationRules.validateCounteroffer(900, 800, 1000)).doesNotThrowAnyException();
        assertThatCode(() -> NegotiationRules.validateCounteroffer(800, 800, 1000)).doesNotThrowAnyException();
        assertThatCode(() -> NegotiationRules.validateCounteroffer(1000, 800, 1000)).doesNotThrowAnyException();
    }

    @Test
    void counterofferBelowCurrentOrAboveBaseRejected() {
        assertApiError(() -> NegotiationRules.validateCounteroffer(700, 800, 1000), 422, "RB-2");
        assertApiError(() -> NegotiationRules.validateCounteroffer(1100, 800, 1000), 422, "RB-2");
    }

    @Test
    void counterofferStepRejected() {
        assertApiError(() -> NegotiationRules.validateCounteroffer(850, 800, 1000), 422, "RB-2");
    }

    @Test
    void roundsLimitedToThree() {
        assertThatCode(() -> NegotiationRules.validateRoundAvailable(0)).doesNotThrowAnyException();
        assertThatCode(() -> NegotiationRules.validateRoundAvailable(2)).doesNotThrowAnyException();
        assertApiError(() -> NegotiationRules.validateRoundAvailable(3), 422, "RB-3");
        assertApiError(() -> NegotiationRules.validateRoundAvailable(4), 422, "RB-3");
    }
}
