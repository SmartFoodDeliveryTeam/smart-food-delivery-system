package application.usecase;

import application.port.EmailSender;
import application.port.NotificationService;
import application.port.UserRepository;
import domain.model.User;

public class EmailNotificationService implements NotificationService {
    private final UserRepository users;
    private final EmailSender sender;

    public EmailNotificationService(UserRepository users, EmailSender sender) {
        this.users = users;
        this.sender = sender;
    }

    @Override
    public void notifyCustomer(String username, String message) {
        User user = users.findByUsername(username)
                .orElseThrow(() -> new IllegalStateException("Notification customer not found: " + username));
        if (user.getEmail() == null) {
            throw new IllegalStateException("No email configured for customer: " + username);
        }
        sender.sendEmail(user.getEmail(), "Smart Food Delivery - Order update", message);
    }
}
