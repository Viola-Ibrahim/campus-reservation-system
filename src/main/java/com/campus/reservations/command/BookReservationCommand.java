package main.java.com.campus.reservations.command;

import main.java.com.campus.accounts.Role;
import main.java.com.campus.accounts.User;
import main.java.com.campus.reservations.integration.ResourceView;
import main.java.com.campus.reservations.model.OperationResult;
import main.java.com.campus.reservations.model.Reservation;
import main.java.com.campus.reservations.model.ReservationStatus;
import main.java.com.campus.reservations.service.ReservationContext;

import java.util.Objects;
import java.util.Optional;

/** Creates a reservation. Undo removes it again, as if it had never been made. */
public class BookReservationCommand extends AbstractReservationCommand {

    private final ResourceView resource;
    private final Reservation candidate;
    private ReservationStatus bookedStatus;

    /**
     * @param candidate a reservation produced by {@code ReservationBuilder}
     *                  (its status decides PENDING vs CONFIRMED; it must be an active status)
     */
    public BookReservationCommand(ReservationContext ctx, User actor, ResourceView resource, Reservation candidate) {
        super(ctx, actor);
        this.resource = Objects.requireNonNull(resource, "resource");
        this.candidate = Objects.requireNonNull(candidate, "candidate");
    }

    @Override
    protected OperationResult doExecute() {
        if (!candidate.getResourceId().equals(resource.getId())) {
            return OperationResult.failure("Reservation targets a different resource than " + resource.getName());
        }
        if (!actor.getId().equals(candidate.getUserId()) && actor.getRole() != Role.ADMIN) {
            return OperationResult.failure("You can only book on your own behalf");
        }
        if (!candidate.getStatus().occupiesSlot()) {
            return OperationResult.failure("A new booking cannot start in status " + candidate.getStatus());
        }
        if (ctx.repository().findById(candidate.getId()).isPresent()) {
            return OperationResult.failure("Reservation id already exists: " + candidate.getId());
        }
        Optional<String> problem = ctx.validator().validateNewBooking(
                actor, resource, candidate.getSlot(), candidate.getAttendeesCount());
        if (problem.isPresent()) {
            return OperationResult.failure(problem.get());
        }
        ctx.repository().save(candidate);
        bookedStatus = candidate.getStatus();
        return OperationResult.success("Reservation " + candidate.getId() + " created ("
                + candidate.getStatus() + ")", candidate);
    }

    @Override
    protected OperationResult doUndo() {
        Optional<Reservation> current = ctx.repository().findById(candidate.getId());
        if (!current.isPresent()) {
            return OperationResult.failure("Cannot undo booking: reservation no longer exists");
        }
        Reservation r = current.get();
        if (r.getStatus() != bookedStatus || !r.getSlot().equals(candidate.getSlot())) {
            return OperationResult.failure("Cannot undo booking: reservation " + r.getId()
                    + " was changed after it was created (now " + r.getStatus() + "); cancel it instead");
        }
        ctx.repository().remove(r.getId());
        return OperationResult.success("Booking " + r.getId() + " undone (reservation removed)", null);
    }

    @Override
    public String getDescription() {
        return "Book " + candidate.getId() + " on " + resource.getName() + " " + candidate.getSlot();
    }
}
