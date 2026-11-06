package infrastructure.notification;

import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EmailServiceTest {
    private Map<String, String> settings() {
        return new HashMap<>(Map.of("SMTP_HOST", "smtp.example.test", "SMTP_USER", "sender@example.test",
                "SMTP_PASSWORD", "test-password"));
    }

    @Test
    void retainsOriginalGmailConstructorWithoutMakingANetworkCall() {
        assertNotNull(new EmailService("sender@example.test", "test-password"));
    }

    @Test
    void sendEmailBuildsUtf8MessageAndUsesAuthenticatedStartTls() throws Exception {
        Transport transport = mock(Transport.class);
        AtomicReference<Session> session = new AtomicReference<>();
        EmailService sender = new EmailService(settings(), value -> {
            session.set(value);
            return transport;
        });
        sender.sendEmail("customer@example.test", "تحديث الطلب", "تم تسليم طلبك");
        var sequence = inOrder(transport);
        sequence.verify(transport).connect("smtp.example.test", 587, "sender@example.test", "test-password");
        ArgumentCaptor<Message> message = ArgumentCaptor.forClass(Message.class);
        sequence.verify(transport).sendMessage(message.capture(), any());
        sequence.verify(transport).close();
        assertEquals("تحديث الطلب", message.getValue().getSubject());
        assertEquals("تم تسليم طلبك", message.getValue().getContent());
        assertEquals("customer@example.test", message.getValue().getAllRecipients()[0].toString());
        assertEquals("sender@example.test", message.getValue().getFrom()[0].toString());
        assertEquals("true", session.get().getProperty("mail.smtp.starttls.required"));
        assertEquals("true", session.get().getProperty("mail.smtp.ssl.checkserveridentity"));
        assertEquals("true", session.get().getProperty("mail.smtp.auth"));
        assertEquals("5000", session.get().getProperty("mail.smtp.connectiontimeout"));
        assertEquals("5000", session.get().getProperty("mail.smtp.timeout"));
        assertEquals("5000", session.get().getProperty("mail.smtp.writetimeout"));
    }

    @Test
    void supportsImplicitTlsAndAnExplicitFromAddress() throws Exception {
        Map<String, String> settings = settings();
        settings.put("SMTP_SECURITY", "SSL");
        settings.put("SMTP_FROM", "orders@example.test");
        Transport transport = mock(Transport.class);
        AtomicReference<Session> session = new AtomicReference<>();
        new EmailService(settings, value -> { session.set(value); return transport; })
                .sendEmail("customer@example.test", "Update", "Delivered");
        verify(transport).connect("smtp.example.test", 465, "sender@example.test", "test-password");
        ArgumentCaptor<Message> message = ArgumentCaptor.forClass(Message.class);
        verify(transport).sendMessage(message.capture(), any());
        assertEquals("orders@example.test", message.getValue().getFrom()[0].toString());
        assertEquals("true", session.get().getProperty("mail.smtp.ssl.enable"));
        assertEquals("false", session.get().getProperty("mail.smtp.starttls.enable"));
    }

    @Test
    void supportsCustomPortsAndPreservesPasswordExactly() throws Exception {
        Map<String, String> settings = settings();
        settings.put("SMTP_PORT", " 2525 ");
        settings.put("SMTP_PASSWORD", " password-with-spaces ");
        Transport transport = mock(Transport.class);
        new EmailService(settings, session -> transport).sendEmail("customer@example.test", "Update", "Delivered");
        verify(transport).connect("smtp.example.test", 2525, "sender@example.test", " password-with-spaces ");
    }

    @ParameterizedTest
    @ValueSource(strings = {"SMTP_HOST", "SMTP_USER", "SMTP_PASSWORD"})
    void requiresConnectionSettingsWithoutExposingSecretValues(String key) {
        Map<String, String> settings = settings();
        settings.remove(key);
        IllegalStateException error = assertThrows(IllegalStateException.class, () -> new EmailService(settings));
        assertTrue(error.getMessage().contains(key));
        assertFalse(error.getMessage().contains("test-password"));
        settings.put(key, " ");
        assertThrows(IllegalStateException.class, () -> new EmailService(settings));
    }

    @ParameterizedTest
    @ValueSource(strings = {"bad", "0", "-1", "65536", ""})
    void rejectsInvalidPorts(String value) {
        Map<String, String> settings = settings();
        settings.put("SMTP_PORT", value);
        assertThrows(IllegalStateException.class, () -> new EmailService(settings));
    }

    @Test
    void rejectsUnknownSecurityAndInvalidFromHeaders() {
        Map<String, String> settings = settings();
        settings.put("SMTP_SECURITY", "none");
        assertThrows(IllegalStateException.class, () -> new EmailService(settings));
        settings.put("SMTP_SECURITY", "starttls");
        for (String from : new String[]{"", "bad", "a@example.test\r\nBcc:x@example.test"}) {
            settings.put("SMTP_FROM", from);
            assertThrows(IllegalStateException.class, () -> new EmailService(settings));
        }
    }

    @Test
    void rejectsMissingFieldsAndHeaderInjectionWithoutOpeningTransport() {
        Transport transport = mock(Transport.class);
        EmailService sender = new EmailService(settings(), session -> transport);
        for (String value : new String[]{null, "", " "}) {
            assertThrows(IllegalArgumentException.class, () -> sender.sendEmail(value, "Update", "Delivered"));
            assertThrows(IllegalArgumentException.class, () -> sender.sendEmail("a@example.test", value, "Delivered"));
            assertThrows(IllegalArgumentException.class, () -> sender.sendEmail("a@example.test", "Update", value));
        }
        for (String subject : new String[]{"Subject\rBcc: x@example.test", "Subject\nBcc: x@example.test"}) {
            assertThrows(IllegalArgumentException.class, () -> sender.sendEmail("a@example.test", subject, "Message"));
        }
        for (String to : new String[]{"bad", "a@example.test,b@example.test", "a@example.test\r\nBcc:x@example.test"}) {
            assertThrows(IllegalStateException.class, () -> sender.sendEmail(to, "Update", "Message"));
        }
        verifyNoInteractions(transport);
    }

    @Test
    void connectionOrDeliveryFailureIsReportedAndTransportIsClosed() throws Exception {
        Transport transport = mock(Transport.class);
        doThrow(new MessagingException("Connection unavailable")).when(transport).connect(anyString(), anyInt(), anyString(), anyString());
        EmailService sender = new EmailService(settings(), session -> transport);
        assertThrows(IllegalStateException.class, () -> sender.sendEmail("customer@example.test", "Update", "Message"));
        verify(transport).close();
        verify(transport, never()).sendMessage(any(), any());
        reset(transport);
        doThrow(new MessagingException("Delivery unavailable")).when(transport).sendMessage(any(), any());
        assertThrows(IllegalStateException.class, () -> sender.sendEmail("customer@example.test", "Update", "Message"));
        verify(transport).close();
        assertThrows(IllegalStateException.class, () -> new EmailService(settings(), session -> {
            throw new MessagingException("Provider unavailable");
        }).sendEmail("customer@example.test", "Update", "Message"));
    }
}
