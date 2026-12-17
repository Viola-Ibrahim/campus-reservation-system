package main.java.com.campus.reservations.command;

import main.java.com.campus.reservations.model.OperationResult;

/** COMMAND pattern: a reversible reservation operation. */
public interface ReservationCommand {

    OperationResult execute();

    OperationResult undo();

    String getDescription();
}
