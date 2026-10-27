[![Java CI](https://github.com/AleenShaer/smart-food-delivery-system/actions/workflows/ci.yml/badge.svg?branch=feature%2Fsprint-1&event=push)](https://github.com/AleenShaer/smart-food-delivery-system/actions/workflows/ci.yml)
# Smart Food Delivery - Sprint 1

Java 17, Maven. Console application with in-memory demo data.

```sh
mvn clean verify
java -jar target/smart-food-delivery-1.0-SNAPSHOT.jar
```

Or run `presentation.Main` in VS Code.

| Username | Password    | Role     |
| -------- | ----------- | -------- |
| customer | customer123 | Customer |
| manager  | manager123  | Manager  |

Login, view open restaurants, and view available menu items and prices.
Both roles can browse. No extra manager permissions are assumed.
Passwords are plain text for these demo accounts only.

Coverage after Maven verify: `target/site/jacoco/index.html`.
Class diagram: `docs/sprint1.mmd` (Mermaid).
User contains the required Javadoc.
