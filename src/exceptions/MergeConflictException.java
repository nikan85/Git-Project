package exceptions;

public class MergeConflictException extends VcsException {

    public MergeConflictException(String message) {
        super(message);
    }
}
