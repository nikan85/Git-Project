package exceptions;

public class RepositoryAlreadyInitializedException extends VcsException {

    public RepositoryAlreadyInitializedException() {
        super("Repository is already initialized.");
    }
}
