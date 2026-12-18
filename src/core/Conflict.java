package core;

public class Conflict {

    private String filePath;

    private String oursContent;
    private String theirsContent;

    private boolean oursDeleted;
    private boolean theirsDeleted;

    private boolean resolved;

    public Conflict(String filePath, String oursContent, String theirsContent, boolean oursDeleted, boolean theirsDeleted) {
        this.filePath = filePath;
        this.oursContent = oursContent;
        this.theirsContent = theirsContent;
        this.oursDeleted = oursDeleted;
        this.theirsDeleted = theirsDeleted;
        this.resolved = false;
    }

    public String getFilePath() {
        return filePath;
    }

    public String getOursContent() {
        return oursContent;
    }

    public String getTheirsContent() {
        return theirsContent;
    }

    public boolean isOursDeleted() {
        return oursDeleted;
    }

    public boolean isTheirsDeleted() {
        return theirsDeleted;
    }

    public boolean isResolved() {
        return resolved;
    }

    public void setResolved(boolean resolved) {
        this.resolved = resolved;
    }
}
