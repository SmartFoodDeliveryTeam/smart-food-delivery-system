# Smart Food Delivery — optional desktop GUI

## Install into the existing project (Windows)
1. In the existing project, finish or stash any changes, then switch to main and pull the latest changes (or use a new branch if you intend to commit).
2. Extract the add-on. Copy the **gui** folder and **run-gui.cmd** into the existing repository root, next to **pom.xml**, **src**, and **data**. Do not overwrite data or source files.
3. Open that repository folder in VS Code. Terminal > New Terminal.
4. Check `java -version` and `javac -version` (a full JDK 17 or newer).
5. Run ` .\run-gui.cmd ` without the surrounding backticks. Alternatively double-click run-gui.cmd from Explorer.

The launcher compiles the CURRENT Java sources required by the new GUI into target/gui-classes.
The provided dependency jar contains the third-party libraries from the project's supplied shaded artifact (dotenv and Jakarta Mail/Angus; no application/domain/infrastructure/presentation classes).
This avoids installing Maven just to run the GUI. If your project's dependencies change, refresh that jar or use a Maven-built application jar instead.

## Demo users (as provided in data/users.txt)
* customer / customer123
* manager / manager123

For a test order select Olive Kitchen, add 2 Shawarma, fill city Nablus, street Main Street, building 12, distance 2, and click Place order. In My orders select Calculate bill, then Record cash payment. Sign out, sign in as manager, confirm, start preparation, mark ready, assign a driver, send and mark delivered. Sign out, sign in as customer and refresh to see delivery.
The existing delivery policy controls which restaurants are eligible, the address zone and the minimum order amount.

## Integration
The GUI is an additional Swing presentation adapter. It invokes AuthService, CatalogService, OrderService, CheckoutService and DriverAssignmentService, using the same File*Repository implementations, events, policies and data paths. It respects account roles and uses the original pricing strategies, order types and payment rules. The original console Main and Maven build remain unchanged. The GUI is intentionally outside src/main/java, with a separate launcher, so the original Maven test/coverage configuration remains unchanged; GUI code is not part of the existing CI coverage metrics. The demo only has local cash-payment recording, not online payments.
The GUI and console use the same live data files: close one before opening the other to avoid concurrent file writes. Email mode reuses the existing notification settings. No credentials are included except the existing sample demo accounts.

## Verification
Compiled the GUI and required uploaded Java sources (Java 17 source/target) against the supplied dependency jar. The launcher does not compile or modify the original console Main.java. No existing source is overwritten by this add-on.
A headless Swing button-driven smoke run with isolated demo files passed customer login, cart, order placement, bill, payment, manager transitions, driver assignment, delivery and reading saved state. Windows display/launcher has not been tested on your machine.
