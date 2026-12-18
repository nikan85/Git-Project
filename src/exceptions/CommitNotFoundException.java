package exceptions;

public class CommitNotFoundException extends VcsException {

    public CommitNotFoundException(String commitId) {
        super("Commit not found: " + commitId);
    }
}
