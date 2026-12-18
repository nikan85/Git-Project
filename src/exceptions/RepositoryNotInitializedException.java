package exceptions;

public class RepositoryNotInitializedException extends VcsException {

    public RepositoryNotInitializedException() {
        super("Repository has not been initialized.");
    }
}
