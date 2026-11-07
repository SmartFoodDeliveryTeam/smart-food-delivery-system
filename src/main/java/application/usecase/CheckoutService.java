package application.usecase;

import application.port.OrderRepository;
import application.port.PaymentService;
import domain.model.Bill;
import domain.model.Order;
import domain.model.Role;
import domain.model.User;
import domain.policy.DeliveryPricingStrategy;
import domain.policy.PricingStrategy;
import java.math.BigDecimal;

public class CheckoutService {
    private final OrderRepository orders;
    private final DeliveryPricingStrategy deliveryPricing;
    private final PaymentService payments;

    public CheckoutService(OrderRepository orders, DeliveryPricingStrategy deliveryPricing, PaymentService payments) {
        this.orders = orders;
        this.deliveryPricing = deliveryPricing;
        this.payments = payments;
    }

    public Order priceOrder(User customer, String id, BigDecimal distance, PricingStrategy pricing) {
        Order order = ownedOrder(customer, id);
        if (pricing == null) {
            throw new IllegalArgumentException("Pricing strategy is required");
        }
        BigDecimal fee = deliveryPricing.calculate(distance);
        if (order.getDriverId() != null && distance.compareTo(order.getDistanceKm()) != 0) {
            throw new IllegalArgumentException("Delivery distance cannot change after driver assignment");
        }
        Bill calculated = pricing.calculate(order.getTotal(), fee);
        BigDecimal typeFee = calculated.pricing().equals("EXPRESS") ? BigDecimal.ZERO : order.getType().additionalFee();
        Bill bill = new Bill(calculated.subtotal(), calculated.deliveryFee().add(typeFee), calculated.discount(), calculated.pricing());
        Order priced = order.withBill(bill, distance);
        orders.save(priced);
        return priced;
    }

    public Order payCash(User customer, String id, BigDecimal cashReceived) {
        Order order = ownedOrder(customer, id);
        Order paid = order.markPaid();
        if (cashReceived == null || cashReceived.signum() < 0 || cashReceived.scale() > 2
                || cashReceived.compareTo(order.getBill().total()) < 0) {
            throw new IllegalArgumentException("Cash received must cover the final bill");
        }
        if (!payments.pay(id, order.getBill().total(), cashReceived)) {
            throw new IllegalArgumentException("Cash payment was rejected");
        }
        orders.save(paid);
        return paid;
    }

    private Order ownedOrder(User customer, String id) {
        if (customer == null || customer.getRole() != Role.CUSTOMER) {
            throw new IllegalArgumentException("A customer login is required");
        }
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Order ID is required");
        }
        Order order = orders.findById(id).orElseThrow(() -> new IllegalArgumentException("Order not found"));
        if (!order.getCustomerUsername().equals(customer.getUsername())) {
            throw new IllegalArgumentException("Order belongs to another customer");
        }
        return order;
    }
}
