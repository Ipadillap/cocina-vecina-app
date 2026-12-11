package cl.udec.cocinavecina.components;

import cl.udec.cocinavecina.repository.DeviceRepository;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.AndroidConfig;
import com.google.firebase.messaging.AndroidNotification;
import com.google.firebase.messaging.BatchResponse;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.Message;
import com.google.firebase.messaging.MessagingErrorCode;
import com.google.firebase.messaging.Notification;
import com.google.firebase.messaging.SendResponse;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Slf4j
@Component
public class PushNotifier {
    private static final String CHANNEL_ID = "alerts";
    private static final int BATCH_SIZE = 500;

    private final DeviceRepository devices;
    private final FirebaseMessaging messaging;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public PushNotifier(
        DeviceRepository devices,
        @Value("${cocinavecina.push.credentials-base64:}") String credentialsBase64
    ) {
        this.devices = devices;
        if (credentialsBase64.isBlank()) {
            this.messaging = null;
            log.info("Push desactivado: falta FIREBASE_CREDENTIALS_BASE64");
        } else {
            this.messaging = messagingFrom(credentialsBase64);
        }
    }

    @PreDestroy
    void shutdown() {
        executor.shutdown();
    }

    public void send(Collection<Long> userIds, String title, String body, Map<String, String> data) {
        if (messaging == null || userIds.isEmpty()) {
            return;
        }
        executor.execute(() -> deliver(List.copyOf(userIds), title, body, data));
    }

    private void deliver(List<Long> userIds, String title, String body, Map<String, String> data) {
        try {
            final List<String> tokens = devices.findPushTokensByUserIds(userIds);
            for (int from = 0; from < tokens.size(); from += BATCH_SIZE) {
                final List<String> chunk = tokens.subList(from, Math.min(from + BATCH_SIZE, tokens.size()));
                final List<Message> messages = chunk.stream()
                    .map(token -> message(token, title, body, data))
                    .toList();
                final BatchResponse response = messaging.sendEach(messages);
                discardUnregistered(chunk, response);
            }
        } catch (FirebaseMessagingException | RuntimeException e) {
            log.warn("No se pudo enviar el push: {}", e.getMessage());
        }
    }

    private void discardUnregistered(List<String> tokens, BatchResponse response) {
        final List<SendResponse> results = response.getResponses();
        final List<String> dead = new ArrayList<>();
        for (int i = 0; i < results.size(); i++) {
            final SendResponse result = results.get(i);
            if (result.isSuccessful()) {
                continue;
            }
            final FirebaseMessagingException error = result.getException();
            if (error != null && error.getMessagingErrorCode() == MessagingErrorCode.UNREGISTERED) {
                dead.add(tokens.get(i));
            } else {
                log.warn("FCM rechazó un envío: {}", error == null ? "sin detalle" : error.getMessage());
            }
        }
        if (!dead.isEmpty()) {
            devices.deleteByPushTokens(dead);
        }
    }

    private static Message message(String token, String title, String body, Map<String, String> data) {
        return Message.builder()
            .setToken(token)
            .setNotification(Notification.builder().setTitle(title).setBody(body).build())
            .setAndroidConfig(AndroidConfig.builder()
                .setPriority(AndroidConfig.Priority.HIGH)
                .setNotification(AndroidNotification.builder().setChannelId(CHANNEL_ID).build())
                .build())
            .putAllData(data)
            .build();
    }

    private static FirebaseMessaging messagingFrom(String credentialsBase64) {
        try (InputStream credentials = new ByteArrayInputStream(Base64.getMimeDecoder().decode(credentialsBase64.trim()))) {
            final FirebaseApp app = FirebaseApp.getApps().isEmpty()
                ? FirebaseApp.initializeApp(FirebaseOptions.builder()
                    .setCredentials(GoogleCredentials.fromStream(credentials))
                    .build())
                : FirebaseApp.getInstance();
            return FirebaseMessaging.getInstance(app);
        } catch (IOException | IllegalArgumentException e) {
            throw new IllegalStateException("FIREBASE_CREDENTIALS_BASE64 no es una cuenta de servicio válida", e);
        }
    }
}
