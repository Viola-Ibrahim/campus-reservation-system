# UML Class Diagrams — Campus Facilities & Equipment Reservation System

This document provides readable UML Class Diagrams showing the system architecture, inter-module relationships, and every concrete participating class for all **12 GoF Design Patterns** (7 core + 5 bonus).

> **Note:** A PlantUML source version is also available at [`uml_class_diagram.puml`](uml_class_diagram.puml) for direct PNG/SVG export.

---

## 1. High-Level Architecture & Facade Pattern

```mermaid
classDiagram
    direction TB

    class CampusApp {
        +main(String[] args)
    }
    class MainFrame {
        -CampusSystemFacade facade
        +refreshAll()
    }
    class CampusSystemFacade {
        <<Facade>>
        -SessionManager sessionManager
        -ResourceCatalogService catalogService
        -ReservationService reservationService
        -ApprovalWorkflowService approvalService
        -WaitlistService waitlistService
        -NotificationService notificationService
        -CheckInService checkInService
        -NoShowService noShowService
        -CalendarSyncService calendarService
        -ReportGeneratorService reportService
        +login(id, password) boolean
        +createReservation(...) ApprovalDecision
        +approveSafetyReview(id, note) ApprovalDecision
        +approveFinal(id, note) ApprovalDecision
        +joinWaitlist(resourceId, slot) WaitlistEntry
        +exportDailySchedule(format, date, inactive) String
        +generateUtilizationReport(from, to, opts) UtilizationReport
    }

    CampusApp --> MainFrame : launches
    MainFrame --> CampusSystemFacade : delegates all UI actions
    CampusSystemFacade --> SessionManager : Member 1
    CampusSystemFacade --> ResourceCatalogService : Member 2
    CampusSystemFacade --> ReservationService : Member 3
    CampusSystemFacade --> ApprovalWorkflowService : Member 4
    CampusSystemFacade --> WaitlistService : Member 5
    CampusSystemFacade --> NotificationService : Member 5
    CampusSystemFacade --> CalendarSyncService : Member 6
    CampusSystemFacade --> ReportGeneratorService : Member 6
```

---

## 2. Member 1 — Accounts & Policies (Singleton + Strategy)

```mermaid
classDiagram
    class SessionManager {
        <<Singleton>>
        -SessionManager instance$
        -Map~String, User~ users
        -User currentUser
        -SessionManager()
        +getInstance()$ SessionManager
        +login(id, password) boolean
        +logout() void
        +getCurrentUser() User
        +isLoggedIn() boolean
    }
    class User {
        -String id
        -String name
        -Role role
        -Set~String~ trainings
        +addTraining(training) void
        +hasTraining(training) boolean
    }
    class Role {
        <<enumeration>>
        STUDENT
        TA
        FACULTY
        STAFF
        ADMIN
    }
    class BookingPolicy {
        <<interface - Strategy>>
        +maxHoursPerBooking() int
        +maxActiveBookings() int
        +checkEligibility(user, requiresLabTraining, hours) String
    }
    class StudentPolicy
    class TAPolicy
    class FacultyPolicy
    class StaffPolicy
    class AdminPolicy
    class PolicyFactory {
        +forRole(role)$ BookingPolicy
    }

    SessionManager "1" o-- "*" User : manages
    User --> Role
    BookingPolicy <|.. StudentPolicy
    BookingPolicy <|.. TAPolicy
    BookingPolicy <|.. FacultyPolicy
    BookingPolicy <|.. StaffPolicy
    BookingPolicy <|.. AdminPolicy
    PolicyFactory ..> BookingPolicy : selects by Role
```

---

## 3. Member 2 — Resource Catalog (Composite + Factory Method)

```mermaid
classDiagram
    class CatalogComponent {
        <<interface - Component>>
        +getId() String
        +getName() String
        +getOwnership() String
        +getTotalCapacity() int
        +isUnderMaintenance(slot) boolean
        +findById(id) Optional~CatalogComponent~
        +getAllBookableResources() List~BookableResource~
        +display(indent) String
    }
    class ResourceView {
        <<interface - Member 3 Seam>>
        +getCapacity() int
        +getEquipment() Set~String~
        +requiresTraining() boolean
        +requiresApproval() boolean
    }
    class BookableResource {
        <<interface>>
        +getResourceType() ResourceType
        +isStandaloneBookable() boolean
    }
    class AbstractCatalogComponent {
        <<abstract>>
        -CatalogComponent parent
        -List~TimeSlot~ maintenanceWindows
        +isUnderMaintenance(slot) boolean
    }
    class AbstractCatalogComposite {
        <<abstract - Composite>>
        -List~CatalogComponent~ children
        +addChild(child) void
        +removeChild(id) boolean
        +getChildren() List~CatalogComponent~
    }
    class Building
    class Floor
    class Room {
        <<abstract>>
        +getEquipment() Set~String~
    }
    class StudyRoom
    class Laboratory {
        -String safetyLevel
        -String requiredTrainingName
    }
    class MeetingSpace
    class Equipment {
        <<Leaf>>
        -String category
        -String serialNumber
        -EquipmentCondition condition
        -boolean standaloneBookable
    }

    class ResourceFactory {
        <<abstract - Creator>>
        +create(spec) BookableResource
        #createResource(spec)* BookableResource
    }
    class StudyRoomFactory
    class LaboratoryFactory
    class MeetingSpaceFactory
    class EquipmentFactory
    class ResourceFactoryRegistry {
        +getFactory(type) ResourceFactory
        +create(type, spec) BookableResource
    }
    class ResourceCatalogService {
        +addBuilding(actor, building) CatalogOperationResult
        +createAndAddResource(actor, parentId, type, spec) CatalogOperationResult
        +editComponent(actor, id, update) CatalogOperationResult
        +findAll() Collection~ResourceView~
    }

    CatalogComponent <|.. AbstractCatalogComponent
    CatalogComponent <|-- BookableResource
    ResourceView <|-- BookableResource
    AbstractCatalogComponent <|-- AbstractCatalogComposite
    AbstractCatalogComponent <|-- Equipment
    BookableResource <|.. Equipment
    AbstractCatalogComposite o-- "*" CatalogComponent : children
    AbstractCatalogComposite <|-- Building
    AbstractCatalogComposite <|-- Floor
    AbstractCatalogComposite <|-- Room
    BookableResource <|.. Room
    Room <|-- StudyRoom
    Room <|-- Laboratory
    Room <|-- MeetingSpace

    ResourceFactory <|-- StudyRoomFactory
    ResourceFactory <|-- LaboratoryFactory
    ResourceFactory <|-- MeetingSpaceFactory
    ResourceFactory <|-- EquipmentFactory
    StudyRoomFactory ..> StudyRoom : creates
    LaboratoryFactory ..> Laboratory : creates
    MeetingSpaceFactory ..> MeetingSpace : creates
    EquipmentFactory ..> Equipment : creates
    ResourceFactoryRegistry o-- "*" ResourceFactory
    ResourceCatalogService --> ResourceFactoryRegistry
    ResourceCatalogService o-- "*" Building
```

---

## 4. Member 3 — Search & Reservations (Builder + Command)

```mermaid
classDiagram
    class Reservation {
        -String id
        -String userId
        -String resourceId
        -TimeSlot slot
        -ReservationStatus status
        +reschedule(newSlot) void
        +changeStatus(status) void
        +copy() Reservation
    }
    class ReservationBuilder {
        <<Builder>>
        +purpose(purpose) ReservationBuilder
        +notes(notes) ReservationBuilder
        +attendeesCount(count) ReservationBuilder
        +maxCapacity(cap) ReservationBuilder
        +status(status) ReservationBuilder
        +build() Reservation
    }
    class ReservationCommand {
        <<interface - Command>>
        +execute() OperationResult
        +undo() OperationResult
        +getDescription() String
    }
    class AbstractReservationCommand {
        <<abstract>>
        #ReservationContext ctx
        #User actor
    }
    class BookReservationCommand
    class ModifyReservationCommand
    class CancelReservationCommand
    class ReservationInvoker {
        <<Invoker>>
        -Deque~ReservationCommand~ history
        +execute(cmd) OperationResult
        +undoLast() OperationResult
        +describeHistory() List~String~
    }
    class ReservationService {
        -ResourceSearchService searchService
        -ReservationRepository repository
        +search(criteria) List~ResourceView~
        +book(...) OperationResult
        +modify(...) OperationResult
        +cancel(...) OperationResult
        +undo(actor) OperationResult
    }
    class BookingValidator
    class ConflictChecker

    ReservationBuilder ..> Reservation : builds
    ReservationCommand <|.. AbstractReservationCommand
    AbstractReservationCommand <|-- BookReservationCommand
    AbstractReservationCommand <|-- ModifyReservationCommand
    AbstractReservationCommand <|-- CancelReservationCommand
    ReservationInvoker o-- "*" ReservationCommand : undo stack
    ReservationService --> ReservationInvoker
    ReservationService --> ReservationBuilder
    ReservationService --> BookingValidator
    BookingValidator --> ConflictChecker
```

---

## 5. Member 4 — Approvals & Lifecycles (Chain of Responsibility + State)

```mermaid
classDiagram
    class ApprovalHandler {
        <<abstract - Handler>>
        -ApprovalHandler successor
        +setSuccessor(next) ApprovalHandler
        +handle(request, lifecycle)* ApprovalDecision
        #forward(request, lifecycle) ApprovalDecision
    }
    class InstantApprovalHandler
    class LabSafetyReviewHandler
    class AdminApprovalHandler
    class ApprovalRequest {
        -String reservationId
        -ApprovalStage stage
        -boolean safetyApproved
        -boolean adminApproved
    }

    class BookingState {
        <<interface - State>>
        +getStatus() LifecycleStatus
        +approve(ctx, actor, note) TransitionResult
        +reject(ctx, actor, reason) TransitionResult
        +cancel(ctx, actor, reason) TransitionResult
        +checkIn(ctx, actor) TransitionResult
        +markNoShow(ctx, actor, reason) TransitionResult
    }
    class AbstractBookingState {
        <<abstract>>
    }
    class PendingState
    class ConfirmedState
    class CheckedInState
    class CancelledState
    class NoShowState
    class RejectedState
    class BookingLifecycleContext {
        <<Context>>
        -Reservation reservation
        -BookingState currentState
        -List~LifecycleEvent~ history
        +approve(actor, note) TransitionResult
        +reject(actor, reason) TransitionResult
        +cancel(actor, reason) TransitionResult
        +checkIn(actor) TransitionResult
        +markNoShow(actor, reason) TransitionResult
        ~transitionTo(nextState, actor, action, note) TransitionResult
    }
    class ApprovalWorkflowService {
        -ApprovalHandler approvalChain
        +bookAndSubmit(...) ApprovalDecision
        +approveSafetyReview(id, reviewer, note) ApprovalDecision
        +approveFinal(id, admin, note) ApprovalDecision
        +rejectRequest(id, reviewer, reason) ApprovalDecision
    }

    ApprovalHandler --> ApprovalHandler : successor
    ApprovalHandler <|-- InstantApprovalHandler
    ApprovalHandler <|-- LabSafetyReviewHandler
    ApprovalHandler <|-- AdminApprovalHandler
    ApprovalHandler ..> ApprovalRequest
    ApprovalHandler ..> BookingLifecycleContext

    BookingState <|.. AbstractBookingState
    AbstractBookingState <|-- PendingState
    AbstractBookingState <|-- ConfirmedState
    AbstractBookingState <|-- CheckedInState
    AbstractBookingState <|-- CancelledState
    AbstractBookingState <|-- NoShowState
    AbstractBookingState <|-- RejectedState
    BookingLifecycleContext o-- "1" BookingState : currentState
    ApprovalWorkflowService --> ApprovalHandler
    ApprovalWorkflowService o-- "*" BookingLifecycleContext
```

---

## 6. Member 5 — Waitlists, Check-In & Notifications (Observer)

```mermaid
classDiagram
    class LifecycleTransitionListener {
        <<interface - Member 4 Seam>>
        +onTransition(reservation, event) void
    }
    class WaitlistObserver {
        <<interface - Observer>>
        +update(notification) void
    }
    class Notification {
        -String userId
        -String message
        -LocalDateTime sentAt
    }
    class NotificationService {
        <<Subject / Observable>>
        -List~WaitlistObserver~ observers
        +addObserver(observer) void
        +removeObserver(observer) void
        +send(userId, message) void
    }
    class WaitlistService {
        -WaitlistRepository waitlist
        -NotificationService notifications
        +connectTo(approvals) void
        +join(userId, resourceId, slot) WaitlistEntry
        +positionOf(entryId) int
        +markBooked(entryId) boolean
        +onTransition(reservation, event) void
    }
    class WaitlistRepository {
        <<interface>>
        +add(entry) void
        +findWaiting(resourceId, slot) List~WaitlistEntry~
    }
    class InMemoryWaitlistRepository
    class WaitlistEntry {
        -String id
        -String userId
        -String resourceId
        -TimeSlot slot
        -Status status
    }
    class CheckInService {
        +checkIn(reservationId, user) TransitionResult
    }
    class NoShowService {
        +markNoShow(reservationId, user, reason) TransitionResult
    }

    LifecycleTransitionListener <|.. WaitlistService
    NotificationService o-- "*" WaitlistObserver : notifies
    NotificationService ..> Notification : publishes
    WaitlistService --> NotificationService : triggers send()
    WaitlistService --> WaitlistRepository
    WaitlistRepository <|.. InMemoryWaitlistRepository
    InMemoryWaitlistRepository o-- "*" WaitlistEntry
```

---

## 7. Member 6 — Calendar Sync (Adapter) & Utilization Reports (Decorator)

```mermaid
classDiagram
    class CalendarFormatAdapter {
        <<interface - Target>>
        +getFormatKey() String
        +exportEvents(events) String
        +importEvents(rawContent) List~CalendarEvent~
    }
    class ICalCalendarAdapter {
        <<Adapter>>
        -ICalLibrary adaptee
    }
    class CsvCalendarAdapter {
        <<Adapter>>
        -CsvScheduleCodec adaptee
    }
    class ICalLibrary {
        <<Adaptee>>
        +serializeVCalendar(vEvents) String
        +parseVCalendar(icsPayload) List~Map~
    }
    class CsvScheduleCodec {
        <<Adaptee>>
        +encodeTable(headers, rows) String
        +decodeTable(csvText) List~String[]~
    }
    class CalendarSyncService {
        <<Client>>
        +getDailySchedule(date, includeInactive) DailySchedule
        +exportDailySchedule(format, date, inactive) String
        +importMockEvents(format, rawContent) List~CalendarEvent~
    }

    CalendarFormatAdapter <|.. ICalCalendarAdapter
    CalendarFormatAdapter <|.. CsvCalendarAdapter
    ICalCalendarAdapter --> ICalLibrary : wraps
    CsvCalendarAdapter --> CsvScheduleCodec : wraps
    CalendarSyncService --> CalendarFormatAdapter

    class UtilizationReport {
        <<interface - Component>>
        +getTitle() String
        +getMetrics() List~ResourceUtilizationMetric~
        +generate() String
    }
    class BasicUtilizationReport {
        <<ConcreteComponent>>
        -ReportContext context
        +generate() String
    }
    class ReportDecorator {
        <<abstract - Decorator>>
        #UtilizationReport wrappedReport
        +generate() String
    }
    class FrequentCancellationsDecorator
    class PeakHoursDecorator
    class ExecutiveSummaryDecorator
    class HeaderFooterDecorator
    class ReportGeneratorService {
        +buildReport(from, to, by, options) UtilizationReport
    }

    UtilizationReport <|.. BasicUtilizationReport
    UtilizationReport <|.. ReportDecorator
    ReportDecorator o-- "1" UtilizationReport : wraps
    ReportDecorator <|-- FrequentCancellationsDecorator
    ReportDecorator <|-- PeakHoursDecorator
    ReportDecorator <|-- ExecutiveSummaryDecorator
    ReportDecorator <|-- HeaderFooterDecorator
    ReportGeneratorService ..> UtilizationReport : composes dynamically
```
