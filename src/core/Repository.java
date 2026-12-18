package core;

import datastructures.BST;
import datastructures.BranchTree;

public class Repository {
    private BST<String, Commit> commits;
    private BranchTree branches;
    private RefTable refs;
    private StagingArea stagingArea;

    private String headBranch;
    private String detachedHeadCommitId;

    public Repository(BranchTree branches) {
        this.commits = new BST<>();
        this.branches = branches;
        this.refs = new RefTable();
        this.stagingArea = new StagingArea();

        this.headBranch = "main";
        this.detachedHeadCommitId = null;
    }

    public void addCommit(Commit commit) {
        commits.put(commit.getCommitId(), commit);
    }

    public Commit getCommit(String commitId) {
        return commits.get(commitId);
    }

    public BST<String, Commit> getCommits() {
        return commits;
    }

    public BranchTree getBranches() {
        return branches;
    }

    public RefTable getRefs() {
        return refs;
    }

    public StagingArea getStagingArea() {
        return stagingArea;
    }

    public String getHeadBranch() {
        return headBranch;
    }
    public String getDetachedHeadCommitId() {
        return detachedHeadCommitId;
    }
    public boolean isDetachedHead() {
        return headBranch == null;
    }

    public void setHeadBranch(String branchName) {
        headBranch = branchName;
        detachedHeadCommitId = null;
    }

    public void setDetachedHead(String commitId) {
        headBranch = null;
        detachedHeadCommitId = commitId;
    }
}
