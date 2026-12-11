package cl.udec.cocinavecina.components;

import cl.udec.cocinavecina.dto.UserEvent;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class RealtimeEventDispatcherTest {
    private final PushNotifier push = mock(PushNotifier.class);

    @SuppressWarnings("unchecked")
    private final RealtimeEventDispatcher dispatcher =
        new RealtimeEventDispatcher(mock(ObjectProvider.class), push);

    @Test
    void pushesToEveryoneExceptTheActor() {
        dispatcher.onEvent(new RealtimeEvent(
            List.of(1L, 2L),
            new UserEvent("ORDER_READY", "order", 5, "READY_FOR_PICKUP"),
            1L
        ));
        verify(push).send(
            eq(List.of(2L)),
            eq("Pedido listo"),
            anyString(),
            eq(Map.of("type", "ORDER_READY", "entity", "order", "entityId", "5"))
        );
    }

    @Test
    void doesNotPushEventsWithoutMessage() {
        dispatcher.onEvent(new RealtimeEvent(
            List.of(1L, 2L),
            new UserEvent("ORDER_CREATED", "order", 5, "ACCEPTED"),
            1L
        ));
        verifyNoInteractions(push);
    }
}
