package cl.udec.cocinavecina.service;

import cl.udec.cocinavecina.components.RealtimeEvent;
import cl.udec.cocinavecina.dto.NewPurchaseRequest;
import cl.udec.cocinavecina.dto.PurchaseRequestView;
import cl.udec.cocinavecina.model.AccountStatus;
import cl.udec.cocinavecina.model.AppUser;
import cl.udec.cocinavecina.model.Offer;
import cl.udec.cocinavecina.model.OfferStatus;
import cl.udec.cocinavecina.model.Order;
import cl.udec.cocinavecina.model.Party;
import cl.udec.cocinavecina.model.Proposal;
import cl.udec.cocinavecina.model.PurchaseRequest;
import cl.udec.cocinavecina.model.PurchaseRequestStatus;
import cl.udec.cocinavecina.repository.AppUserRepository;
import cl.udec.cocinavecina.repository.OfferRepository;
import cl.udec.cocinavecina.repository.OrdersRepository;
import cl.udec.cocinavecina.repository.ProposalRepository;
import cl.udec.cocinavecina.repository.PurchaseRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Optional;

import static cl.udec.cocinavecina.support.Assertions.assertApiError;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class NegotiationServiceTest {
    private static final long BUYER_ID = 1L;
    private static final long SELLER_ID = 2L;
    private static final long OFFER_ID = 100L;
    private static final long REQUEST_ID = 50L;

    @Mock
    PurchaseRequestRepository requests;
    @Mock
    ProposalRepository proposals;
    @Mock
    OfferRepository offers;
    @Mock
    OrdersRepository orders;
    @Mock
    AppUserRepository users;
    @Mock
    AuditService audit;
    @Mock
    ApplicationEventPublisher events;

    private NegotiationService service;
    private AppUser buyer;
    private AppUser seller;
    private Offer offer;

    @BeforeEach
    void setUp() {
        service = new NegotiationService(requests, proposals, offers, orders, users, audit, events);
        buyer = AppUser.builder().id(BUYER_ID).displayName("Comprador").status(AccountStatus.ACTIVE).build();
        seller = AppUser.builder().id(SELLER_ID).displayName("Vendedora").status(AccountStatus.ACTIVE).build();
        offer = Offer.builder()
            .id(OFFER_ID)
            .seller(seller)
            .status(OfferStatus.ACTIVE)
            .basePrice(1000)
            .minPrice(500)
            .availablePortions(10)
            .totalPortions(10)
            .expiresAt(OffsetDateTime.now().plusHours(2))
            .build();
        when(users.findById(BUYER_ID)).thenReturn(Optional.of(buyer));
        when(offers.lockById(OFFER_ID)).thenReturn(Optional.of(offer));
        when(requests.save(any(PurchaseRequest.class))).thenAnswer(i -> {
            final PurchaseRequest r = i.getArgument(0);
            r.setId(REQUEST_ID);
            return r;
        });
        when(orders.save(any(Order.class))).thenAnswer(i -> {
            final Order o = i.getArgument(0);
            o.setId(77L);
            return o;
        });
    }

    private PurchaseRequest request(String status, Party lastMover, int price, int rounds) {
        final OffsetDateTime now = OffsetDateTime.now();
        final PurchaseRequest r = PurchaseRequest.builder()
            .id(REQUEST_ID)
            .offer(offer)
            .seller(seller)
            .buyer(buyer)
            .portions(2)
            .rounds(rounds)
            .currentPrice(price)
            .currentParty(lastMover.name())
            .status(status)
            .offerExpiresAt(offer.getExpiresAt())
            .createdAt(now)
            .updatedAt(now)
            .build();
        when(requests.lockById(REQUEST_ID)).thenReturn(Optional.of(r));
        when(requests.findById(REQUEST_ID)).thenReturn(Optional.of(r));
        return r;
    }

    private PurchaseRequest buyerProposal(int price, int rounds) {
        return request(PurchaseRequestStatus.OFFER_SENT.name(), Party.BUYER, price, rounds);
    }

    private PurchaseRequest sellerCounter(int price, int rounds) {
        return request(PurchaseRequestStatus.COUNTEROFFER.name(), Party.SELLER, price, rounds);
    }

    // ---- submit

    @Test
    void submitWithoutPriceUsesBasePrice() {
        final PurchaseRequestView view = service.submit(BUYER_ID, OFFER_ID, new NewPurchaseRequest(2, null));
        assertThat(view.currentPrice()).isEqualTo(1000);
        assertThat(view.status()).isEqualTo(PurchaseRequestStatus.OFFER_SENT);
        assertThat(view.currentParty()).isEqualTo(Party.BUYER);
        assertThat(view.turn()).isEqualTo(Party.SELLER);
        assertThat(view.rounds()).isZero();
        assertThat(view.portions()).isEqualTo(2);
        assertThat(view.buyerName()).isEqualTo("Comprador");
    }

    @Test
    void submitWithDiscountRecordsFirstProposal() {
        service.submit(BUYER_ID, OFFER_ID, new NewPurchaseRequest(1, 700));
        final ArgumentCaptor<Proposal> captor = ArgumentCaptor.forClass(Proposal.class);
        verify(proposals).save(captor.capture());
        assertThat(captor.getValue().getUnitPrice()).isEqualTo(700);
        assertThat(captor.getValue().getParty()).isEqualTo("BUYER");
        verify(audit).log(BUYER_ID, "PURCHASE_REQUEST_SENT", "purchase_request", REQUEST_ID);
        verify(events).publishEvent(any(RealtimeEvent.class));
    }

    @Test
    void submitBelowMinimumPriceRejected() {
        assertApiError(() -> service.submit(BUYER_ID, OFFER_ID, new NewPurchaseRequest(1, 400)), 422, "RB-2");
        verify(requests, never()).save(any(PurchaseRequest.class));
    }

    @Test
    void submitAboveBasePriceRejected() {
        assertApiError(() -> service.submit(BUYER_ID, OFFER_ID, new NewPurchaseRequest(1, 1100)), 422, "RB-2");
    }

    @Test
    void submitPriceNotMultipleOf100Rejected() {
        assertApiError(() -> service.submit(BUYER_ID, OFFER_ID, new NewPurchaseRequest(1, 750)), 422, "RB-2");
    }

    @Test
    void submitMoreThanFivePortionsRejected() {
        assertApiError(() -> service.submit(BUYER_ID, OFFER_ID, new NewPurchaseRequest(6, null)), 422, "RB-4");
    }

    @Test
    void submitMoreThanAvailableRejected() {
        offer.setAvailablePortions(1);
        assertApiError(() -> service.submit(BUYER_ID, OFFER_ID, new NewPurchaseRequest(2, null)), 422, "RB-4");
    }

    @Test
    void submitToOwnOfferRejected() {
        offer.setSeller(buyer);
        assertApiError(() -> service.submit(BUYER_ID, OFFER_ID, new NewPurchaseRequest(1, null)), 422, "RF-5");
    }

    @Test
    void submitToInactiveOfferRejected() {
        offer.setStatus(OfferStatus.SOLD_OUT);
        assertApiError(() -> service.submit(BUYER_ID, OFFER_ID, new NewPurchaseRequest(1, null)), 409);
        offer.setStatus(OfferStatus.HIDDEN);
        assertApiError(() -> service.submit(BUYER_ID, OFFER_ID, new NewPurchaseRequest(1, null)), 409);
    }

    @Test
    void submitToExpiredOfferRejected() {
        offer.setExpiresAt(OffsetDateTime.now().minusSeconds(1));
        assertApiError(() -> service.submit(BUYER_ID, OFFER_ID, new NewPurchaseRequest(1, null)), 409);
    }

    @Test
    void secondOpenRequestForTheSameOfferRejected() {
        when(requests.existsByOffer_IdAndBuyer_IdAndStatusIn(any(), any(), any())).thenReturn(true);
        assertApiError(() -> service.submit(BUYER_ID, OFFER_ID, new NewPurchaseRequest(1, null)), 409);
    }

    @Test
    void submitRequiresActiveBuyer() {
        buyer.setStatus(AccountStatus.PENDING_VERIFICATION);
        assertApiError(() -> service.submit(BUYER_ID, OFFER_ID, new NewPurchaseRequest(1, null)), 403);
        buyer.setStatus(AccountStatus.SUSPENDED);
        assertApiError(() -> service.submit(BUYER_ID, OFFER_ID, new NewPurchaseRequest(1, null)), 403);
    }

    @Test
    void submitToMissingOfferIs404() {
        when(offers.lockById(999L)).thenReturn(Optional.empty());
        assertApiError(() -> service.submit(BUYER_ID, 999L, new NewPurchaseRequest(1, null)), 404);
    }

    // ---- counteroffer

    @Test
    void sellerCounterofferMovesTurnToBuyerAndConsumesARound() {
        final PurchaseRequest r = buyerProposal(700, 0);
        final PurchaseRequestView view = service.counteroffer(SELLER_ID, REQUEST_ID, 900);
        assertThat(r.getRounds()).isEqualTo(1);
        assertThat(view.status()).isEqualTo(PurchaseRequestStatus.COUNTEROFFER);
        assertThat(view.currentPrice()).isEqualTo(900);
        assertThat(view.currentParty()).isEqualTo(Party.SELLER);
        assertThat(view.turn()).isEqualTo(Party.BUYER);
        verify(proposals).save(any(Proposal.class));
        verify(audit).log(SELLER_ID, "COUNTEROFFER_SENT", "purchase_request", REQUEST_ID);
    }

    @Test
    void counterofferBelowCurrentProposalRejected() {
        buyerProposal(700, 0);
        assertApiError(() -> service.counteroffer(SELLER_ID, REQUEST_ID, 600), 422, "RB-2");
    }

    @Test
    void counterofferAboveBasePriceRejected() {
        buyerProposal(700, 0);
        assertApiError(() -> service.counteroffer(SELLER_ID, REQUEST_ID, 1100), 422, "RB-2");
    }

    @Test
    void counterofferEqualToCurrentProposalAllowed() {
        buyerProposal(700, 0);
        assertThat(service.counteroffer(SELLER_ID, REQUEST_ID, 700).currentPrice()).isEqualTo(700);
    }

    @Test
    void counterofferAfterThreeRoundsRejected() {
        buyerProposal(700, 3);
        assertApiError(() -> service.counteroffer(SELLER_ID, REQUEST_ID, 800), 422, "RB-3");
    }

    @Test
    void thirdRoundIsStillAllowed() {
        buyerProposal(700, 2);
        assertThat(service.counteroffer(SELLER_ID, REQUEST_ID, 800).rounds()).isEqualTo(3);
    }

    @Test
    void sellerCannotCounterTwiceInARow() {
        sellerCounter(900, 1);
        assertApiError(() -> service.counteroffer(SELLER_ID, REQUEST_ID, 950), 409);
    }

    @Test
    void buyerCannotCounteroffer() {
        buyerProposal(700, 0);
        assertApiError(() -> service.counteroffer(BUYER_ID, REQUEST_ID, 900), 403);
    }

    // ---- propose

    @Test
    void buyerAnswersCounterofferWithNewPrice() {
        sellerCounter(900, 1);
        final PurchaseRequestView view = service.propose(BUYER_ID, REQUEST_ID, 800);
        assertThat(view.status()).isEqualTo(PurchaseRequestStatus.OFFER_SENT);
        assertThat(view.currentPrice()).isEqualTo(800);
        assertThat(view.currentParty()).isEqualTo(Party.BUYER);
        assertThat(view.turn()).isEqualTo(Party.SELLER);
        assertThat(view.rounds()).isEqualTo(1);
    }

    @Test
    void proposeBelowMinimumRejected() {
        sellerCounter(900, 1);
        assertApiError(() -> service.propose(BUYER_ID, REQUEST_ID, 400), 422, "RB-2");
    }

    @Test
    void buyerCannotProposeOutOfTurn() {
        buyerProposal(700, 0);
        assertApiError(() -> service.propose(BUYER_ID, REQUEST_ID, 800), 409);
    }

    @Test
    void proposeAfterThreeRoundsRejected() {
        sellerCounter(900, 3);
        assertApiError(() -> service.propose(BUYER_ID, REQUEST_ID, 800), 422, "RB-3");
    }

    @Test
    void sellerCannotPropose() {
        sellerCounter(900, 1);
        assertApiError(() -> service.propose(SELLER_ID, REQUEST_ID, 800), 403);
    }

    // ---- accept

    @Test
    void sellerAcceptsBuyerProposalAndOrderIsCreated() {
        final PurchaseRequest r = buyerProposal(700, 0);
        when(offers.reserve(OFFER_ID, 2)).thenReturn(1);

        final PurchaseRequestView view = service.accept(SELLER_ID, REQUEST_ID);

        final ArgumentCaptor<Order> captor = ArgumentCaptor.forClass(Order.class);
        verify(orders).save(captor.capture());
        final Order created = captor.getValue();
        assertThat(created.getStatus()).isEqualTo("ACCEPTED");
        assertThat(created.getAgreedPrice()).isEqualTo(700);
        assertThat(created.getPortions()).isEqualTo(2);
        assertThat(created.getBuyer()).isSameAs(buyer);
        assertThat(created.getSeller()).isSameAs(seller);
        assertThat(Duration.between(created.getAcceptedAt(), created.getWindowEnd())).isEqualTo(Duration.ofMinutes(30));
        assertThat(created.getCodeAttempts()).isZero();
        assertThat(created.getCodeIssues()).isZero();
        assertThat(r.getStatus()).isEqualTo("ACCEPTED");
        assertThat(view.status()).isEqualTo(PurchaseRequestStatus.ACCEPTED);
        assertThat(view.turn()).isNull();
        verify(audit).log(SELLER_ID, "ORDER_CREATED", "order", 77L);
    }

    @Test
    void buyerAcceptsSellerCounteroffer() {
        sellerCounter(900, 1);
        when(offers.reserve(OFFER_ID, 2)).thenReturn(1);
        assertThat(service.accept(BUYER_ID, REQUEST_ID).status()).isEqualTo(PurchaseRequestStatus.ACCEPTED);
        final ArgumentCaptor<Order> captor = ArgumentCaptor.forClass(Order.class);
        verify(orders).save(captor.capture());
        assertThat(captor.getValue().getAgreedPrice()).isEqualTo(900);
    }

    @Test
    void acceptPublishesRequestAndOrderEvents() {
        buyerProposal(700, 0);
        when(offers.reserve(OFFER_ID, 2)).thenReturn(1);
        service.accept(SELLER_ID, REQUEST_ID);
        final ArgumentCaptor<RealtimeEvent> captor = ArgumentCaptor.forClass(RealtimeEvent.class);
        verify(events, org.mockito.Mockito.times(2)).publishEvent(captor.capture());
        assertThat(captor.getAllValues()).extracting(e -> e.event().type())
            .containsExactly("REQUEST_ACCEPTED", "ORDER_CREATED");
        assertThat(captor.getAllValues().getFirst().recipients()).containsExactlyInAnyOrder(BUYER_ID, SELLER_ID);
    }

    @Test
    void acceptWithoutStockExpiresTheRequestAndCreatesNoOrder() {
        final PurchaseRequest r = buyerProposal(700, 0);
        when(offers.reserve(anyLong(), anyInt())).thenReturn(0);

        assertApiError(() -> service.accept(SELLER_ID, REQUEST_ID), 409);

        assertThat(r.getStatus()).isEqualTo("EXPIRED");
        assertThat(r.getCloseReason()).isEqualTo("Stock agotado");
        verify(orders, never()).save(any(Order.class));
    }

    @Test
    void cannotAcceptYourOwnProposal() {
        buyerProposal(700, 0);
        assertApiError(() -> service.accept(BUYER_ID, REQUEST_ID), 409);
        verify(offers, never()).reserve(anyLong(), anyInt());
    }

    @Test
    void cannotAcceptWhenOfferIsNoLongerActive() {
        buyerProposal(700, 0);
        offer.setStatus(OfferStatus.WITHDRAWN);
        assertApiError(() -> service.accept(SELLER_ID, REQUEST_ID), 409);
        verify(offers, never()).reserve(anyLong(), anyInt());
    }

    @Test
    void cannotAcceptAnAlreadyClosedRequest() {
        request(PurchaseRequestStatus.REJECTED.name(), Party.BUYER, 700, 0);
        assertApiError(() -> service.accept(SELLER_ID, REQUEST_ID), 409);
    }

    @Test
    void cannotAcceptWhenOfferExpired() {
        final PurchaseRequest r = buyerProposal(700, 0);
        r.setOfferExpiresAt(OffsetDateTime.now().minusSeconds(1));
        assertApiError(() -> service.accept(SELLER_ID, REQUEST_ID), 409);
    }

    @Test
    void strangerCannotAccept() {
        buyerProposal(700, 0);
        assertApiError(() -> service.accept(99L, REQUEST_ID), 403);
    }

    // ---- reject / withdraw

    @Test
    void sellerRejectsBuyerProposal() {
        final PurchaseRequest r = buyerProposal(700, 0);
        final PurchaseRequestView view = service.reject(SELLER_ID, REQUEST_ID);
        assertThat(view.status()).isEqualTo(PurchaseRequestStatus.REJECTED);
        assertThat(r.getCloseReason()).isEqualTo("Rechazada por el vendedor");
        verify(audit).log(SELLER_ID, "PURCHASE_REQUEST_REJECTED", "purchase_request", REQUEST_ID);
    }

    @Test
    void buyerRejectsSellerCounteroffer() {
        final PurchaseRequest r = sellerCounter(900, 1);
        service.reject(BUYER_ID, REQUEST_ID);
        assertThat(r.getStatus()).isEqualTo("REJECTED");
        assertThat(r.getCloseReason()).isEqualTo("Rechazada por el comprador");
    }

    @Test
    void cannotRejectOutOfTurn() {
        buyerProposal(700, 0);
        assertApiError(() -> service.reject(BUYER_ID, REQUEST_ID), 409);
    }

    @Test
    void buyerCanWithdrawOnAnyTurn() {
        final PurchaseRequest first = buyerProposal(700, 0);
        service.withdraw(BUYER_ID, REQUEST_ID);
        assertThat(first.getStatus()).isEqualTo("CANCELLED");
        assertThat(first.getCloseReason()).isEqualTo("Retirada por el comprador");

        final PurchaseRequest second = sellerCounter(900, 1);
        service.withdraw(BUYER_ID, REQUEST_ID);
        assertThat(second.getStatus()).isEqualTo("CANCELLED");
    }

    @Test
    void sellerCannotWithdraw() {
        buyerProposal(700, 0);
        assertApiError(() -> service.withdraw(SELLER_ID, REQUEST_ID), 403);
    }

    @Test
    void cannotWithdrawAClosedRequest() {
        request(PurchaseRequestStatus.ACCEPTED.name(), Party.BUYER, 700, 0);
        assertApiError(() -> service.withdraw(BUYER_ID, REQUEST_ID), 409);
    }

    // ---- view

    @Test
    void viewOnlyForParties() {
        buyerProposal(700, 0);
        assertThat(service.view(BUYER_ID, REQUEST_ID).id()).isEqualTo(REQUEST_ID);
        assertThat(service.view(SELLER_ID, REQUEST_ID).id()).isEqualTo(REQUEST_ID);
        assertApiError(() -> service.view(99L, REQUEST_ID), 403);
    }

    @Test
    void missingRequestIs404() {
        assertApiError(() -> service.view(BUYER_ID, 999L), 404);
        assertApiError(() -> service.counteroffer(SELLER_ID, 999L, 900), 404);
        assertApiError(() -> service.accept(SELLER_ID, 999L), 404);
    }

    @Test
    void closedRequestHasNoTurn() {
        request(PurchaseRequestStatus.REJECTED.name(), Party.BUYER, 700, 0);
        assertThat(service.view(BUYER_ID, REQUEST_ID).turn()).isNull();
    }
}
