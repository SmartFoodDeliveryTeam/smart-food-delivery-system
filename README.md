[![Java CI](https://github.com/AleenShaer/smart-food-delivery-system/actions/workflows/ci.yml/badge.svg)](https://github.com/AleenShaer/smart-food-delivery-system/actions/workflows/ci.yml)

# Smart Food Delivery - Sprints 1 and 2

Java 17, Maven, JUnit 5, Mockito and JaCoCo. A console application using UTF-8 TXT files.

## Run and test

Open the project root containing `pom.xml`, not the `src` folder.

```sh
mvn clean verify
java -jar target/smart-food-delivery-1.0-SNAPSHOT.jar
```

If using Maven Daemon on Windows, replace `mvn` with `mvnd`, or run the full path to `mvnd.cmd`.
Java 17 or later must be installed and `JAVA_HOME` must point to it.
An alternative data folder can be passed as the first argument:

```sh
java -jar target/smart-food-delivery-1.0-SNAPSHOT.jar /path/to/data
```

The folder must contain `users.txt`, `restaurants.txt`, `menu-items.txt`, and, for order operations, `delivery-policy.txt`.
A missing `orders.txt` is treated as an empty order store and is created on the first successful save.

| Username | Password    | Role     |
| -------- | ----------- | -------- |
| customer | customer123 | Customer |
| manager  | manager123  | Manager  |

These are local demo accounts with plain-text passwords.

## Features

Sprint 1 keeps login, open restaurant browsing and available menu items with prices.
Both roles can browse. Menu displays now include the item ID.

Sprint 2 adds:

- Customer: place, view and cancel their own orders.
- Manager: view an order and start its preparation using option 6.
- UUID order identifiers and initial `PENDING` status.
- Exact `BigDecimal` item totals, with the item name and unit price copied from the selected restaurant's current menu into the order.
- Validation of the restaurant, item IDs, availability, quantities, required data and delivery policy before saving.
- Persistent orders that can be viewed after restarting the application.

A customer cannot access another customer's order. Managers cannot place or cancel customer orders.
Manager access covers all demo restaurants; manager-to-restaurant ownership is not modeled in these sprints.
No delivery fees, discounts, payment, drivers or notifications are implemented in Sprint 2.

## Example

Log in with `customer` / `customer123`. Enter the following answers one per prompt:

```text
3
R1
M1
2
M2
1
0
Nablus;Main Street;12
```

The created order displays a UUID, `PENDING`, Shawarma x 2, Salad x 1 and total **46.50 NIS**.
Choose `4` and paste that UUID to view it. Choose `5` and paste the same UUID to cancel it.
The status becomes `CANCELLED`, and viewing the order again retains the same items and total.
Use IDs as displayed: `R1` is a restaurant ID; `M1` is an item ID. Enter `1`, not `1.`, for menu options.
Enter each selected item once with its complete quantity. Enter `0` at the item prompt to finish selection.
Invalid input reports an error and returns to the main menu; it never saves the unfinished order.

To check preparation: create a second pending order, exit, log in as manager, choose `6` and enter its ID.
After that, customer cancellation is rejected and the order remains `PREPARING`.

## Delivery policy assumptions

The assignment specifies a zone, a minimum and a valid address, but does not give their values or representation.
The following are **project assumptions**, not values from the assignment:

```properties
# data/delivery-policy.txt
deliveryZone=Nablus
restaurantIds=R1,R3
minimumOrderValue=20.00
```

The restaurant ID allow-list defines which restaurants are inside the zone.
R4 / Outside Kitchen is intentionally open but outside the configured zone, for manual rejection testing.
An address must contain three nonblank parts: `city;street;building`.
The city must match `deliveryZone` ignoring letter case and surrounding spaces; multiline addresses are rejected.
Building names or numbers are accepted; this is format validation, not verification of a physical location.
Orders equal to the configured minimum are accepted. Smaller totals are rejected.
Edit the TXT settings and restart the application to apply them. No maps or external APIs are used.

Only `PENDING`, `PREPARING` and `CANCELLED` exist in Sprint 2.
A pending order can become preparing or cancelled. Repeated cancellation and cancellation after preparation are rejected.
`CONFIRMED` is intentionally deferred to Sprint 4, so it has no cancellation rule in the current implementation.
The direct pending-to-preparing operation is the minimum needed to exercise US2.4; it will be revised when the full lifecycle is introduced.

## TXT storage

Existing Sprint 1 formats remain supported:

```text
users.txt:       username|password|role
restaurants.txt: restaurantId|name|open
menu-items.txt:  restaurantId|name|price|available
```

The preferred menu format adds a stable ID:

```text
restaurantId|itemId|name|price|available
R1|M1|Shawarma|18.00|true
```

For legacy four-column rows, the item name acts as its ID. IDs must be unique within a restaurant.
Do not mix duplicate IDs within the same restaurant. Five-column IDs remain stable when names or prices change.
Catalog booleans are `true` / `false`; role values are `CUSTOMER` / `MANAGER`.
Avoid `|` and line breaks in catalog fields; they are delimiters, not escaped text.

`FileOrderRepository` stores one complete order per line in `data/orders.txt`:

```text
base64(id)|base64(customer)|base64(restaurant)|base64(address)|STATUS|base64(itemId)|base64(itemName)|unitPrice|quantity|...
```

Each additional item adds four fields. Base64 is UTF-8 delimiter encoding, not encryption.
The total is reconstructed from stored price snapshots and quantities, without looking up current menu prices.
Order files are maintained by the application; do not edit them manually.

Every save writes the complete replacement to a temporary file in the same directory, then atomically replaces `orders.txt`.
If an atomic replacement is unsupported, saving fails rather than falling back to a partial overwrite.
Malformed existing order data is reported and preserved. The repository supports this single-process console application;
concurrent processes or multiple writers sharing a file are outside its scope.
The generated order store and temporary files are ignored by Git.
TXT storage continues the existing project choice; the brief's suggested persistence examples are in-memory or SQL.

## Architecture and documentation

- `presentation`: console input, output and dependency construction.
- `application.usecase`: authentication, catalog and order operations, repository orchestration and role/ownership checks.
- `application.port`: repository interfaces.
- `domain.model`: immutable order data, item price snapshots and order state rules, plus existing catalog/account classes.
- `domain.policy`: configurable delivery rules.
- `infrastructure.persistence`: TXT repositories and policy configuration loading.

UML for all implemented classes/interfaces/enums: `docs/sprint2.puml` (PlantUML).
`User` includes Javadoc for the class, all fields, constructor and methods.

## Tests and CI

`mvn clean verify` runs all tests, creates the executable JAR, produces `target/site/jacoco/index.html`,
and enforces the existing 80% minimum for instructions, lines **and branches**, without coverage exclusions.
JUnit 5 covers the original Sprint 1 behavior, order operations, invalid input, delivery boundaries and status preservation.
Mockito isolates `RestaurantRepository` and `OrderRepository` in service tests.
File tests use real temporary UTF-8 files, and console tests simulate input and capture output.
`OrderPersistenceTest` checks the complete service-to-file flow and historical prices after menu changes.

The existing GitHub Actions workflow runs Maven verify on pushes and pull requests, then uploads reports and the runnable JAR with data.
It provides CI and build artifacts. Deployment and SonarQube configuration are separate work; they are not added here.
No commits, pushes or merges are performed by this update.
