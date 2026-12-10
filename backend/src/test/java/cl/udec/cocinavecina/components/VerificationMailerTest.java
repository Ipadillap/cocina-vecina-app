package cl.udec.cocinavecina.components;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.time.Duration;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VerificationMailerTest {
    private final JavaMailSender sender = mock(JavaMailSender.class);

    @SuppressWarnings("unchecked")
    private VerificationMailer mailer(int attempts) {
        final ObjectProvider<JavaMailSender> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(sender);
        return new VerificationMailer(provider, "https://x.cl", "CV <no-reply@x.cl>", attempts, Duration.ofMillis(1));
    }

    @Test
    void retriesUntilItSucceeds() {
        doThrow(new MailSendException("timeout"))
            .doThrow(new MailSendException("timeout"))
            .doNothing()
            .when(sender).send(any(SimpleMailMessage.class));

        mailer(3).send("ana@example.cl", "tok");

        verify(sender, timeout(2000).times(3)).send(any(SimpleMailMessage.class));
    }

    @Test
    void givesUpAfterMaxAttempts() throws Exception {
        doThrow(new MailSendException("timeout")).when(sender).send(any(SimpleMailMessage.class));

        mailer(3).sendPasswordReset("ana@example.cl", "tok");

        verify(sender, timeout(2000).times(3)).send(any(SimpleMailMessage.class));
        Thread.sleep(100);
        verify(sender, org.mockito.Mockito.times(3)).send(any(SimpleMailMessage.class));
    }

    @Test
    void doesNotRetryAfterSuccess() throws Exception {
        doNothing().when(sender).send(any(SimpleMailMessage.class));

        mailer(3).send("ana@example.cl", "tok");

        verify(sender, timeout(2000).times(1)).send(any(SimpleMailMessage.class));
        Thread.sleep(100);
        verify(sender, org.mockito.Mockito.times(1)).send(any(SimpleMailMessage.class));
    }
}
