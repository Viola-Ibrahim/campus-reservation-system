package main.java.com.campus.reservations.command;

import main.java.com.campus.accounts.User;
import main.java.com.campus.reservations.integration.ResourceView;
import main.java.com.campus.reservations.model.OperationResult;
import main.java.com.campus.reservations.model.Reservation;
import main.java.com.campus.reservations.model.ReservationStatus;
import main.java.com.campus.reservations.service.ReservationContext;

import java.util.Objects;
import java.util.Optional;

/** Marks a reservation CANCELLED (freeing the slot). Undo reactivates it if the slot is still free. */
public class CancelReservationCommand extends AbstractReservationCommand {

    private final String reservationId;
    private ReservationStatus previousStatus;

    public CancelReservationCommand(ReservationContext ctx, User actor, String reservationId) {
        super(ctx, actor);
        this.reservationId = Objects.requireNonNull(reservationId, "reservationId");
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
        if (r.getStatus() != ReservationStatus.PENDING && r.getStatus() != ReservationStatus.CONFIRMED) {
            return OperationResult.failure("Cannot cancel a " + r.getStatus() + " reservation");
        }
        if (ctx.validator().hasEnded(r.getSlot())) {
            return OperationResult.failure("Cannot cancel a reservation that has already ended");
        }
        previousStatus = r.getStatus();
        r.changeStatus(ReservationStatus.CANCELLED);
        return OperationResult.success("Reservation " + r.getId() + " cancelled", r);
    }

    @Override
    protected OperationResult doUndo() {
        Optional<Reservation> found = ctx.repository().findById(reservationId);
        if (!found.isPresent()) {
            return OperationResult.failure("Cannot undo cancellation: reservation no longer exists");
        }
        Reservation r = found.get();
        if (r.getStatus() != ReservationStatus.CANCELLED) {
            return OperationResult.failure("Cannot undo cancellation: reservation is now " + r.getStatus());
        }
        Optional<ResourceView> resource = ctx.resources().findById(r.getResourceId());
        if (!resource.isPresent()) {
            return OperationResult.failure("Cannot undo cancellation: resource no longer exists");
        }
        Optional<String> problem = ctx.validator().validateRestore(resource.get(), r.getSlot(), r.getId());
        if (problem.isPresent()) {
            return OperationResult.failure("Undo blocked: " + problem.get());
        }
        if (actor.getId().equals(r.getUserId())) {
            problem = ctx.validator().checkActiveLimit(actor, r.getId());
            if (problem.isPresent()) {
                return OperationResult.failure("Undo blocked: " + problem.get());
            }
        }
        r.changeStatus(previousStatus);
        return OperationResult.success("Cancellation of " + r.getId() + " undone (" + previousStatus + ")", r);
    }

    @Override
    public String getDescription() {
        return "Cancel " + reservationId;
    }
}
