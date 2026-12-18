package exceptions;

public class InvalidBranchNameException extends VcsException {

    public InvalidBranchNameException(String branchName) {
        super("Invalid branch name: " + branchName);
    }
}
