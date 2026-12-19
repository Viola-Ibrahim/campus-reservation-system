package main.java.com.campus.facade;

import main.java.com.campus.accounts.Role;
import main.java.com.campus.accounts.SessionManager;
import main.java.com.campus.accounts.User;
import main.java.com.campus.accounts.policy.BookingPolicy;
import main.java.com.campus.accounts.policy.PolicyFactory;
import main.java.com.campus.approvals.model.ApprovalDecision;
import main.java.com.campus.approvals.model.ApprovalRequest;
import main.java.com.campus.approvals.model.ApprovalStage;
import main.java.com.campus.approvals.model.LifecycleEvent;
import main.java.com.campus.approvals.model.LifecycleStatus;
import main.java.com.campus.approvals.model.TransitionResult;
import main.java.com.campus.approvals.service.ApprovalInitialStatusResolver;
import main.java.com.campus.approvals.service.ApprovalWorkflowService;
import main.java.com.campus.calendar.adapter.CalendarFormatAdapter;
import main.java.com.campus.calendar.model.CalendarEvent;
import main.java.com.campus.calendar.model.DailySchedule;
import main.java.com.campus.calendar.service.CalendarSyncService;
import main.java.com.campus.catalog.composite.BookableResource;
import main.java.com.campus.catalog.composite.Building;
import main.java.com.campus.catalog.composite.CatalogComponent;
import main.java.com.campus.catalog.composite.Floor;
import main.java.com.campus.catalog.factory.ResourceSpec;
import main.java.com.campus.catalog.model.CatalogOperationResult;
import main.java.com.campus.catalog.model.ResourceType;
import main.java.com.campus.catalog.model.ResourceUpdate;
import main.java.com.campus.catalog.service.CampusCatalogSeeder;
import main.java.com.campus.catalog.service.ResourceCatalogService;
import main.java.com.campus.reports.decorator.UtilizationReport;
import main.java.com.campus.reports.model.ReportOptions;
import main.java.com.campus.reports.service.ReportGeneratorService;
import main.java.com.campus.reservations.command.ReservationChanges;
import main.java.com.campus.reservations.integration.ResourceView;
import main.java.com.campus.reservations.model.OperationResult;
import main.java.com.campus.reservations.model.Reservation;
import main.java.com.campus.reservations.model.TimeSlot;
import main.java.com.campus.reservations.repository.InMemoryReservationRepository;
import main.java.com.campus.reservations.repository.ReservationRepository;
import main.java.com.campus.reservations.service.ReservationService;
import main.java.com.campus.reservations.service.SearchCriteria;
import main.java.com.campus.reservations.service.SequentialIdGenerator;
import main.java.com.campus.waitlist.model.Notification;
import main.java.com.campus.waitlist.model.WaitlistEntry;
import main.java.com.campus.waitlist.observer.WaitlistObserver;
import main.java.com.campus.waitlist.repository.InMemoryWaitlistRepository;
import main.java.com.campus.waitlist.service.CheckInService;
import main.java.com.campus.waitlist.service.NoShowService;
import main.java.com.campus.waitlist.service.NotificationService;
import main.java.com.campus.waitlist.service.WaitlistRules;
import main.java.com.campus.waitlist.service.WaitlistService;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * FACADE pattern (Lecture 6 & Lab 4).
 * Provides a unified, high-level composition root over all 6 campus subsystems:
 * <ul>
 *   <li>Member 1 - Accounts &amp; Roles ({@link SessionManager}, {@link BookingPolicy})</li>
 *   <li>Member 2 - Resource Catalog ({@link ResourceCatalogService})</li>
 *   <li>Member 3 - Search &amp; Reservations ({@link ReservationService})</li>
 *   <li>Member 4 - Approvals &amp; Lifecycles ({@link ApprovalWorkflowService})</li>
 *   <li>Member 5 - Waitlists, Check-In &amp; Notifications ({@link WaitlistService}, {@link NotificationService},
 *       {@link CheckInService}, {@link NoShowService})</li>
 *   <li>Member 6 - Calendar Sync ({@link CalendarSyncService}) &amp; Reports ({@link ReportGeneratorService})</li>
 * </ul>
 * Keeps the Swing GUI decoupled from subsystem wiring and prevents the Blob AntiPattern.
 */
public class CampusSystemFacade {

    private final SessionManager sessionManager;
    private final ResourceCatalogService catalogService;
    private final ReservationRepository reservationRepository;
    private final ReservationService reservationService;
    private final ApprovalWorkflowService approvalService;
    private final NotificationService notificationService;
    private final InMemoryWaitlistRepository waitlistRepository;
    private final WaitlistService waitlistService;
    private final CheckInService checkInService;
    private final NoShowService noShowService;
    private final CalendarSyncService calendarService;
    private final ReportGeneratorService reportService;
    private final Clock clock;
    private final LocalDate defaultDemoDate;

    private final Map<String, User> knownUsers = new LinkedHashMap<>();
    private final List<String> slotReleaseFeed = new CopyOnWriteArrayList<>();
    private final List<Notification> notificationLog = new CopyOnWriteArrayList<>();

    public CampusSystemFacade(Clock clock, boolean seedDemoData) {
        this.clock = Objects.requireNonNull(clock, "clock");
        this.defaultDemoDate = LocalDate.now(clock).plusDays(1);
        this.sessionManager = SessionManager.getInstance();
        this.catalogService = new ResourceCatalogService();
        this.reservationRepository = new InMemoryReservationRepository();
        this.reservationService = new ReservationService(
                catalogService,
                reservationRepository,
                clock,
                PolicyFactory::forRole,
                new ApprovalInitialStatusResolver(),
                new SequentialIdGenerator());
        this.approvalService = new ApprovalWorkflowService(reservationRepository, catalogService, clock);

        // Member 5 wiring (exact composition root setup: shared ApprovalWorkflowService + Observer)
        this.notificationService = new NotificationService(clock);
        this.waitlistRepository = new InMemoryWaitlistRepository();
        this.waitlistService = new WaitlistService(waitlistRepository, notificationService, clock, buildWaitlistRules());
        this.checkInService = new CheckInService(approvalService);
        this.noShowService = new NoShowService(approvalService, clock);
        this.waitlistService.connectTo(approvalService);
        this.notificationService.addObserver(n -> notificationLog.add(0, n));

        // Member 6 wiring
        this.calendarService = new CalendarSyncService(reservationRepository, catalogService);
        this.reportService = new ReportGeneratorService(
                catalogService, reservationRepository, approvalService, this::resolveUserDisplay, clock);

        loadKnownSessionUsers();
        wireLifecycleFeedListener();

        if (seedDemoData) {
            seedCampusDemoData();
        }
    }

    public static CampusSystemFacade createWithDemoData() {
        return new CampusSystemFacade(Clock.systemDefaultZone(), true);
    }

    public static CampusSystemFacade createWithDemoData(Clock fixedClock) {
        return new CampusSystemFacade(fixedClock, true);
    }

    private void loadKnownSessionUsers() {
        String[][] creds = {
                {"s1", "1234"},
                {"t1", "1234"},
                {"f1", "1234"},
                {"st1", "1234"},
                {"a1", "admin"}
        };
        User previouslyLoggedIn = sessionManager.getCurrentUser();
        for (String[] pair : creds) {
            if (sessionManager.login(pair[0], pair[1])) {
                User u = sessionManager.getCurrentUser();
                knownUsers.put(u.getId(), u);
            }
        }
        if (previouslyLoggedIn != null) {
            sessionManager.login(previouslyLoggedIn.getId(),
                    previouslyLoggedIn.getRole() == Role.ADMIN ? "admin" : "1234");
        } else {
            sessionManager.logout();
        }
    }

    private void wireLifecycleFeedListener() {
        approvalService.addTransitionListener((reservation, event) -> {
            LifecycleStatus to = event.getToStatus();
            if (!to.occupiesSlot()) {
                recordSlotRelease(reservation, to, event.getTimestamp(), event.getNote());
            }
        });
    }

    private void recordSlotRelease(Reservation reservation, LifecycleStatus status, LocalDateTime at, String note) {
        String resName = catalogService.findById(reservation.getResourceId())
                .map(ResourceView::getName)
                .orElse(reservation.getResourceId());
        String entry = String.format("[%s] Slot released on %s (%s) - %s (%s)",
                at.toLocalTime().withNano(0),
                resName,
                reservation.getSlot().getStart().toLocalTime() + "-" + reservation.getSlot().getEnd().toLocalTime(),
                status,
                note);
        slotReleaseFeed.add(0, entry);
    }

    private void seedCampusDemoData() {
        User admin = knownUsers.get("a1");
        User student = knownUsers.get("s1");
        User ta = knownUsers.get("t1");
        User faculty = knownUsers.get("f1");
        User staff = knownUsers.get("st1");

        // Give TA Sara LAB_SAFETY so demo shows both untrained student rejection & trained TA lab flow
        if (ta != null) {
            ta.addTraining("LAB_SAFETY");
        }

        // 1. Seed Member 2's full Composite + Factory Method campus hierarchy
        CampusCatalogSeeder.seedInto(catalogService, admin);

        // 2. Seed realistic Member 3 + Member 4 + Member 5 scenarios for tomorrow (always valid future slots)
        LocalDate d = defaultDemoDate;
        TimeSlot s09_11 = new TimeSlot(d.atTime(9, 0), d.atTime(11, 0));
        TimeSlot s10_12 = new TimeSlot(d.atTime(10, 0), d.atTime(12, 0));
        TimeSlot s11_12 = new TimeSlot(d.atTime(11, 0), d.atTime(12, 0));
        TimeSlot s13_14 = new TimeSlot(d.atTime(13, 0), d.atTime(14, 0));
        TimeSlot s13_15 = new TimeSlot(d.atTime(13, 0), d.atTime(15, 0));
        TimeSlot s14_16 = new TimeSlot(d.atTime(14, 0), d.atTime(16, 0));

        // Study Room A booked by Student -> Instant CONFIRMED -> Checked In (via Member 5 CheckInService)
        ApprovalDecision r1 = approvalService.bookAndSubmit(
                reservationService, student, "R-101", s09_11, "Algorithms study group", "Need HDMI", 5);
        if (r1.getRequest() != null) {
            checkInService.checkIn(r1.getRequest().getReservationId(), student);
        }

        // Student cancels 2 bookings (Study Room B + Portable Projector) -> populates Frequent Cancellations report
        ApprovalDecision r2 = approvalService.bookAndSubmit(
                reservationService, student, "R-102", s11_12, "Quick review", "", 3);
        if (r2.getRequest() != null) {
            approvalService.cancel(r2.getRequest().getReservationId(), student, "Moved to library");
        }
        ApprovalDecision r3 = approvalService.bookAndSubmit(
                reservationService, student, "EQ-SH-01", s13_14, "Club slides", "", 1);
        if (r3.getRequest() != null) {
            approvalService.cancel(r3.getRequest().getReservationId(), student, "Talk rescheduled");
        }

        // Trained TA requests Chemistry Lab -> stays in AWAITING_SAFETY_REVIEW for live Approvals demo
        approvalService.bookAndSubmit(
                reservationService, ta, "L-101", s10_12, "Organic titration lab", "20 goggles needed", 16);

        // Faculty requests Seminar Hall (cap 60) -> skips Lab Safety, stays in AWAITING_ADMIN_APPROVAL
        approvalService.bookAndSubmit(
                reservationService, faculty, "M-201", s13_15, "CS Department Seminar", "Guest speaker", 45);

        // Faculty books Study Room A 14-16; TA joins waitlist BEFORE Staff marks NO_SHOW -> live Observer notification!
        ApprovalDecision r6 = approvalService.bookAndSubmit(
                reservationService, faculty, "R-101", s14_16, "Office hours", "", 4);
        waitlistService.join(ta.getId(), "R-101", s14_16);
        if (r6.getRequest() != null) {
            noShowService.markNoShow(r6.getRequest().getReservationId(), staff, "15-min check-in window expired");
        }

        // Admin books Chemistry Lab 14-16 -> Auto-approved CONFIRMED; TA (#1) & Faculty (#2) wait in FIFO queue
        approvalService.bookAndSubmit(
                reservationService, admin, "L-101", s14_16, "Equipment calibration", "Annual check", 2);
        waitlistService.join(ta.getId(), "L-101", s14_16);
        waitlistService.join(faculty.getId(), "L-101", s14_16);

        // Start GUI session logged in as Admin so all capabilities are immediately accessible
        sessionManager.login("a1", "admin");
    }

    // ==================== Member 1: Accounts & Session ====================

    public boolean login(String id, String password) {
        boolean ok = sessionManager.login(id, password);
        if (ok && sessionManager.getCurrentUser() != null) {
            knownUsers.put(sessionManager.getCurrentUser().getId(), sessionManager.getCurrentUser());
        }
        return ok;
    }

    public void logout() { sessionManager.logout(); }

    public User getCurrentUser() { return sessionManager.getCurrentUser(); }

    public boolean isLoggedIn() { return sessionManager.isLoggedIn(); }

    public BookingPolicy getCurrentUserPolicy() {
        User u = getCurrentUser();
        return u == null ? null : PolicyFactory.forRole(u.getRole());
    }

    public List<User> getKnownUsers() {
        return Collections.unmodifiableList(new ArrayList<>(knownUsers.values()));
    }

    public String resolveUserDisplay(String userId) {
        User u = knownUsers.get(userId);
        return u == null ? userId : u.getName() + " (" + u.getId() + ", " + u.getRole() + ")";
    }

    // ==================== Member 2: Resource Catalog ====================

    public List<Building> getBuildings() { return catalogService.getBuildings(); }

    public List<BookableResource> getStandaloneResources() { return catalogService.getStandaloneResources(); }

    public List<ResourceView> getAllBookableResources() { return new ArrayList<>(catalogService.findAll()); }

    public Optional<CatalogComponent> findCatalogComponent(String id) {
        return catalogService.findComponentById(id);
    }

    public CatalogOperationResult addBuilding(Building building) {
        return catalogService.addBuilding(getCurrentUser(), building);
    }

    public CatalogOperationResult addFloor(String buildingId, Floor floor) {
        return catalogService.addFloor(getCurrentUser(), buildingId, floor);
    }

    public CatalogOperationResult createAndAddResource(String parentId, ResourceType type, ResourceSpec spec) {
        return catalogService.createAndAddResource(getCurrentUser(), parentId, type, spec);
    }

    public CatalogOperationResult createAndAddStandaloneResource(ResourceType type, ResourceSpec spec) {
        return catalogService.createAndAddStandaloneResource(getCurrentUser(), type, spec);
    }

    public CatalogOperationResult editCatalogComponent(String componentId, ResourceUpdate update) {
        return catalogService.editComponent(getCurrentUser(), componentId, update);
    }

    public CatalogOperationResult scheduleMaintenance(String componentId, TimeSlot window) {
        return catalogService.addMaintenanceWindow(getCurrentUser(), componentId, window);
    }

    public CatalogOperationResult removeCatalogComponent(String componentId) {
        return catalogService.removeComponent(getCurrentUser(), componentId);
    }

    public String displayCatalogTree() { return catalogService.displayCatalogTree(); }

    // ==================== Member 3 + Member 4: Search, Book, Modify, Cancel, Undo ====================

    public List<ResourceView> searchResources(SearchCriteria criteria) {
        return reservationService.search(criteria);
    }

    /** Creates a reservation via Member 3 (Builder + Command) and submits it to Member 4's Approval Chain. */
    public ApprovalDecision createReservation(String resourceId, TimeSlot slot,
                                              String purpose, String notes, int attendees) {
        return approvalService.bookAndSubmit(
                reservationService, getCurrentUser(), resourceId, slot, purpose, notes, attendees);
    }

    public OperationResult modifyReservation(String reservationId, ReservationChanges changes) {
        return reservationService.modify(getCurrentUser(), reservationId, changes);
    }

    /**
     * Cancels through Member 3's Command (preserving Undo), synchronizes Member 4's State context,
     * and fires Member 5's FIFO waitlist observer so waiting users are notified immediately.
     */
    public OperationResult cancelViaCommand(String reservationId) {
        LifecycleStatus before = getLifecycleStatus(reservationId);
        OperationResult res = reservationService.cancel(getCurrentUser(), reservationId);
        if (res.isSuccess()) {
            approvalService.getLifecycle(reservationId); // syncs State context
            if (before.occupiesSlot()) {
                reservationRepository.findById(reservationId).ifPresent(stored -> {
                    String actorId = getCurrentUser() == null ? "SYSTEM" : getCurrentUser().getId();
                    LifecycleEvent evt = new LifecycleEvent(
                            LocalDateTime.now(clock), before, LifecycleStatus.CANCELLED,
                            actorId, "CANCEL_COMMAND", "Cancelled via booking command");
                    waitlistService.onTransition(stored, evt);
                    recordSlotRelease(stored, LifecycleStatus.CANCELLED, evt.getTimestamp(), evt.getNote());
                });
            }
        }
        return res;
    }

    public OperationResult undoLastReservationAction() {
        OperationResult res = reservationService.undo(getCurrentUser());
        if (res.isSuccess() && res.getReservation() != null) {
            approvalService.getLifecycle(res.getReservation().getId());
        }
        return res;
    }

    public List<String> getCommandHistoryForCurrentUser() {
        return reservationService.history(getCurrentUser());
    }

    public List<Reservation> getAllReservations() {
        return reservationRepository.findAll();
    }

    public List<Reservation> getCurrentUserReservations() {
        User u = getCurrentUser();
        return u == null ? Collections.emptyList() : reservationRepository.findByUser(u.getId());
    }

    // ==================== Member 4: Approvals & Lifecycle ====================

    public List<ApprovalRequest> getPendingApprovals() { return approvalService.getPendingRequests(); }

    public List<ApprovalRequest> getApprovalsByStage(ApprovalStage stage) {
        return approvalService.getRequestsByStage(stage);
    }

    public ApprovalDecision approveSafetyReview(String reservationId, String note) {
        return approvalService.approveSafetyReview(reservationId, getCurrentUser(), note);
    }

    public ApprovalDecision approveFinal(String reservationId, String note) {
        return approvalService.approveFinal(reservationId, getCurrentUser(), note);
    }

    public ApprovalDecision rejectApproval(String reservationId, String reason) {
        return approvalService.rejectRequest(reservationId, getCurrentUser(), reason);
    }

    public TransitionResult cancelViaLifecycle(String reservationId, String reason) {
        return approvalService.cancel(reservationId, getCurrentUser(), reason);
    }

    public TransitionResult checkIn(String reservationId) {
        return checkInService.checkIn(reservationId, getCurrentUser());
    }

    public TransitionResult markNoShow(String reservationId, String reason) {
        return noShowService.markNoShow(reservationId, getCurrentUser(), reason);
    }

    public LifecycleStatus getLifecycleStatus(String reservationId) {
        return approvalService.getLifecycle(reservationId)
                .map(ctx -> ctx.getStatus())
                .orElse(LifecycleStatus.CANCELLED);
    }

    public List<LifecycleEvent> getAuditTrail(String reservationId) {
        return approvalService.getAuditTrail(reservationId);
    }

    // ==================== Member 5: Waitlists, Check-In, No-Show & Observer Notifications ====================

    public WaitlistEntry joinWaitlist(String resourceId, TimeSlot slot) {
        User u = getCurrentUser();
        if (u == null) {
            throw new IllegalStateException("Please sign in before joining a waitlist");
        }
        if (!catalogService.findById(resourceId).isPresent()) {
            throw new IllegalArgumentException("Bookable resource not found: " + resourceId);
        }
        return waitlistService.join(u.getId(), resourceId, slot);
    }

    /**
     * Claims a NOTIFIED waitlist entry by booking through Member 3's {@link ReservationService}
     * (enforcing Member 1 policies & Member 2 catalog rules) + Member 4's approval chain,
     * and marks the waitlist entry BOOKED on success.
     */
    public ApprovalDecision claimNotifiedWaitlistEntry(String entryId, String purpose, String notes, int attendees) {
        User u = getCurrentUser();
        if (u == null) {
            return new ApprovalDecision(ApprovalStage.REJECTED, LifecycleStatus.REJECTED,
                    "WaitlistService", "No user is logged in", null);
        }
        Optional<WaitlistEntry> found = waitlistRepository.findById(entryId);
        if (!found.isPresent()) {
            return new ApprovalDecision(ApprovalStage.REJECTED, LifecycleStatus.REJECTED,
                    "WaitlistService", "Waitlist entry not found: " + entryId, null);
        }
        WaitlistEntry entry = found.get();
        if (entry.getStatus() != WaitlistEntry.Status.NOTIFIED) {
            return new ApprovalDecision(ApprovalStage.REJECTED, LifecycleStatus.REJECTED,
                    "WaitlistService", "Entry " + entryId + " is not in NOTIFIED state (currently " + entry.getStatus() + ")", null);
        }
        if (!u.getId().equals(entry.getUserId()) && u.getRole() != Role.ADMIN) {
            return new ApprovalDecision(ApprovalStage.REJECTED, LifecycleStatus.REJECTED,
                    "WaitlistService", "Only " + resolveUserDisplay(entry.getUserId()) + " (or ADMIN) can claim entry " + entryId, null);
        }

        User targetUser = knownUsers.getOrDefault(entry.getUserId(), u);
        ApprovalDecision decision = approvalService.bookAndSubmit(
                reservationService, targetUser, entry.getResourceId(), entry.getSlot(),
                purpose == null || purpose.trim().isEmpty() ? "Booked from waitlist (" + entryId + ")" : purpose,
                notes == null ? "" : notes,
                attendees);
        if (!decision.isRejected()) {
            waitlistService.markBooked(entryId);
        }
        return decision;
    }

    /** The owner leaves the queue or declines an offer; a declined offer goes to the next person. */
    public boolean leaveWaitlist(String entryId) {
        User u = getCurrentUser();
        if (u == null) return false;
        Optional<WaitlistEntry> found = waitlistRepository.findById(entryId);
        if (!found.isPresent()) return false;
        boolean isOwner = u.getId().equals(found.get().getUserId());
        if (!isOwner && u.getRole() != Role.ADMIN) return false;
        return waitlistService.cancel(entryId, found.get().getUserId());
    }

    /** Expires offers nobody booked within {@code holdTime} and passes them to the next in line. */
    public List<WaitlistEntry> expireStaleWaitlistOffers(Duration holdTime) {
        return waitlistService.expireStaleOffers(holdTime);
    }

    /** Auto-release: CONFIRMED bookings not checked in within {@code grace} of their start become NO_SHOW. */
    public List<TransitionResult> autoReleaseOverdueReservations(Duration grace) {
        return noShowService.autoReleaseOverdue(getCurrentUser(), grace);
    }

    /**
     * Plugs Member 3's availability and Member 1's eligibility rules into the waitlist:
     * join only when the slot is really taken, offer only when it is really free,
     * and skip waiting users who may not book the resource.
     */
    private WaitlistRules buildWaitlistRules() {
        return new WaitlistRules() {
            @Override public Optional<String> checkJoinable(String userId, String resourceId, TimeSlot slot) {
                if (isSlotFree(resourceId, slot)) {
                    return Optional.of("No booking holds this slot, so there is nothing to wait for - "
                            + "book it directly (booking will explain if it is closed or under maintenance)");
                }
                return Optional.empty();
            }

            @Override public boolean isSlotFree(String resourceId, TimeSlot slot) {
                for (Reservation r : reservationRepository.findActiveByResource(resourceId)) {
                    if (r.getSlot().overlaps(slot)) return false;
                }
                return true;
            }

            @Override public Optional<String> ineligibleReason(String userId, String resourceId, TimeSlot slot) {
                User waiting = knownUsers.get(userId);
                Optional<ResourceView> resource = catalogService.findById(resourceId);
                if (waiting == null) return Optional.empty();
                if (!resource.isPresent()) return Optional.of("Resource no longer exists");
                return Optional.ofNullable(PolicyFactory.forRole(waiting.getRole()).checkEligibility(
                        waiting, resource.get().requiresTraining(), slot.getRequestedHours()));
            }
        };
    }

    public List<WaitlistEntry> getAllWaitlistEntries() { return waitlistService.getEntries(); }

    public int getWaitlistPosition(String entryId) { return waitlistService.positionOf(entryId); }

    public List<Notification> getAllNotifications() {
        return Collections.unmodifiableList(new ArrayList<>(notificationLog));
    }

    public List<Notification> getNotificationsForCurrentUser() {
        User u = getCurrentUser();
        if (u == null) return Collections.emptyList();
        List<Notification> out = new ArrayList<>();
        for (Notification n : notificationLog) {
            if (u.getId().equals(n.getUserId())) {
                out.add(n);
            }
        }
        return Collections.unmodifiableList(out);
    }

    public void addWaitlistObserver(WaitlistObserver observer) {
        notificationService.addObserver(observer);
    }

    public List<String> getSlotReleaseFeed() {
        return Collections.unmodifiableList(new ArrayList<>(slotReleaseFeed));
    }

    // ==================== Member 6: Calendar Sync & Reports ====================

    public LocalDate getDefaultDemoDate() { return defaultDemoDate; }

    public List<CalendarFormatAdapter> getCalendarAdapters() {
        return calendarService.getAvailableAdapters();
    }

    public DailySchedule getDailySchedule(LocalDate date, boolean includeInactive) {
        return calendarService.getDailySchedule(date, includeInactive);
    }

    public DailySchedule getDailyScheduleForResource(LocalDate date, String resourceId, boolean includeInactive) {
        return calendarService.getDailyScheduleForResource(date, resourceId, includeInactive);
    }

    public DailySchedule getDailyScheduleForCurrentUser(LocalDate date, boolean includeInactive) {
        User u = getCurrentUser();
        if (u == null) return new DailySchedule(date, "No user logged in", Collections.emptyList());
        return calendarService.getDailyScheduleForUser(date, u.getId(), includeInactive);
    }

    public String exportDailySchedule(String formatKey, LocalDate date, boolean includeInactive) {
        return calendarService.exportDailySchedule(formatKey, date, includeInactive);
    }

    public void exportScheduleToFile(String formatKey, DailySchedule schedule, Path filePath) throws IOException {
        calendarService.exportToFile(formatKey, schedule.getEvents(), filePath);
    }

    public List<CalendarEvent> importMockCalendar(String formatKey, String rawContent) {
        return calendarService.importMockEvents(formatKey, rawContent);
    }

    public List<CalendarEvent> importCalendarFile(String formatKey, Path filePath) throws IOException {
        return calendarService.importFromFile(formatKey, filePath);
    }

    public void clearImportedCalendarEvents() { calendarService.clearImportedEvents(); }

    public UtilizationReport generateUtilizationReport(LocalDate fromDate, LocalDate toDate, ReportOptions options) {
        User u = getCurrentUser();
        String by = u == null ? "Guest" : u.getName() + " (" + u.getRole() + ")";
        return reportService.buildReport(fromDate, toDate, by, options);
    }

    public void exportReportToFile(UtilizationReport report, Path filePath) throws IOException {
        reportService.exportReportToFile(report, filePath);
    }

    // Direct subsystem accessors for tests and advanced integrations
    public ResourceCatalogService getCatalogService() { return catalogService; }
    public ReservationService getReservationService() { return reservationService; }
    public ApprovalWorkflowService getApprovalService() { return approvalService; }
    public WaitlistService getWaitlistService() { return waitlistService; }
    public NotificationService getNotificationService() { return notificationService; }
    public CheckInService getCheckInService() { return checkInService; }
    public NoShowService getNoShowService() { return noShowService; }
    public CalendarSyncService getCalendarService() { return calendarService; }
    public ReportGeneratorService getReportService() { return reportService; }
}
