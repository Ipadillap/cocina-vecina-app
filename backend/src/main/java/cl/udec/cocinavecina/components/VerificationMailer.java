package cl.udec.cocinavecina.components;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class VerificationMailer {
    private final ObjectProvider<JavaMailSender> mailSender;
    private final String publicUrl;
    private final String from;

    public VerificationMailer(
        ObjectProvider<JavaMailSender> mailSender,
        @Value("${cocinavecina.public-url}") String publicUrl,
        @Value("${cocinavecina.mail.from}") String from
    ) {
        this.mailSender = mailSender;
        this.publicUrl = publicUrl;
        this.from = from;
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
        try {
            sender.send(message);
        } catch (MailException e) {
            log.warn("No se pudo enviar el correo ({}) a {}: {}", kind, destination, e.getMessage());
        }
    }
}
