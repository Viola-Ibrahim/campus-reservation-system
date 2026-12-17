package main.java.com.campus.reservations.command;

import main.java.com.campus.accounts.User;
import main.java.com.campus.reservations.model.OperationResult;
import main.java.com.campus.reservations.service.ReservationContext;

import java.util.Objects;

/**
 * Shared skeleton: runs execute/undo under the repository lock (so check-then-act is atomic) and
 * enforces "execute at most once, undo only after a successful execute, undo at most once".
 */
abstract class AbstractReservationCommand implements ReservationCommand {

    protected final ReservationContext ctx;
    protected final User actor;
    private boolean executed;
    private boolean undone;

    protected AbstractReservationCommand(ReservationContext ctx, User actor) {
        this.ctx = Objects.requireNonNull(ctx, "ctx");
        this.actor = Objects.requireNonNull(actor, "actor");
    }

    @Override
    public final OperationResult execute() {
        return ctx.repository().atomically(() -> {
            if (executed) {
                return OperationResult.failure("Command already executed: " + getDescription());
            }
            OperationResult result = doExecute();
            if (result.isSuccess()) {
                executed = true;
            }
            return result;
        });
    }

    @Override
    public final OperationResult undo() {
        return ctx.repository().atomically(() -> {
            if (!executed) {
                return OperationResult.failure("Nothing to undo: command was not executed successfully");
            }
            if (undone) {
                return OperationResult.failure("Command was already undone: " + getDescription());
            }
            OperationResult result = doUndo();
            if (result.isSuccess()) {
                undone = true;
            }
            return result;
        });
    }

    protected abstract OperationResult doExecute();

    protected abstract OperationResult doUndo();
}
