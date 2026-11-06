package infrastructure.notification;

import application.port.EmailSender;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

public class EmailService implements EmailSender {
    @FunctionalInterface
    interface TransportFactory {
        Transport open(Session session) throws MessagingException;
    }

    private final String host;
    private final int port;
    private final String username;
    private final String password;
    private final InternetAddress from;
    private final Session session;
    private final TransportFactory transports;

    public EmailService(String username, String password) {
        this(gmailSettings(username, password));
    }

    public EmailService(Map<String, String> settings) {
        this(settings, mailSession -> mailSession.getTransport("smtp"));
    }

    EmailService(Map<String, String> settings, TransportFactory transports) {
        this.host = required(settings, "SMTP_HOST").trim();
        this.username = required(settings, "SMTP_USER").trim();
        this.password = required(settings, "SMTP_PASSWORD");
        String security = settings.getOrDefault("SMTP_SECURITY", "starttls").trim().toLowerCase(Locale.ROOT);
        if (!security.equals("starttls") && !security.equals("ssl")) {
            throw new IllegalStateException("SMTP_SECURITY must be starttls or ssl");
        }
        try {
            this.port = Integer.parseInt(settings.getOrDefault("SMTP_PORT", security.equals("ssl") ? "465" : "587").trim());
            if (port < 1 || port > 65535) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException e) {
            throw new IllegalStateException("SMTP_PORT must be between 1 and 65535");
        }
        try {
            this.from = address(settings.getOrDefault("SMTP_FROM", username));
        } catch (MessagingException e) {
            throw new IllegalStateException("SMTP_FROM must be one valid email address", e);
        }
        Properties properties = new Properties();
        properties.setProperty("mail.smtp.host", host);
        properties.setProperty("mail.smtp.port", Integer.toString(port));
        properties.setProperty("mail.smtp.auth", "true");
        properties.setProperty("mail.smtp.ssl.enable", Boolean.toString(security.equals("ssl")));
        properties.setProperty("mail.smtp.starttls.enable", Boolean.toString(security.equals("starttls")));
        properties.setProperty("mail.smtp.starttls.required", Boolean.toString(security.equals("starttls")));
        properties.setProperty("mail.smtp.ssl.checkserveridentity", "true");
        properties.setProperty("mail.smtp.connectiontimeout", "5000");
        properties.setProperty("mail.smtp.timeout", "5000");
        properties.setProperty("mail.smtp.writetimeout", "5000");
        this.session = Session.getInstance(properties);
        this.transports = transports;
    }

    @Override
    public void sendEmail(String to, String subject, String body) {
        if (to == null || to.isBlank() || subject == null || subject.isBlank()
                || subject.contains("\r") || subject.contains("\n") || body == null || body.isBlank()) {
            throw new IllegalArgumentException("Email recipient, single-line subject and body are required");
        }
        MimeMessage message = new MimeMessage(session);
        try {
            message.setFrom(from);
            message.setRecipient(Message.RecipientType.TO, address(to));
            message.setSubject(subject, StandardCharsets.UTF_8.name());
            message.setText(body, StandardCharsets.UTF_8.name());
            message.saveChanges();
            try (Transport transport = transports.open(session)) {
                transport.connect(host, port, username, password);
                transport.sendMessage(message, message.getAllRecipients());
            }
        } catch (MessagingException e) {
            throw new IllegalStateException("Email could not be sent through SMTP", e);
        }
    }

    private static InternetAddress address(String value) throws MessagingException {
        if (value == null || value.isBlank() || value.contains("\r") || value.contains("\n")) {
            throw new jakarta.mail.internet.AddressException("A single email address is required");
        }
        InternetAddress result = new InternetAddress(value.trim(), true);
        result.validate();
        return result;
    }

    private static Map<String, String> gmailSettings(String username, String password) {
        Map<String, String> settings = new java.util.HashMap<>();
        settings.put("SMTP_HOST", "smtp.gmail.com");
        settings.put("SMTP_USER", username);
        settings.put("SMTP_PASSWORD", password);
        return settings;
    }

    private static String required(Map<String, String> settings, String key) {
        String value = settings.get(key);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Missing email setting: " + key);
        }
        return value;
    }
}
