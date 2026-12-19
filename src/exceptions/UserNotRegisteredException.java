package exceptions;

public class UserNotRegisteredException extends VcsException {

    public UserNotRegisteredException() {
        super("User information has not been registered.");
    }
}