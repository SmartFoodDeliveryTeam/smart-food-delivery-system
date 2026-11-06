package infrastructure.notification;

import application.port.NotificationService;

public class ConsoleNotificationService implements NotificationService {
    @Override
    public void notifyCustomer(String username, String message) {
        System.out.println("Notification to " + username + ": " + message);
    }
}
