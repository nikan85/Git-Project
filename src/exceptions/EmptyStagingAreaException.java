package exceptions;

public class EmptyStagingAreaException extends VcsException {

    public EmptyStagingAreaException() {
        super("Staging area is empty. Nothing to commit.");
    }
}
