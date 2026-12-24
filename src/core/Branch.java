package core;

import datastructures.MyLinkedList;

public class Branch {
    private String name;
    private String forkCommitId;
    private String headCommitId;
    private MyLinkedList<String> commits;

    public Branch(String name, String forkCommitId) {
        this.name = name;
        this.forkCommitId = forkCommitId;
        this.headCommitId = forkCommitId;
        this.commits = new MyLinkedList<>();
    }
    public Branch(String name, String forkCommitId, String headCommitId) {
        this.name = name;
        this.forkCommitId = forkCommitId;
        this.headCommitId = headCommitId;
        this.commits = new MyLinkedList<>();
    }

    public String getName() {
        return name;
    }

    public String getForkCommitId() {
        return forkCommitId;
    }

    public String getHeadCommitId() {
        return headCommitId;
    }

    public void setHeadCommitId(String headCommitId) {
        this.headCommitId = headCommitId;
    }

    public MyLinkedList<String> getCommits() {
        return commits;
    }

    public void addCommit(String commitId) {
        commits.addLast(commitId);
        headCommitId = commitId;
    }

    public String getLatestCommitId() {
        return headCommitId;
    }

    public boolean hasCommit(String commitId) {
        return commits.contains(commitId);
    }

    public void removeLastCommit() {
        if (commits.isEmpty()) return;

        commits.removeLast();

        if (commits.isEmpty()) {
            headCommitId = forkCommitId;
        } else {
            headCommitId = commits.getLast();
        }
    }
}
