package core;

public class TrackedFile {
    private String path;
    private String hash;
    private String sourceCommitId;

    public TrackedFile(String path, String hash, String sourceCommitId) {
        this.path = path;
        this.hash = hash;
        this.sourceCommitId = sourceCommitId;
    }

    public TrackedFile(String path, String hash) {
        this(path, hash, null);
    }

    public String getPath() {
        return path;
    }

    public void setPath(String path) {
        this.path = path;
    }

    public String getHash() {
        return hash;
    }

    public void setHash(String hash) {
        this.hash = hash;
    }

    public String getSourceCommitId() {
        return sourceCommitId;
    }

    public void setSourceCommitId(String sourceCommitId) {
        this.sourceCommitId = sourceCommitId;
    }

    public boolean hasSourceCommit() {
        return sourceCommitId != null;
    }
}
