package exceptions;

public class MergeInProgressException extends VcsException {

    public MergeInProgressException() {
        super("Cannot commit while a merge is in progress.");
    }
}