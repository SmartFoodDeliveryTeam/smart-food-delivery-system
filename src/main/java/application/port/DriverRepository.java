package application.port;

import domain.model.Driver;
import java.util.List;

public interface DriverRepository {
    List<Driver> findAll();
}
