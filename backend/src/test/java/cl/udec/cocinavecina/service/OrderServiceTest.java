package cl.udec.cocinavecina.service;

import cl.udec.cocinavecina.components.FieldEncryptor;
import cl.udec.cocinavecina.components.RealtimeEvent;
import cl.udec.cocinavecina.dto.CodeView;
import cl.udec.cocinavecina.dto.OrderView;
import cl.udec.cocinavecina.dto.PickupDetailsView;
import cl.udec.cocinavecina.model.AppUser;
import cl.udec.cocinavecina.model.Offer;
import cl.udec.cocinavecina.model.Order;
import cl.udec.cocinavecina.model.OrderStatus;
import cl.udec.cocinavecina.model.PickupPoint;
import cl.udec.cocinavecina.repository.OfferRepository;
import cl.udec.cocinavecina.repository.OrdersRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;

import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.Base64;
import java.util.Optional;

import static cl.udec.cocinavecina.support.Assertions.assertApiError;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class OrderServiceTest {
    private static final long ORDER_ID = 10L;
    private static final long BUYER_ID = 1L;
    private static final long SELLER_ID = 2L;
    private static final long OFFER_ID = 100L;

    @Mock
    OrdersRepository orders;
    @Mock
    OfferRepository offers;
    @Mock
    AuditService audit;
    @Mock
    ApplicationEventPublisher events;

    private FieldEncryptor encryptor;
    private OrderService service;
    private Order order;

    @BeforeEach
    void setUp() {
        final byte[] key = new byte[32];
        Arrays.fill(key, (byte) 3);
        encryptor = new FieldEncryptor(Base64.getEncoder().encodeToString(key));
        service = new OrderService(orders, offers, encryptor, audit, events, "test-hmac-key");

        final AppUser buyer = AppUser.builder().id(BUYER_ID).displayName("Comprador").build();
        final AppUser seller = AppUser.builder()
            .id(SELLER_ID)
            .displayName("Vendedora")
            .encryptedPhone(encryptor.encrypt("+56911112222"))
            .build();
        final PickupPoint point = PickupPoint.builder()
            .encryptedAddress(encryptor.encrypt("Calle Falsa 123"))
            .encryptedInstructions(encryptor.encrypt("Tocar el timbre"))
            .encryptedLat(encryptor.encrypt("-36.82701"))
            .encryptedLon(encryptor.encrypt("-73.05001"))
            .build();
        final Offer offer = Offer.builder().id(OFFER_ID).pickupPoint(point).seller(seller).build();
        order = Order.builder()
            .id(ORDER_ID)
            .offer(offer)
            .buyer(buyer)
            .seller(seller)
            .agreedPrice(1500)
            .portions(2)
            .status(OrderStatus.ACCEPTED.name())
            .acceptedAt(OffsetDateTime.now().minusMinutes(1))
            .windowEnd(OffsetDateTime.now().plusMinutes(29))
            .codeAttempts(0)
            .codeIssues(0)
            .build();
        when(orders.lockById(ORDER_ID)).thenReturn(Optional.of(order));
        when(orders.findById(ORDER_ID)).thenReturn(Optional.of(order));
    }

    private static String wrongCode(String code) {
        return "000000".equals(code) ? "111111" : "000000";
    }

    // ---- view / pickup

    @Test
    void viewOnlyForParties() {
        assertThat(service.view(BUYER_ID, ORDER_ID).id()).isEqualTo(ORDER_ID);
        assertThat(service.view(SELLER_ID, ORDER_ID).id()).isEqualTo(ORDER_ID);
        assertApiError(() -> service.view(99L, ORDER_ID), 403);
    }

    @Test
    void viewOfMissingOrderIs404() {
        assertApiError(() -> service.view(BUYER_ID, 999L), 404);
    }

    @Test
    void pickupDetailsAreDecryptedForTheBuyer() {
        final PickupDetailsView view = service.pickup(BUYER_ID, ORDER_ID);
        assertThat(view.address()).isEqualTo("Calle Falsa 123");
        assertThat(view.instructions()).isEqualTo("Tocar el timbre");
        assertThat(view.latitude()).isEqualTo(-36.82701);
        assertThat(view.longitude()).isEqualTo(-73.05001);
        assertThat(view.phone()).isEqualTo("+56911112222");
        verify(audit).log(BUYER_ID, "PICKUP_DATA_ACCESSED", "order", ORDER_ID);
    }

    @Test
    void pickupDetailsAvailableWhenReadyForPickup() {
        order.setStatus(OrderStatus.READY_FOR_PICKUP.name());
        assertThat(service.pickup(BUYER_ID, ORDER_ID).address()).isEqualTo("Calle Falsa 123");
    }

    @Test
    void pickupDetailsNeverForTheSeller() {
        assertApiError(() -> service.pickup(SELLER_ID, ORDER_ID), 403);
        verify(audit, never()).log(eq(SELLER_ID), any(), any(), any());
    }

    @Test
    void pickupDetailsStayAvailableForOneHourAfterDelivery() {
        order.setStatus(OrderStatus.DELIVERED.name());
        order.setDeliveredAt(OffsetDateTime.now().minusMinutes(59));
        assertThat(service.pickup(BUYER_ID, ORDER_ID).address()).isEqualTo("Calle Falsa 123");
    }

    @Test
    void pickupDetailsLockedMoreThanOneHourAfterDelivery() {
        order.setStatus(OrderStatus.DELIVERED.name());
        order.setDeliveredAt(OffsetDateTime.now().minusMinutes(61));
        assertApiError(() -> service.pickup(BUYER_ID, ORDER_ID), 403);
    }

    @Test
    void pickupDetailsLockedForCancelledAndNotPickedUp() {
        order.setStatus(OrderStatus.CANCELLED.name());
        assertApiError(() -> service.pickup(BUYER_ID, ORDER_ID), 403);
        order.setStatus(OrderStatus.NOT_PICKED_UP.name());
        assertApiError(() -> service.pickup(BUYER_ID, ORDER_ID), 403);
    }

    // ---- issueCode

    @Test
    void issueCodeReturnsSixDigitsAndStoresOnlyTheHmac() {
        final CodeView view = service.issueCode(BUYER_ID, ORDER_ID);
        assertThat(view.code()).matches("\\d{6}");
        assertThat(view.orderId()).isEqualTo(ORDER_ID);
        assertThat(view.validUntil()).isEqualTo(order.getWindowEnd().toInstant());
        assertThat(order.getCodeHmac()).hasSize(64).doesNotContain(view.code());
        assertThat(order.getCodeIssues()).isEqualTo(1);
        assertThat(order.getCodeAttempts()).isZero();
    }

    @Test
    void issueCodeLimitedToTwoPerOrder() {
        service.issueCode(BUYER_ID, ORDER_ID);
        service.issueCode(BUYER_ID, ORDER_ID);
        assertApiError(() -> service.issueCode(BUYER_ID, ORDER_ID), 409);
        assertThat(order.getCodeIssues()).isEqualTo(2);
    }

    @Test
    void reissuingResetsAttemptsAndInvalidatesPreviousCode() {
        final CodeView first = service.issueCode(BUYER_ID, ORDER_ID);
        order.setStatus(OrderStatus.READY_FOR_PICKUP.name());
        assertApiError(() -> service.validateDelivery(SELLER_ID, ORDER_ID, wrongCode(first.code())), 422);
        assertThat(order.getCodeAttempts()).isEqualTo(1);

        final CodeView second = service.issueCode(BUYER_ID, ORDER_ID);
        assertThat(order.getCodeAttempts()).isZero();
        if (!second.code().equals(first.code())) {
            assertApiError(() -> service.validateDelivery(SELLER_ID, ORDER_ID, first.code()), 422);
        }
    }

    @Test
    void onlyTheBuyerCanIssueTheCode() {
        assertApiError(() -> service.issueCode(SELLER_ID, ORDER_ID), 403);
        assertThat(order.getCodeHmac()).isNull();
    }

    @Test
    void codeNotIssuedOnClosedOrders() {
        order.setStatus(OrderStatus.DELIVERED.name());
        assertApiError(() -> service.issueCode(BUYER_ID, ORDER_ID), 409);
        order.setStatus(OrderStatus.CANCELLED.name());
        assertApiError(() -> service.issueCode(BUYER_ID, ORDER_ID), 409);
    }

    @Test
    void codeNotIssuedAfterThePickupWindow() {
        order.setWindowEnd(OffsetDateTime.now().minusSeconds(1));
        assertApiError(() -> service.issueCode(BUYER_ID, ORDER_ID), 409);
    }

    // ---- markReady

    @Test
    void sellerMarksOrderReady() {
        final OrderView view = service.markReady(SELLER_ID, ORDER_ID);
        assertThat(view.status()).isEqualTo("READY_FOR_PICKUP");
        assertThat(order.getReadyAt()).isNotNull();
        verify(events).publishEvent(any(RealtimeEvent.class));
        verify(audit).log(SELLER_ID, "ORDER_READY", "order", ORDER_ID);
    }

    @Test
    void buyerCannotMarkReady() {
        assertApiError(() -> service.markReady(BUYER_ID, ORDER_ID), 403);
    }

    @Test
    void markReadyOnlyFromAccepted() {
        order.setStatus(OrderStatus.READY_FOR_PICKUP.name());
        assertApiError(() -> service.markReady(SELLER_ID, ORDER_ID), 409);
    }

    // ---- validateDelivery

    private String readyWithCode() {
        order.setStatus(OrderStatus.READY_FOR_PICKUP.name());
        return service.issueCode(BUYER_ID, ORDER_ID).code();
    }

    @Test
    void correctCodeDeliversTheOrder() {
        final String code = readyWithCode();
        final OrderView view = service.validateDelivery(SELLER_ID, ORDER_ID, code);
        assertThat(view.status()).isEqualTo("DELIVERED");
        assertThat(order.getDeliveredAt()).isNotNull();
        assertThat(order.getCodeHmac()).isNull();
        verify(audit).log(SELLER_ID, "ORDER_DELIVERED", "order", ORDER_ID);
        verify(events).publishEvent(any(RealtimeEvent.class));
    }

    @Test
    void codeIsSingleUse() {
        final String code = readyWithCode();
        service.validateDelivery(SELLER_ID, ORDER_ID, code);
        assertApiError(() -> service.validateDelivery(SELLER_ID, ORDER_ID, code), 409);
    }

    @Test
    void wrongCodeCountsAnAttemptAndReportsTheRemainingOnes() {
        final String code = readyWithCode();
        assertApiError(() -> service.validateDelivery(SELLER_ID, ORDER_ID, wrongCode(code)), 422, "RF-15");
        assertThat(order.getCodeAttempts()).isEqualTo(1);
        assertThat(order.getStatus()).isEqualTo("READY_FOR_PICKUP");
        assertThat(order.getCodeHmac()).isNotNull();
    }

    @Test
    void fiveWrongCodesInvalidateTheCode() {
        final String code = readyWithCode();
        for (int i = 0; i < 5; i++) {
            assertApiError(() -> service.validateDelivery(SELLER_ID, ORDER_ID, wrongCode(code)), 422, "RF-15");
        }
        assertThat(order.getCodeHmac()).isNull();
        assertThat(order.getCodeAttempts()).isEqualTo(5);
        assertApiError(() -> service.validateDelivery(SELLER_ID, ORDER_ID, code), 409);
        assertThat(order.getStatus()).isEqualTo("READY_FOR_PICKUP");
    }

    @Test
    void afterInvalidationTheBuyerCanIssueANewCode() {
        final String code = readyWithCode();
        for (int i = 0; i < 5; i++) {
            assertApiError(() -> service.validateDelivery(SELLER_ID, ORDER_ID, wrongCode(code)), 422);
        }
        final String fresh = service.issueCode(BUYER_ID, ORDER_ID).code();
        assertThat(service.validateDelivery(SELLER_ID, ORDER_ID, fresh).status()).isEqualTo("DELIVERED");
    }

    @Test
    void buyerCannotValidateDelivery() {
        final String code = readyWithCode();
        assertApiError(() -> service.validateDelivery(BUYER_ID, ORDER_ID, code), 403);
    }

    @Test
    void deliveryRequiresReadyForPickup() {
        service.issueCode(BUYER_ID, ORDER_ID);
        assertApiError(() -> service.validateDelivery(SELLER_ID, ORDER_ID, "123456"), 409);
    }

    @Test
    void deliveryRejectedAfterTheWindow() {
        final String code = readyWithCode();
        order.setWindowEnd(OffsetDateTime.now().minusSeconds(1));
        assertApiError(() -> service.validateDelivery(SELLER_ID, ORDER_ID, code), 409);
    }

    @Test
    void deliveryWithoutAnIssuedCodeIsRejected() {
        order.setStatus(OrderStatus.READY_FOR_PICKUP.name());
        assertApiError(() -> service.validateDelivery(SELLER_ID, ORDER_ID, "123456"), 409);
    }

    @Test
    void codeIsBoundToTheOrderId() {
        final String code = readyWithCode();
        final Order other = Order.builder()
            .id(11L)
            .offer(order.getOffer())
            .buyer(order.getBuyer())
            .seller(order.getSeller())
            .agreedPrice(1500)
            .portions(1)
            .status(OrderStatus.READY_FOR_PICKUP.name())
            .acceptedAt(OffsetDateTime.now())
            .windowEnd(OffsetDateTime.now().plusMinutes(10))
            .codeHmac(order.getCodeHmac())
            .codeAttempts(0)
            .codeIssues(1)
            .build();
        when(orders.lockById(11L)).thenReturn(Optional.of(other));
        assertApiError(() -> service.validateDelivery(SELLER_ID, 11L, code), 422, "RF-15");
    }

    // ---- cancel

    @Test
    void buyerCancelsAcceptedOrderAndStockIsRestored() {
        service.issueCode(BUYER_ID, ORDER_ID);
        final OrderView view = service.cancel(BUYER_ID, ORDER_ID, "  Ya no puedo ir  ");
        assertThat(view.status()).isEqualTo("CANCELLED");
        assertThat(order.getCancellationReason()).isEqualTo("Ya no puedo ir");
        assertThat(order.getCancelledBy().getId()).isEqualTo(BUYER_ID);
        assertThat(order.getCancelledAt()).isNotNull();
        assertThat(order.getCodeHmac()).isNull();
        verify(offers).restock(OFFER_ID, 2);
        verify(audit).log(BUYER_ID, "ORDER_CANCELLED", "order", ORDER_ID, "Ya no puedo ir");
        verify(events).publishEvent(any(RealtimeEvent.class));
    }

    @Test
    void sellerCanCancelToo() {
        service.cancel(SELLER_ID, ORDER_ID, "Se me acabó");
        assertThat(order.getCancelledBy().getId()).isEqualTo(SELLER_ID);
    }

    @Test
    void strangersCannotCancel() {
        assertApiError(() -> service.cancel(99L, ORDER_ID, "x"), 403);
        verify(offers, never()).restock(any(), eq(2));
    }

    @Test
    void onlyAcceptedOrdersCanBeCancelled() {
        order.setStatus(OrderStatus.READY_FOR_PICKUP.name());
        assertApiError(() -> service.cancel(BUYER_ID, ORDER_ID, "x"), 409);
        order.setStatus(OrderStatus.DELIVERED.name());
        assertApiError(() -> service.cancel(BUYER_ID, ORDER_ID, "x"), 409);
        order.setStatus(OrderStatus.CANCELLED.name());
        assertApiError(() -> service.cancel(BUYER_ID, ORDER_ID, "x"), 409);
        verify(offers, never()).restock(any(), eq(2));
    }

    @Test
    void missingOrderIs404() {
        assertApiError(() -> service.issueCode(BUYER_ID, 999L), 404);
        assertApiError(() -> service.markReady(SELLER_ID, 999L), 404);
        assertApiError(() -> service.cancel(BUYER_ID, 999L, "x"), 404);
    }
}
