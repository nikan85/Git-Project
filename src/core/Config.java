package core;

public class Config {

    private String userName;
    private String userEmail;
    private String remotePath;

    public Config() {
        this.userName = null;
        this.userEmail = null;
        this.remotePath = null;
    }

    public Config(String userName, String userEmail, String remotePath) {
        this.userName = userName;
        this.userEmail = userEmail;
        this.remotePath = remotePath;
    }

    public boolean isRegistered() {
        return userName != null && userEmail != null;
    }

    public boolean hasRemote() {
        return remotePath != null;
    }

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public String getUserEmail() {
        return userEmail;
    }

    public void setUserEmail(String userEmail) {
        this.userEmail = userEmail;
    }

    public String getRemotePath() {
        return remotePath;
    }

    public void setRemotePath(String remotePath) {
        this.remotePath = remotePath;
    }
}
