package domain.model;

public interface DriverType {
    String name();
    boolean supports(Order order);
}
