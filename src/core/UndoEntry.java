package core;

public class UndoEntry {

    private String branchName;
    private String previousCommitId;

    public UndoEntry(String branchName, String previousCommitId) {
        this.branchName = branchName;
        this.previousCommitId = previousCommitId;
    }

    public String getBranchName() {
        return branchName;
    }

    public String getPreviousCommitId() {
        return previousCommitId;
    }
}