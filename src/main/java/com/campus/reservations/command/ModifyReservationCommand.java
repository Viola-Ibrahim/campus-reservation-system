package main.java.com.campus.reservations.command;

import main.java.com.campus.accounts.User;
import main.java.com.campus.reservations.integration.ResourceView;
import main.java.com.campus.reservations.model.OperationResult;
import main.java.com.campus.reservations.model.Reservation;
import main.java.com.campus.reservations.model.TimeSlot;
import main.java.com.campus.reservations.service.ReservationContext;

import java.util.Objects;
import java.util.Optional;

/** Changes slot and/or details of a reservation. Undo restores the captured previous values. */
public class ModifyReservationCommand extends AbstractReservationCommand {

    private final String reservationId;
    private final ReservationChanges changes;
    private Reservation before;
    private Reservation after;

    public ModifyReservationCommand(ReservationContext ctx, User actor, String reservationId,
                                    ReservationChanges changes) {
        super(ctx, actor);
        this.reservationId = Objects.requireNonNull(reservationId, "reservationId");
        this.changes = Objects.requireNonNull(changes, "changes");
    }

    @Override
    protected OperationResult doExecute() {
        Optional<Reservation> found = ctx.repository().findById(reservationId);
        if (!found.isPresent()) {
            return OperationResult.failure("Reservation " + reservationId + " not found");
        }
        Reservation r = found.get();
        Optional<String> problem = ctx.validator().checkAuthorization(actor, r);
        if (problem.isPresent()) return OperationResult.failure(problem.get());
        if (!r.isActive()) {
            return OperationResult.failure("Cannot modify a " + r.getStatus() + " reservation");
        }
        if (ctx.validator().hasEnded(r.getSlot())) {
            return OperationResult.failure("Cannot modify a reservation that has already ended");
        }
        if (changes.isEmpty()) {
            return OperationResult.failure("No changes requested");
        }
        Optional<ResourceView> resource = ctx.resources().findById(r.getResourceId());
        if (!resource.isPresent()) {
            return OperationResult.failure("Resource " + r.getResourceId() + " no longer exists");
        }

        TimeSlot newSlot = changes.getSlot() != null ? changes.getSlot() : r.getSlot();
        String newPurpose = changes.getPurpose() != null ? changes.getPurpose().trim() : r.getPurpose();
        String newNotes = changes.getNotes() != null ? changes.getNotes().trim() : r.getNotes();
        int newAttendees = changes.getAttendeesCount() != null ? changes.getAttendeesCount() : r.getAttendeesCount();

        boolean slotChanged = !newSlot.equals(r.getSlot());
        boolean detailsChanged = !newPurpose.equals(r.getPurpose()) || !newNotes.equals(r.getNotes())
                || newAttendees != r.getAttendeesCount();
        if (!slotChanged && !detailsChanged) {
            return OperationResult.failure("The requested values are identical to the current reservation");
        }
        if (slotChanged) {
            problem = ctx.validator().validateReschedule(actor, resource.get(), newSlot, r.getId());
            if (problem.isPresent()) return OperationResult.failure(problem.get());
        }
        problem = ctx.validator().checkAttendees(resource.get(), newAttendees);
        if (problem.isPresent()) return OperationResult.failure(problem.get());

        before = r.copy();
        if (slotChanged) r.reschedule(newSlot);
        if (detailsChanged) r.updateDetails(newPurpose, newNotes, newAttendees);
        after = r.copy();
        return OperationResult.success("Reservation " + r.getId() + " modified", r);
    }

    @Override
    protected OperationResult doUndo() {
        Optional<Reservation> found = ctx.repository().findById(reservationId);
        if (!found.isPresent()) {
            return OperationResult.failure("Cannot undo modification: reservation no longer exists");
        }
        Reservation r = found.get();
        if (!r.getSlot().equals(after.getSlot()) || r.getStatus() != after.getStatus()) {
            return OperationResult.failure("Cannot undo modification: reservation " + r.getId()
                    + " was changed again (now " + r.getSlot() + ", " + r.getStatus() + ")");
        }
        if (!before.getSlot().equals(r.getSlot())) {
            Optional<ResourceView> resource = ctx.resources().findById(r.getResourceId());
            if (!resource.isPresent()) {
                return OperationResult.failure("Cannot undo modification: resource no longer exists");
            }
            Optional<String> problem = ctx.validator().validateRestore(resource.get(), before.getSlot(), r.getId());
            if (problem.isPresent()) {
                return OperationResult.failure("Undo blocked: " + problem.get());
            }
            r.reschedule(before.getSlot());
        }
        r.updateDetails(before.getPurpose(), before.getNotes(), before.getAttendeesCount());
        return OperationResult.success("Modification of " + r.getId() + " undone", r);
    }

    @Override
    public String getDescription() {
        return "Modify " + reservationId;
    }
}
