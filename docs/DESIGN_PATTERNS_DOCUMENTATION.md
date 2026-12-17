# Campus Facilities & Equipment Reservation System — Design Patterns Documentation

## 1. System Overview & Module Ownership

| Member | Module | Core Responsibilities | GoF Design Patterns |
|---|---|---|---|
| **Member 1** | `com.campus.accounts` | Login/session, 5 roles (`STUDENT`, `TA`, `FACULTY`, `STAFF`, `ADMIN`), booking limits, training prerequisites (`LAB_SAFETY`) | **Singleton**, **Strategy** |
| **Member 2** | `com.campus.catalog` | Buildings, Floors, Rooms (`StudyRoom`, `Laboratory`, `MeetingSpace`), Equipment; capacity, features, ownership, hours, cascading maintenance | **Composite**, **Factory Method** |
| **Member 3** | `com.campus.reservations` | Search/filter by capacity, accessibility, equipment & schedule; overlap/conflict prevention; book, modify, cancel & per-user undo | **Builder**, **Command** |
| **Member 4** | `com.campus.approvals` | Immediate vs. approval-based bookings; Lab Safety Review -> Admin Approval chain; strict booking lifecycle states & audit trail | **State**, **Chain of Responsibility** |
| **Member 5** | `com.campus.waitlist` | FIFO waitlists per resource & time slot; automatic notifications when slots reopen; check-in & no-show release delegation | **Observer** |
| **Member 6** | `com.campus.calendar`, `com.campus.reports`, `com.campus.facade`, `com.campus.gui` | Daily schedules; iCal (`.ics`) & CSV (`.csv`) import/export; utilization & frequent cancellations reports; unified facade; Swing GUI; UML & docs | **Adapter**, **Decorator**, **Facade** *(Bonus)* |

### Pattern Coverage Summary
- **Total Distinct GoF Patterns Implemented:** **12** (7 required + **5 Bonus Patterns**).
- **Creational (3):** Singleton, Factory Method, Builder.
- **Structural (4):** Composite, Adapter, Decorator, Facade.
- **Behavioral (5):** Strategy, Command, State, Chain of Responsibility, Observer.
- Every pattern is genuinely integrated into live production workflows (zero cosmetic or unused examples) and verified by automated JUnit 5 tests and interactive GUI scenarios.

---

## 2. Design Patterns Matrix

### Core Required Patterns (7 GoF Patterns — 35 Marks)

| # | Pattern & Category | Design Problem | Participating Classes (Concrete) | Usage Scenario | Benefit / Trade-off |
|---|---|---|---|---|---|
| 1 | **Singleton** *(Creational)* | Multiple modules (GUI, Reservations, Catalog Admin, Approvals) must read and share one authoritative logged-in user session rather than drifting copies. | `SessionManager` (`getInstance()`, private constructor, `login()`, `logout()`, `getCurrentUser()`) | User signs in as `s1` (Student) or `a1` (Admin) on Tab 1; every other tab immediately reads the same active `User` from `SessionManager.getInstance()`. | **Benefit:** Single source of truth for session state across the app.<br>**Trade-off:** Global state requires careful reset/isolation between unit tests. |
| 2 | **Factory Method** *(Creational)* | Creating `StudyRoom`, `Laboratory`, `MeetingSpace`, and `Equipment` directly with scattered `new` calls hard-codes type defaults (e.g., Lab safety training & approval flags, large hall approval thresholds, default operating hours). | **Creator:** `ResourceFactory` (`create()`, abstract `createResource()`)<br>**Concrete Creators:** `StudyRoomFactory`, `LaboratoryFactory`, `MeetingSpaceFactory`, `EquipmentFactory`<br>**Products:** `BookableResource`, `StudyRoom`, `Laboratory`, `MeetingSpace`, `Equipment`<br>**Registry:** `ResourceFactoryRegistry` | Admin opens Tab 2 and creates a `LABORATORY`; `LaboratoryFactory` automatically applies `requiresTraining=true`, `requiresApproval=true`, `LAB_SAFETY`, and `09:00-17:00` hours without client conditionals. | **Benefit:** Encapsulates creation rules and supports adding new asset types via OCP.<br>**Trade-off:** Introduces one creator subclass per resource product type. |
| 3 | **Composite** *(Structural)* | Campus assets form a nested part-whole hierarchy (`Building -> Floor -> Room -> Equipment`). Clients need uniform operations (display tree, capacity rollup, ID lookup, cascading maintenance) on both containers and leaves. | **Component:** `CatalogComponent`<br>**Composite Base:** `AbstractCatalogComposite`<br>**Composites:** `Building`, `Floor`, `Room` (`StudyRoom`, `Laboratory`, `MeetingSpace`)<br>**Leaf:** `Equipment` | Admin schedules a maintenance window on `Engineering Building (B-ENG)` or `Floor 1`; `isUnderMaintenance()` cascades down so every Room and Equipment inside is automatically blocked in search & conflict checks, while `Room.getEquipment()` aggregates child Equipment leaves. | **Benefit:** Uniform recursive traversal, capacity aggregation, and cascading maintenance.<br>**Trade-off:** Parent-child type constraints must be validated at runtime (`validateChild()`). |
| 4 | **Adapter** *(Structural)* | Campus schedules must import/export across external formats (RFC 5545 iCalendar `.ics` and tabular CSV `.csv`) whose libraries expose incompatible APIs (`VEVENT` maps vs. string row matrices). | **Target:** `CalendarFormatAdapter`<br>**Adaptees:** `ICalLibrary`, `CsvScheduleCodec`<br>**Adapters:** `ICalCalendarAdapter`, `CsvCalendarAdapter`<br>**Client:** `CalendarSyncService`, `CalendarPanel` | On Tab 5, user selects `iCalendar (.ics)` or `CSV (.csv)` and exports the daily schedule or imports mock external events; `CalendarSyncService` talks only to `CalendarFormatAdapter`. | **Benefit:** Isolates format parsing/serialization; new formats (e.g., JSON/Google Calendar) plug in without changing client code.<br>**Trade-off:** Adds an adapter layer and translation overhead per external format. |
| 5 | **Strategy** *(Behavioral)* | Each campus role (`STUDENT`, `TA`, `FACULTY`, `STAFF`, `ADMIN`) enforces different max booking hours, max active reservations, and lab training checks. Hard-coding `if/else` on roles violates OCP. | **Strategy:** `BookingPolicy`<br>**Concrete Strategies:** `StudentPolicy`, `TAPolicy`, `FacultyPolicy`, `StaffPolicy`, `AdminPolicy`<br>**Selector:** `PolicyFactory`<br>**Context:** `BookingValidator` | When Student `s1` attempts a 3-hour booking or an untrained Lab booking, `BookingValidator` delegates to `StudentPolicy` and rejects; when Faculty `f1` books 5 hours, `FacultyPolicy` allows it. | **Benefit:** Interchangeable per-role rules without branching chains; easy to tune or add new roles.<br>**Trade-off:** Adds a small class per role policy. |
| 6 | **Command** *(Behavioral)* | Booking, modifying, and cancelling reservations must support auditable command history and safe per-user **Undo** (including conflict re-validation when undoing a cancellation). | **Command:** `ReservationCommand`, `AbstractReservationCommand`<br>**Concrete Commands:** `BookReservationCommand`, `ModifyReservationCommand`, `CancelReservationCommand`<br>**Invoker:** `ReservationInvoker`<br>**Receiver/Context:** `ReservationContext`, `ReservationRepository` | On Tab 3, a user books a room, modifies its slot, or cancels it; each action is pushed onto that user's `ReservationInvoker` undo stack and can be cleanly undone unless another user took the freed slot. | **Benefit:** Decouples GUI actions from execution; enables per-user Undo and command audit history.<br>**Trade-off:** Increases number of classes and requires careful snapshot restoration on undo. |
| 7 | **Observer** *(Behavioral)* | When a reservation is cancelled, rejected, or marked no-show, eligible waiting users must be notified automatically without coupling lifecycle/approval classes to notification delivery channels. | **Subject/Observable:** `NotificationService` (plus `BookingLifecycleContext` -> `LifecycleTransitionListener`)<br>**Observer:** `WaitlistObserver`<br>**Concrete Observers/Bridge:** `WaitlistService` (listens to lifecycle transitions & triggers FIFO notifications), GUI/log observers registered via `addObserver()` | On Tab 7, TA Sara and Dr. Omar wait in FIFO order for `L-101 14:00-16:00`. When Admin cancels or Staff marks No-Show, `WaitlistService` detects the freed slot and `NotificationService` pushes a live `Notification` to the oldest waiting user (`WL-2`, Sara). | **Benefit:** Loose one-to-many coupling between slot releases and multiple notification subscribers.<br>**Trade-off:** Notification ordering and duplicate suppression require care as subscribers grow. |

### Additional GoF Patterns (5 Bonus Patterns)

| # | Pattern & Category | Design Problem | Participating Classes (Concrete) | Usage Scenario | Benefit / Trade-off |
|---|---|---|---|---|---|
| 8 | **Builder** *(Creational — Bonus)* | `Reservation` has required fields (`id`, `userId`, `resourceId`, `slot`) plus optional fields (`purpose`, `notes`, `attendeesCount`, `status`, `maxCapacity`) that all require cross-field validation. A telescoping constructor is error-prone. | **Builder:** `ReservationBuilder`<br>**Product:** `Reservation` (package-private constructor enforcing Builder creation)<br>**Director/Client:** `ReservationService` | `ReservationService.book()` constructs validated `Reservation` instances step-by-step via fluent builder calls, collecting all validation errors before instantiation. | **Benefit:** Readable fluent construction and guaranteed valid, immutable-identity `Reservation` objects.<br>**Trade-off:** Slightly more verbose than a plain constructor for simple objects. |
| 9 | **Decorator** *(Structural — Bonus)* | Utilization reports need optional, combinable analytical sections (Executive KPIs, Frequent Cancellations & No-Shows, Peak Hours Distribution, Institutional Header/Footer). Subclassing every combination causes a class explosion ($2^4 = 16$ subclasses). | **Component:** `UtilizationReport`<br>**Concrete Component:** `BasicUtilizationReport`<br>**Abstract Decorator:** `ReportDecorator`<br>**Concrete Decorators:** `FrequentCancellationsDecorator`, `PeakHoursDecorator`, `ExecutiveSummaryDecorator`, `HeaderFooterDecorator` | On Tab 6, the admin toggles any combination of the 4 Decorator checkboxes and watches the utilization report dynamically wrap/unwrap sections at runtime. | **Benefit:** Flexible runtime feature composition without modifying `BasicUtilizationReport`.<br>**Trade-off:** Wrapping order affects section layout (header must wrap outermost). |
| 10 | **State** *(Behavioral — Bonus)* | A booking responds differently to `approve`, `reject`, `cancel`, `checkIn`, and `markNoShow` depending on its lifecycle stage (`PENDING`, `CONFIRMED`, `CHECKED_IN`, `CANCELLED`, `NO_SHOW`, `REJECTED`). Conditional switches across every method are brittle. | **State:** `BookingState`, `AbstractBookingState`<br>**Concrete States:** `PendingState`, `ConfirmedState`, `CheckedInState`, `CancelledState`, `NoShowState`, `RejectedState`<br>**Context:** `BookingLifecycleContext` | On Tab 4, a `PENDING` booking can be approved/rejected/cancelled but cannot be checked in; once `CHECKED_IN` (terminal), all cancellation or no-show attempts are cleanly refused by `CheckedInState`. | **Benefit:** Localizes transition rules per state, guarantees valid transitions, and maintains a clean audit trail.<br>**Trade-off:** Adds one small class per booking state. |
| 11 | **Chain of Responsibility** *(Behavioral — Bonus)* | Different resources require different approval pipelines: Study Rooms confirm instantly, Large Halls require Admin approval only, and Laboratories require `LAB_SAFETY` training + Lab Safety Review followed by Admin approval. | **Handler:** `ApprovalHandler` (`setSuccessor()`, `forward()`)<br>**Concrete Handlers:** `InstantApprovalHandler`, `LabSafetyReviewHandler`, `AdminApprovalHandler`<br>**Request:** `ApprovalRequest` | When TA Sara books `Chemistry Lab 1 (L-101)`, the request passes `InstantApprovalHandler` -> pauses at `LabSafetyReviewHandler` (`AWAITING_SAFETY_REVIEW`) -> once Faculty approves safety, forwards to `AdminApprovalHandler` (`AWAITING_ADMIN_APPROVAL`) -> confirms on Admin approval. | **Benefit:** Decouples booking submission from multi-step approval policies; new stages insert cleanly via `setSuccessor()`.<br>**Trade-off:** Request routing must be carefully ordered so stages cannot be bypassed. |
| 12 | **Facade** *(Structural — Bonus)* | The Swing GUI and demos interact with 6 distinct subsystems (Accounts, Catalog, Reservations, Approvals, Waitlist/Notifications, Calendar/Reports). Wiring them directly inside UI panels creates tight coupling and the **Blob AntiPattern** (`Lecture 10`). | **Facade:** `CampusSystemFacade`<br>**Subsystems:** `SessionManager`, `ResourceCatalogService`, `ReservationService`, `ApprovalWorkflowService`, `WaitlistService`, `NotificationService`, `CheckInService`, `NoShowService`, `CalendarSyncService`, `ReportGeneratorService` | `CampusApp` instantiates `CampusSystemFacade.createWithDemoData()`; all 7 Swing GUI tabs call clean, high-level facade methods without knowing internal wiring. | **Benefit:** Simplifies GUI integration, centralizes composition root, and avoids the Blob AntiPattern.<br>**Trade-off:** Facade must stay thin and delegate business logic rather than duplicating it. |

---

## 3. Runnable Scenarios (Live Verification of All 12 Patterns)

### A. Interactive Desktop Application (`CampusApp`)
Run `main.java.com.campus.gui.CampusApp` (pre-loaded with realistic multi-building campus data, 5 user accounts, active/pending/cancelled/no-show bookings, FIFO waitlist entries, and an Observer notification):

1. **Singleton & Strategy (Tab 1 — Accounts & Roles):**
   - Switch between `s1 (Student)`, `f1 (Faculty)`, and `a1 (Admin)` using the top-right `Quick Role` menu or Tab 1 buttons. Observe the active `BookingPolicy` strategy (`StudentPolicy`: 2h/2 active vs. `FacultyPolicy`: 8h/10 active vs. `AdminPolicy`: unlimited).
2. **Composite & Factory Method (Tab 2 — Resource Catalog):**
   - Expand `Engineering Building -> Engineering Ground Floor -> Study Room A -> Epson 4K Projector` in the tree.
   - Switch to `Student` and try `+ Resource (Factory)` -> rejected (Admin-only). Switch to `Admin`, create a `LABORATORY` -> `LaboratoryFactory` sets `training=true, approval=true` automatically.
   - Select `Engineering Building (B-ENG)` and click `Schedule Maintenance` -> maintenance cascades to every floor and room inside.
3. **Builder & Command + Undo (Tab 3 — Search & Book):**
   - Filter by `Equipment: Projector`, `Accessible Only`, pick a time slot, and click `Search`.
   - Select `Study Room B`, enter purpose/attendees, click `Book Selected Resource` (validated by `ReservationBuilder`, executed by `BookReservationCommand`).
   - Click `Modify Slot`, then click `Cancel Booking`, then click `Undo Last Command` — watch the `Undo Command Stack` panel revert actions cleanly.
4. **Chain of Responsibility & State (Tab 4 — Approvals & Lifecycle):**
   - Inspect the pending queue: `L-101` (TA Sara) is in `AWAITING_SAFETY_REVIEW`, while `M-201` (Dr. Omar) bypassed Lab Safety and is in `AWAITING_ADMIN_APPROVAL`.
   - As `Admin`, try `Admin Final Approve` on `L-101` first -> blocked until Safety Review passes.
   - Switch to `f1 (Faculty - Dr. Omar)` and click `Approve Safety Review` -> advances automatically to `AWAITING_ADMIN_APPROVAL`.
   - Switch to `a1 (Admin)` and click `Admin Final Approve` -> state transitions `PENDING -> CONFIRMED` with full entries in the `State Audit Trail`.
   - Select a `CHECKED_IN` reservation and click `Cancel` -> refused by `CheckedInState`.
5. **Observer + FIFO Waitlist + Check-In/No-Show (Tab 7 — Waitlists & Notifications):**
   - Observe `WL-1` (`NOTIFIED` for TA Sara after Dr. Omar's seeded No-Show) and the FIFO queue on `L-101 14:00-16:00` (`#1 Sara`, `#2 Dr. Omar`).
   - Click `Claim & Book Notified Slot` on `WL-1` as TA Sara (or Admin) -> books through Member 3 + 4 and updates `WL-1` to `BOOKED`.
   - Select Admin's `CONFIRMED` booking on `L-101 14:00-16:00` and click `Mark No-Show & Notify Waitlist` -> `WaitlistService` + `NotificationService` immediately notify `#1` (Sara) in the Observer Notifications Inbox!
6. **Adapter (Tab 5 — Calendar & Sync):**
   - Switch `Format Adapter` between `iCalendar (.ics)` and `CSV Spreadsheet (.csv)` and click `Export Preview` or `Save File`.
   - Click `Load Mock Sample` then `Import Payload` -> imported external events immediately appear sorted in the Daily Schedule table tagged `IMPORTED`.
7. **Decorator & Facade (Tab 6 — Utilization Reports):**
   - Toggle the 4 Decorator checkboxes (`Header & Footer`, `Executive Summary`, `Frequent Cancellations`, `Peak Hours`) in any combination and observe the report dynamically add/remove sections (including `[FLAGGED - FREQUENT]` on repeat cancellers and No-Show separation), or click `Export Report (.txt)`.

### B. Console Demo Entry Points (Direct Runnable Main Classes)
| Demo Class | Patterns Demonstrated |
|---|---|
| `main.java.com.campus.accounts.Main` | Singleton (`SessionManager`), Strategy (`BookingPolicy`) |
| `main.java.com.campus.catalog.demo.CatalogDemo` | Composite (`Building -> Floor -> Room -> Equipment`), Factory Method (`ResourceFactory`), live integration with Members 1 & 3 |
| `main.java.com.campus.reservations.demo.ReservationDemo` | Builder (`ReservationBuilder`), Command (`Book/Modify/Cancel` + Undo), ConflictChecker, Search |
| `main.java.com.campus.approvals.demo.ApprovalDemo` | Chain of Responsibility (`Instant -> LabSafety -> Admin`), State (6 lifecycle states + audit trail) |
| `main.java.com.campus.calendar.demo.CalendarReportsDemo` | Adapter (`iCal` & `CSV`), Decorator (4 report decorators), Facade (`CampusSystemFacade`) |
| `main.java.com.campus.gui.CampusApp` | Full interactive Desktop GUI integrating all 6 modules and all 12 GoF patterns |

### C. Automated JUnit 5 Test Suites
- **Member 2:** `CompositeHierarchyTest`, `ResourceFactoryMethodTest`, `ResourceCatalogServiceTest`, `CatalogReservationIntegrationTest`
- **Member 3:** `TimeSlotTest`, `ReservationBuilderTest`, `ConflictCheckerTest`, `ResourceSearchServiceTest`, `BookReservationCommandTest`, `ModifyReservationCommandTest`, `CancelReservationCommandTest`, `ReservationInvokerTest`, `ReservationServiceIntegrationTest`
- **Member 4:** `BookingStateLifecycleTest`, `ApprovalChainTest`, `ApprovalWorkflowIntegrationTest`
- **Member 5:** `WaitlistEntryTest`, `WaitlistRepositoryTest`, `WaitlistServiceTest`, `NotificationServiceTest`, `WaitlistIntegrationTest`
- **Member 6:** `CalendarAdapterTest`, `UtilizationReportDecoratorTest`, `CampusFacadeIntegrationTest`
