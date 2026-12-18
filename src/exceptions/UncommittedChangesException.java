package exceptions;

public class UncommittedChangesException extends VcsException {

    public UncommittedChangesException() {
        super("There are uncommitted changes.");
    }
}
