package core;

import datastructures.MyLinkedList;

public class Branch {
    private String name;
    private String forkCommitId;
    private MyLinkedList<String> commits;

    public Branch(String name, String forkCommitId) {
        this.name = name;
        this.forkCommitId = forkCommitId;
        this.commits = new MyLinkedList<>();
    }

    public String getName() {
        return name;
    }

    public String getForkCommitId() {
        return forkCommitId;
    }

    public MyLinkedList<String> getCommits() {
        return commits;
    }

    public void addCommit(String commitId) {
        commits.addLast(commitId);
    }

    public String getLatestCommitId() {
        if(commits.isEmpty()) {
            return forkCommitId;
        }

        return commits.getLast();
    }

    public boolean hasCommit(String commitId) {
        return commits.contains(commitId);
    }
}
