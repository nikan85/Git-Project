package exceptions;

public class BranchNotFoundException extends VcsException {

    public BranchNotFoundException(String branchName) {
        super("Branch not found: " + branchName);
    }
}
