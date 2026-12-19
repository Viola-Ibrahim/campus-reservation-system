# Campus Facilities & Equipment Reservation System
The Campus Facilities & Equipment Reservation System enables students, teaching assistants, faculty, and facility administrators to reserve study rooms, laboratories, meeting spaces, and shared equipment. Different resources have different policies, approval steps, check-in rules, and calendar integrations. The system must avoid conflicting reservations and handle waitlists fairly.
## Modules and Features

**Accounts, Roles & Eligibility**

* **Description**: Campus members have distinct privileges for various resource types.
* **Functionality**: Log in as student/faculty/staff/admin; enforce time limits, training prerequisites, and access permissions.

**Resource Catalog & Hierarchy**

* **Description**: Administrators maintain buildings, rooms, and equipment records.
* **Functionality**: Add/edit locations and assets; show capacity, features, ownership, operating hours, and maintenance periods.

**Search, Availability & Reservations**

* **Description**: Users find appropriate resources and request time slots.
* **Functionality**: Filter by capacity, accessibility, equipment, and schedule; block overlaps; create and modify reservations.

**Approval Rules & Booking Lifecycles**

* **Description**: Some bookings require multiple checks before confirmation.
* **Functionality**: Support immediate and approval-based bookings; route lab requests for safety review; approve/reject/cancel requests.

**Waitlists, Check-In & Notifications**

* **Description**: Reservation changes affect other users waiting for a resource.
* **Functionality**: Join waitlists; notify eligible users when slots reopen; record check-in/no-show and release unused reservations.

**Calendar Sync & Utilization Reports**

* **Description**: Users see bookings on calendars and admins inspect demand.
* **Functionality**: Import/export mock calendar events; display daily schedules; report utilization and frequent cancellations.

## Deliverables

* **System with GUI**: A working, user-friendly desktop, web, or mobile application in any programming language. Core workflows must be demonstrable using real or simulated data.
* **Design Patterns**: At least seven distinct, genuinely integrated GoF patterns spanning the three GoF categories. Merely naming classes after patterns or creating unused examples does not count.
* **UML Class Diagram**: A readable class diagram showing major components, relationships, and the concrete participants in each implemented pattern.
* **Documentation**: Provide a short matrix (pattern, design problem, participating classes, usage scenario, benefit/trade-off), plus a runnable scenarios covering each pattern.
## Member 5 — Waitlists, Check-In & Notifications

Member 5 is implemented in `src/main/java/com/campus/waitlist/`.

- `WaitlistService` keeps a FIFO queue for each resource and exact time slot. It implements Member 4's `LifecycleTransitionListener` and, when a lifecycle transition releases a slot, offers it to the oldest eligible user (WAITING -> NOTIFIED -> BOOKED).
  - One active entry per user/resource/slot; slots in the past are refused.
  - `cancel(entryId, userId)` lets the owner leave the queue or decline an offer; a declined offer goes straight to the next person.
  - `expireStaleOffers(holdTime)` expires offers nobody booked (WAITING/NOTIFIED -> EXPIRED) and passes them on.
  - Only one offer is held per slot, and an offer is only sent while the slot is really free.
- `WaitlistRules` is the plug-in seam for rules owned by other members. `CampusSystemFacade` supplies: join only when a booking really holds the slot (Member 3), offer only when the slot is free (Member 3), skip users who are not eligible (Member 1 `BookingPolicy`; they keep their place).
- `NotificationService` publishes notifications to registered `WaitlistObserver` listeners (Observer pattern). A failing observer is logged and skipped; it can no longer break other observers or the booking lifecycle.
- `CheckInService` and `NoShowService` call Member 4's `ApprovalWorkflowService`, so lifecycle rules remain in one place. `NoShowService.autoReleaseOverdue(actor, grace)` is the auto-release: every CONFIRMED booking not checked in within the grace period after its start becomes NO_SHOW, which frees the slot and notifies the waitlist (actor must be STAFF/ADMIN).
- A notification does not reserve a slot automatically. The notified user must book through Member 3's `ReservationService`, where Member 1's eligibility rules and Member 2's resource data are still checked.
- `InMemoryWaitlistRepository` is an in-memory implementation, consistent with the project's current in-memory reservation repository. It is not persistent storage.

### Register Member 5

Create these objects in the application's composition root after the shared reservation repository, resource provider and approval workflow have been created (`CampusSystemFacade` already does this and also passes its `WaitlistRules`):

```java
NotificationService notifications = new NotificationService();
WaitlistService waitlists = new WaitlistService(
        new InMemoryWaitlistRepository(), notifications,
        Clock.systemDefaultZone(), rules);          // rules: optional, WaitlistRules.NONE by default
waitlists.connectTo(approvalWorkflowService);
notifications.addObserver(notification ->
        System.out.println("Notification for " + notification.getUserId()
                + ": " + notification.getMessage()));
NoShowService noShows = new NoShowService(approvalWorkflowService);
noShows.autoReleaseOverdue(staffOrAdmin, Duration.ofMinutes(15));   // run periodically / from the GUI button
```

The same `ApprovalWorkflowService` instance must be used for booking lifecycle actions. Do not create a separate lifecycle context for the waitlist.

### Integration tests

`src/test/java/com/campus/reservations/WaitlistIntegrationTest.java` covers FIFO notification after cancellation, matching resource/time-slot behavior, check-in, and no-show release. The tests use the project's shared test fixture and real Member 4 workflow with Member 3's reservation repository and Member 2's resource provider.

`src/test/java/com/campus/waitlist/` adds: `WaitlistQueueRulesTest` (duplicates, leaving, declining, expiry, eligibility, availability, failing observers), `AutoReleaseTest` (grace period, idempotence, permissions) and `FacadeWaitlistFlowTest` (the same rules end-to-end through `CampusSystemFacade` with demo data).

## Member 5 tests

Member 5 unit tests are under `src/test/java/com/campus/waitlist`:
- `WaitlistEntryTest`
- `WaitlistRepositoryTest`
- `WaitlistServiceTest`
- `NotificationServiceTest`

The existing `src/test/java/com/campus/reservations/WaitlistIntegrationTest.java`
covers the waitlist lifecycle with the reservation and approval modules.

Run all tests from the project root with:

```bash
mvn test
```

The project now includes a Maven `pom.xml` with JUnit 5. In IntelliJ, open the
project root (the folder containing `pom.xml`), allow Maven to load, then run
the test classes from the test tree or use the Maven tool window's `test` goal.

Note: the waitlist repository is currently in-memory. These tests verify the
current implementation and do not imply persistent database storage.

## Member 6 — Calendar Sync, Utilization Reports, Facade, GUI & Documentation

Member 6 integrates all six modules behind `CampusSystemFacade` and provides:

- **Calendar Sync & Daily Schedules (`src/main/java/com/campus/calendar/`) — Adapter Pattern:** `CalendarFormatAdapter` implemented by `ICalCalendarAdapter` (wrapping `ICalLibrary` for `.ics`) and `CsvCalendarAdapter` (wrapping `CsvScheduleCodec` for `.csv`), wired into `CalendarSyncService`.
- **Utilization & Frequent Cancellations Reports (`src/main/java/com/campus/reports/`) — Decorator Pattern:** `BasicUtilizationReport` dynamically wrapped at runtime by `FrequentCancellationsDecorator`, `PeakHoursDecorator`, `ExecutiveSummaryDecorator`, and `HeaderFooterDecorator`.
- **Unified Composition Root (`src/main/java/com/campus/facade/`) — Facade Pattern (Bonus):** `CampusSystemFacade` integrates Members 1–6 (including Member 5's `WaitlistService`, `NotificationService`, `CheckInService`, and `NoShowService`).
- **Desktop GUI (`src/main/java/com/campus/gui/`):** Run `main.java.com.campus.gui.CampusApp` to launch the 7-tab Swing desktop application with pre-seeded demo data.
- **Documentation & UML (`docs/`):**
  - [Design Patterns Documentation (PDF)](docs/Design_Patterns_Documentation.pdf) — 12-Pattern Matrix (7 core + 5 bonus) & 12 Runnable Scenarios.
  - [UML Class Diagram (PDF)](docs/UML_Class_Diagram.pdf) — 4-page visual UML 2.5 class diagrams covering all 6 modules and all 12 GoF patterns.

