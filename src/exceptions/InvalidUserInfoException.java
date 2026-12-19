package exceptions;

public class InvalidUserInfoException extends VcsException {

    public InvalidUserInfoException(String message) {
        super(message);
    }
}
