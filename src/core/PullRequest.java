package core;

public class PullRequest {

    public enum Status {
        OPEN, REJECTED, MERGED
    }

    private int id;
    private String title;
    private String sourceBranch;
    private String targetBranch;
    private Status status;

    public PullRequest(int id, String title, String sourceBranch, String targetBranch) {

        this.id = id;
        this.title = title;
        this.sourceBranch = sourceBranch;
        this.targetBranch = targetBranch;
        this.status = Status.OPEN;
    }

    public void reject() {
        if (status == Status.OPEN) {
            status = Status.REJECTED;
        }
    }

    public void merge() {
        if (status == Status.OPEN) {
            status = Status.MERGED;
        }
    }

    public int getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getSourceBranch() {
        return sourceBranch;
    }

    public String getTargetBranch() {
        return targetBranch;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }
}
