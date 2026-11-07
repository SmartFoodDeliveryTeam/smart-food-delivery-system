[![Java CI](https://github.com/AleenShaer/smart-food-delivery-system/actions/workflows/ci.yml/badge.svg)](https://github.com/AleenShaer/smart-food-delivery-system/actions/workflows/ci.yml)

# Smart Food Delivery - Sprint 5

Java 17 console application with Maven, JUnit 5, Mockito, JaCoCo and UTF-8 TXT persistence.

## Build and run

```sh
mvn clean verify
java -jar target/smart-food-delivery-1.0-SNAPSHOT.jar
```

An optional first argument selects another data directory. Sample accounts:

| Username | Password | Role |
| --- | --- | --- |
| customer | customer123 | CUSTOMER |
| manager | manager123 | MANAGER |

These are demo accounts with plain-text passwords.

## Console options

| Option | Operation | Role |
| --- | --- | --- |
| 1, 2 | View open restaurants and available menu | Both |
| 3 | Place standard order using the original item/address prompts | Customer |
| 4 | View own order; managers can view all orders | Both |
| 5 | Cancel Pending order | Customer |
| 6 | Start preparation | Manager |
| 7, 8 | View drivers; assign Nearest or Fastest | Manager |
| 9, 10 | Send out for delivery; mark Delivered | Manager |
| 11, 12 | Confirm order; mark Ready | Manager |
| 13, 14 | Calculate bill; record cash payment | Customer |
| 15 | Place Standard, Express or Scheduled order | Customer |
| 0 | Exit | Both |

Orders follow `PENDING -> CONFIRMED -> PREPARING -> READY -> OUT_FOR_DELIVERY -> DELIVERED`.
Each update accepts only its immediate predecessor. Dispatch requires an assigned driver.
Only Pending orders can be cancelled. Terminal orders cannot be reassigned, repriced or paid.

For a complete flow, create an order, calculate its bill with 13 and record cash with 14.
Restart as manager and use 11, 6, 12, 8, 9 and 10 with the same order UUID.
Driver assignment may happen earlier in the active lifecycle. Assigned drivers remain Busy until cancellation or delivery.
Nearest uses pickup distance; Fastest uses pickup minutes. Ties use driver ID.

## Pricing and cash

| Rule | Amount |
| --- | --- |
| Delivery | 2.00 NIS per km |
| Normal | Subtotal plus delivery fee |
| Peak | Delivery fee multiplied by 1.50 |
| Express | Additional 5.00 NIS |
| Promotional | 10% discount on item subtotal |

These numeric rules are assumptions because the brief does not specify rates.
Pricing, distance fees and discounts use Strategy interfaces with named implementations or factory methods in the same files.
Money uses BigDecimal and HALF_UP rounding to two decimals.
`Order.getTotal()` returns the original item subtotal; `Order.getBill().total()` returns the amount due including delivery and discount.
A Pending order can be billed once. Cash must cover the bill and have at most two decimal places.
Rejected or repeated payments do not save a Paid status. There is no external cash transaction or refund ledger.
Record payment before marking an order Delivered; prepayment is not required by the lifecycle.
Option 3 initially records zero distance; enter the delivery distance when calculating its bill before assigning a driver.

## Order and driver types

Option 15 creates Standard, Express or Scheduled orders with a delivery distance.
Scheduled delivery requires a future ISO-8601 time with an offset, such as `2027-01-01T12:00:00+02:00`.
`OrderService` accepts a Java `Clock`, which is mocked in the scheduling tests.
Express orders add 5.00 NIS to delivery; selecting Express pricing does not charge this fee twice.

| Driver | Maximum delivery distance | Maximum item units |
| --- | --- | --- |
| Bicycle | 5 km | 10 |
| Motorcycle | 20 km | 30 |
| Car | 100 km | 200 |
| Electric | Remaining range | 200 |

Limits are inclusive project assumptions. Driver rules use the order delivery distance, not pickup distance.
Only available drivers for the selected restaurant that support its distance and quantity are considered.
Original six-field driver rows default to Car. Optional eight-field rows use:

```text
id|name|status|restaurantId|pickupDistanceKm|pickupMinutes|type|remainingRangeKm
E1|Lina|AVAILABLE|R1|2.00|4|ELECTRIC|35
```

Types are BICYCLE, MOTORCYCLE, CAR and ELECTRIC; range is required for Electric.

## Storage and notifications

Required data files are in `data/`. Addresses use `city;street;building`, with three nonblank parts.
`delivery-policy.txt` sets the zone, eligible restaurants and minimum item subtotal.
The checks, original catalog format and item price/name snapshots remain in place.
A missing `orders.txt` is empty and created on first successful save.

v4 adds order type and scheduled time and reads original, v2 and v3 rows.
Reading does not rewrite a file. Saving upgrades rows atomically; back up runtime data before using an older application.
Stored bills and payment status survive restarts. Corrupt rows are rejected without overwriting the existing file.
The console application supports one process/writer.

Customer notifications use the existing Observer and NotificationService boundary, with console output by default.
Optional SMTP email uses NOTIFICATION_MODE=email and the SMTP_HOST, SMTP_USER, SMTP_PASSWORD,
SMTP_FROM, SMTP_PORT and SMTP_SECURITY settings in the environment or ignored `.env` file.
SMTP_FROM must be an email address; security is starttls or ssl. Customer emails are the optional fourth users.txt field.
Restaurant and assigned-driver messages use one console observer.

## Architecture and verification

The existing presentation, application, domain and infrastructure layers are retained.
CheckoutService handles billing/payment; order and driver rules stay in the domain.
PaymentService and NotificationService are mocked in tests.
UML documentation will be submitted separately.
The original User Javadoc example remains unchanged.

`mvn clean verify` runs all tests, packages the executable JAR and enforces the original 80% instruction, line and branch limits.
Reports are in `target/surefire-reports/` and `target/site/jacoco/index.html`.
Tests cover valid/invalid state transitions, pricing, payment failures, persistence compatibility and console flows.
Sprint 5 also tests mocked time, order types, driver distance/capacity/range limits and scheduling.

## SonarQube

The manual `SonarQube analysis` workflow requires the `SONAR_TOKEN` repository secret and a reachable server URL.
It builds the project, imports the JaCoCo XML report and waits for the server quality gate.
This workflow has been configured, but a server analysis has not been run locally.
