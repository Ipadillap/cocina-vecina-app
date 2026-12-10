package cl.udec.cocinavecina.components;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Slf4j
@Component
public class VerificationMailer {
    private final ObjectProvider<JavaMailSender> mailSender;
    private final String publicUrl;
    private final String from;
    private final int maxAttempts;
    private final Duration retryDelay;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public VerificationMailer(
        ObjectProvider<JavaMailSender> mailSender,
        @Value("${cocinavecina.public-url}") String publicUrl,
        @Value("${cocinavecina.mail.from}") String from,
        @Value("${cocinavecina.mail.max-attempts:3}") int maxAttempts,
        @Value("${cocinavecina.mail.retry-delay:2s}") Duration retryDelay
    ) {
        this.mailSender = mailSender;
        this.publicUrl = publicUrl;
        this.from = from;
        this.maxAttempts = Math.max(1, maxAttempts);
        this.retryDelay = retryDelay;
    }

    @PreDestroy
    void shutdown() {
        executor.shutdown();
    }

    public void send(String destination, String token) {
        final String link = publicUrl + "/v1/auth/verify?token=" + token;
        deliver(
            destination,
            "Verifica tu cuenta de CocinaVecina",
            "Hola. Para activar tu cuenta abre este enlace (vence en 24 horas):\n\n" + link,
            "enlace de verificación",
            link
        );
    }

    public void sendPasswordReset(String destination, String token) {
        final String link = publicUrl + "/v1/auth/reset-password?token=" + token;
        deliver(
            destination,
            "Restablece tu contraseña de CocinaVecina",
            "Hola. Para elegir una nueva contraseña abre este enlace (vence en 1 hora). "
                + "Si no lo pediste, ignora este correo:\n\n" + link,
            "enlace de restablecimiento",
            link
        );
    }

    private void deliver(String destination, String subject, String text, String kind, String link) {
        final JavaMailSender sender = mailSender.getIfAvailable();
        if (sender == null) {
            log.info("SMTP no configurado; {} para {}: {}", kind, destination, link);
            return;
        }
        final SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(destination);
        message.setSubject(subject);
        message.setText(text);
        executor.execute(() -> sendWithRetries(sender, message, destination, kind));
    }

    /**
     * Corre fuera del hilo de la solicitud para no bloquear el registro mientras se reintenta.
     */
    private void sendWithRetries(JavaMailSender sender, SimpleMailMessage message, String destination, String kind) {
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                sender.send(message);
                log.info("Correo ({}) enviado a {} (intento {} de {})", kind, destination, attempt, maxAttempts);
                return;
            } catch (MailException e) {
                if (attempt == maxAttempts) {
                    log.warn(
                        "No se pudo enviar el correo ({}) a {} tras {} intentos: {}",
                        kind, destination, maxAttempts, e.getMessage()
                    );
                    return;
                }
                log.warn(
                    "Falló el envío del correo ({}) a {} (intento {} de {}): {}",
                    kind, destination, attempt, maxAttempts, e.getMessage()
                );
                try {
                    Thread.sleep(retryDelay.multipliedBy(1L << (attempt - 1)).toMillis());
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
    }
}
