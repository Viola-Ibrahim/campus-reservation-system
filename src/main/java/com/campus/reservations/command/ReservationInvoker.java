package main.java.com.campus.reservations.command;

import main.java.com.campus.reservations.model.OperationResult;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * COMMAND invoker: executes commands and keeps a bounded undo stack of the SUCCESSFUL ones.
 * Use one invoker per user session so that one user's Undo can never revert another user's action.
 */
public class ReservationInvoker {

    public static final int DEFAULT_MAX_HISTORY = 100;

    private final Deque<ReservationCommand> history = new ArrayDeque<>();
    private final int maxHistory;

    public ReservationInvoker() { this(DEFAULT_MAX_HISTORY); }

    public ReservationInvoker(int maxHistory) {
        if (maxHistory <= 0) throw new IllegalArgumentException("maxHistory must be positive");
        this.maxHistory = maxHistory;
    }

    /** Executes the command; only a successful execution is pushed on the history stack. */
    public synchronized OperationResult execute(ReservationCommand command) {
        if (command == null) {
            return OperationResult.failure("No command given");
        }
        OperationResult result = command.execute();
        if (result.isSuccess()) {
            history.push(command);
            while (history.size() > maxHistory) {
                history.removeLast();
            }
        }
        return result;
    }

    /**
     * Undoes the most recent command. If the undo is blocked (e.g. someone took the slot meanwhile)
     * the command STAYS on the stack so the user can retry later or {@link #discardLast()}.
     */
    public synchronized OperationResult undoLast() {
        ReservationCommand last = history.peek();
        if (last == null) {
            return OperationResult.failure("Nothing to undo");
        }
        OperationResult result = last.undo();
        if (result.isSuccess()) {
            history.pop();
        }
        return result;
    }

    /** Gives up on a permanently blocked undo so earlier commands become reachable. */
    public synchronized boolean discardLast() {
        return history.poll() != null;
    }

    public synchronized boolean canUndo() { return !history.isEmpty(); }

    public synchronized int historySize() { return history.size(); }

    /** Most recent first. */
    public synchronized List<String> describeHistory() {
        List<String> out = new ArrayList<>();
        for (ReservationCommand c : history) out.add(c.getDescription());
        return out;
    }

    public synchronized void clear() { history.clear(); }
}
