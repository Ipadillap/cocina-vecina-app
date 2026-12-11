package cl.udec.cocinavecina.components;

import cl.udec.cocinavecina.dto.UserEvent;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;
import java.util.Map;

@Component
public class RealtimeEventDispatcher {
    private final ObjectProvider<EventChannel> channel;
    private final PushNotifier push;

    public RealtimeEventDispatcher(ObjectProvider<EventChannel> channel, PushNotifier push) {
        this.channel = channel;
        this.push = push;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onEvent(RealtimeEvent event) {
        final EventChannel eventChannel = channel.getIfAvailable();
        if (eventChannel != null) {
            eventChannel.send(event.recipients(), event.event());
        }
        PushMessages.of(event.event().type()).ifPresent(text -> {
            final List<Long> targets = event.recipients().stream()
                .filter(userId -> !userId.equals(event.actorId()))
                .toList();
            push.send(targets, text.title(), text.body(), data(event.event()));
        });
    }

    private static Map<String, String> data(UserEvent event) {
        return Map.of(
            "type", event.type(),
            "entity", event.entity(),
            "entityId", String.valueOf(event.entityId())
        );
    }
}
