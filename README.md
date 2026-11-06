[![Java CI](https://github.com/AleenShaer/smart-food-delivery-system/actions/workflows/ci.yml/badge.svg)](https://github.com/AleenShaer/smart-food-delivery-system/actions/workflows/ci.yml)

# Smart Food Delivery - Sprints 1, 2 and 3

Java 17, Maven, JUnit 5, Mockito and JaCoCo. Console application with UTF-8 TXT persistence and optional SMTP email notifications.

## Build, test and run

Open the project root containing `pom.xml`.

```sh
mvn clean verify
java -jar target/smart-food-delivery-1.0-SNAPSHOT.jar
```

For Maven Daemon, use `mvnd clean verify`. Java 17 or later must be available.
An alternative data directory can be passed as the first argument:

```sh
java -jar target/smart-food-delivery-1.0-SNAPSHOT.jar /path/to/data
```

| Username | Password | Role |
| --- | --- | --- |
| customer | customer123 | CUSTOMER |
| manager | manager123 | MANAGER |

These are demo accounts with plain-text passwords. Enter credentials without extra spaces.

## Implemented behavior

Sprint 1: customer/manager login; open restaurants; available menu items with correct prices.

Sprint 2: customer places an order with a UUID, Pending status, quantities, address and exact BigDecimal total;
validates all data and delivery rules before saving; customers view/cancel their own orders;
managers start preparation. Item names and prices are copied into the order and survive catalog price changes.

Sprint 3:

- Managers view drivers and assign one eligible driver using Nearest or Fastest selection.
- Eligible means AVAILABLE and registered for the order's restaurant.
- The order stores its assigned driver ID; a second assignment to the same order is rejected.
- A driver assigned to an active order is BUSY and cannot be selected for another order.
- Cancelling a Pending order or delivering an order releases its driver. The order retains the driver ID for history.
- Customer notifications are produced on assignment and actual order status changes, including out-for-delivery and delivered.
- Notifications occur after storage succeeds. Failed validation or persistence produces no success notification.

Customers cannot manage drivers or delivery statuses. Managers can view all demo orders, but cannot place or cancel customer orders.

## Console options

| Option | Operation | Role |
| --- | --- | --- |
| 1 | View open restaurants | Both |
| 2 | View available menu | Both |
| 3 | Place order | Customer |
| 4 | View order | Customer: own orders; Manager: all orders |
| 5 | Cancel Pending order | Customer: own orders |
| 6 | Start preparation | Manager |
| 7 | View drivers and their effective status | Manager |
| 8 | Assign driver; choose 1 Nearest or 2 Fastest | Manager |
| 9 | Send order out for delivery | Manager |
| 10 | Mark order delivered | Manager |
| 0 | Exit | Both |

The customer menu hides manager operations; typing their numbers still fails permission checks.
Enter `1`, not `1.`, for an option. Use restaurant/item IDs as displayed, such as `R1` and `M1`.
Enter each item once with its full quantity, then `0` at the item prompt to finish selection.
An invalid quantity or duplicate item reports an error and returns to the menu without saving a partial order.

## Example: create, assign and deliver

1. Log in as customer. Choose 3, restaurant R1, item M1, quantity 2, then item 0 and address `Nablus;Main Street;12`.
2. The order total is 36.00 NIS. Copy its complete UUID from `Order ID:`.
3. Exit with 0. Start the JAR again and log in as manager.
4. Choose 8, paste the UUID and choose strategy 1. D1 is assigned in the demo data.
5. Choose 7: D1 now displays BUSY. The assignment also remains after restarting the application.
6. Choose 6 and the UUID to start preparation.
7. Choose 9 and the UUID: the order becomes OUT_FOR_DELIVERY and a customer notification is displayed.
8. Choose 10 and the UUID: the order becomes DELIVERED, a customer notification is displayed and D1 becomes AVAILABLE.
9. Customer option 4 displays the persisted state, driver ID, original items and unchanged total.

On a new order, strategy 2 selects D2 when both D1 and D2 are available: D2 has a shorter pickup ETA.
A pending assigned order can instead be cancelled by its customer, releasing its driver.

## Strategy and eligibility assumptions

`data/drivers.txt` contains:

```text
driverId|name|baseStatus|restaurantId|distanceKm|pickupMinutes
D1|Ahmad|AVAILABLE|R1|1.20|8
D2|Omar|AVAILABLE|R1|3.00|4
D3|Sami|BUSY|R1|0.50|1
```

Each driver is registered for one restaurant in this small demo. Driver IDs are globally unique.
Distances and pickup ETAs are editable estimates to the registered restaurant, not live location data.
Nearest minimizes distanceKm. Fastest minimizes pickupMinutes, not distance or driving speed.
Equal scores are resolved by driver ID, making results independent of file order.
Zero distance/time is valid for a driver already at the restaurant; negative values are invalid.
The registration and estimate representation are project assumptions, not numeric rules specified by the assignment.
No maps, GPS, HTTP APIs, vehicle types or driver accounts are added in Sprint 3.

## One source of truth for driver availability

`drivers.txt` contains baseline availability. An AVAILABLE driver with an active assignment in `orders.txt`
is returned as BUSY by FileDriverRepository. A baseline BUSY driver remains unavailable regardless of assignments.
Order assignment is therefore persisted with a single atomic order-file save; a second driver-status file cannot fall out of sync.
The driver file itself is not rewritten when orders change.

The driver remains reserved in Pending, Preparing and Out-for-Delivery and is released at Cancelled or Delivered.
OrderRepository.findAll lets the file adapter derive this state after a restart.
The repository supports the existing single-process, single-writer console application. Multiple application processes/writers are outside its scope.

## Notifications and Observer Pattern

OrderService and DriverAssignmentService publish immutable OrderEvent records after saving.
OrderEventPublisher distributes each event to its registered OrderObserver instances.
CustomerNotificationObserver formats the message and calls the NotificationService port.
NotificationFactory selects the console adapter by default or EmailNotificationService when NOTIFICATION_MODE=email.
EmailNotificationService resolves the customer's email through UserRepository and calls EmailSender.sendEmail(to, subject, body).
EmailService uses Jakarta Mail / Eclipse Angus to send through an authenticated TLS SMTP server.
Configure the account address and a local .env file or SMTP environment variables using `docs/EMAIL-SETUP.md`.
Console mode remains a local demonstration. SMTP acceptance is not a guarantee of inbox placement;
there is no durable notification inbox or delivery/retry queue.

Normal construction in Main shares a publisher containing the customer observer.
The original three-argument OrderService constructor remains available for Sprint 2 compatibility and uses no observers.
Mockito replaces NotificationService in tests and verifies recipients, messages and ordering relative to persistence.
An observer failure is logged without undoing the saved operation; other observers still receive the event.
A failed operation emits no event. Repeated invalid status updates therefore do not generate duplicate success notifications.

## Status scope across sprints

Sprint 3 has the minimum path needed to exercise delivery notifications:

```text
PENDING -> PREPARING -> OUT_FOR_DELIVERY -> DELIVERED
PENDING -> CANCELLED
```

Assign a driver in Pending or Preparing. Dispatch requires Preparing and an assigned driver.
Only Out-for-Delivery can become Delivered. Delivered/Cancelled orders cannot be reassigned or modified through these operations.

This is an interim path: Confirmed and Ready, the complete US4.1 lifecycle, delivery fees, dynamic pricing and payment remain Sprint 4 work.
No fees, discounts or payment amounts are added to existing totals.

## TXT compatibility and delivery policies

Required demo data: users.txt, restaurants.txt, menu-items.txt, delivery-policy.txt and drivers.txt.
Drivers are only read for driver operations, so existing login/catalog/order workflows do not depend on drivers.txt.
A missing orders.txt is empty and is created on the first successful order save.

```text
users.txt:       username|password|role|email (fourth field optional)
restaurants.txt: restaurantId|name|open
menu-items.txt:  restaurantId|itemId|name|price|available
```

Legacy four-column menu rows `restaurantId|name|price|available` remain valid; their names act as item IDs.
Catalog boolean values are true/false. Avoid pipes and line breaks in catalog fields.

`data/delivery-policy.txt` retains the Sprint 2 assumptions:

```properties
deliveryZone=Nablus
restaurantIds=R1,R3
minimumOrderValue=20.00
```

The assignment specifies the checks but not these values. Edit the TXT settings and restart to change them.
Addresses use three nonblank parts `city;street;building`, with city matching the configured zone ignoring case/surrounding spaces.
This checks format and zone, not whether a real building exists. Equal-to-minimum totals are accepted.
R4 is open but deliberately outside the configured zone.

Existing Sprint 2 order rows are still readable without changing their IDs, snapshots or totals.
New saves use a versioned format that adds a nullable driver ID:

```text
v2|base64(id)|base64(customer)|base64(restaurant)|base64(address)|STATUS|base64(driverId-or-empty)|item fields...
item fields: base64(itemId)|base64(name)|unitPrice|quantity
```

Base64 encodes UTF-8 delimiters; it is not encryption. Totals are reconstructed from stored prices, not the current menu.
Reading old files does not rewrite them. The first successful save upgrades all rows to v2 atomically.
Keep a backup of runtime orders.txt before applying this update; the older Sprint 2 application cannot read v2 rows.
Never replace runtime orders with an empty demo store. It is intentionally absent from the update archive and ignored by Git.
Corrupt existing rows are reported and preserved. Saves use a temporary file and atomic replacement on the same filesystem.
TXT continues the existing project choice; the brief's suggested persistence examples were in-memory or SQL.

## Architecture, tests and documentation

- presentation: console interaction and composition of dependencies.
- application.port: repository, observer and notification contracts.
- application.usecase: order/assignment orchestration, authorization, publisher and customer observer.
- domain.model: immutable order/driver/event data and order state rules.
- domain.policy: delivery checks and driver-selection Strategy implementations.
- infrastructure.persistence: TXT parsing and effective driver availability.
- infrastructure.notification: local console notification adapter.

`docs/sprint3.puml` describes all currently implemented classes/interfaces/enums and both patterns.
Older sprint diagrams and validation documents are historical snapshots. User retains the complete required Javadoc.
`docs/APPLY-SPRINT3.md` lists every added/replaced file and installation steps.
`docs/sprint3-validation.md` contains executed acceptance checks and coverage results.

`mvn clean verify` runs the full JUnit 5 suite, builds the executable JAR and writes coverage to `target/site/jacoco/index.html`.
The original 80% bundle limits for instructions, lines and branches remain unchanged, with no exclusions.
All 168 Sprint 2 tests are retained unchanged. New tests cover both strategies, assignment, double-booking prevention,
release on cancel/delivery, notification mocks and failure behavior, old file migration and console integration.
The extensionless Mockito MockMaker resource selects mock-maker-subclass; only interfaces are mocked.

The existing Java CI workflow is unchanged: Maven verify on pushes/PRs, reports and JAR/data artifacts.
For email support, pom.xml now includes Jakarta Mail API 2.1.5, Angus Mail 2.0.5 at runtime and Maven Shade Plugin 3.6.1.
dotenv-java 3.2.0 loads the optional .env settings; .env files are ignored by Git and .env.example is supplied.
The executable JAR bundles its mail and dotenv dependencies, so the existing java -jar command and CI packaging still work.
Surefire forces NOTIFICATION_MODE=console in test processes; SMTP unit tests use mocked transports and do not contact a real server.
An overlap warning for META-INF/MANIFEST.MF during shading is expected: ManifestResourceTransformer writes the runnable application manifest.
The existing JaCoCo minimums remain unchanged. See docs/EMAIL-SETUP.md for the email update's validation results.
Deployment and SonarQube are separate work. This update performs no commit, push or merge.
