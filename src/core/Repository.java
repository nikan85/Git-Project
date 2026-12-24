package core;

import datastructures.BST;
import datastructures.BranchTree;
import datastructures.MyStack;

public class Repository {
    private BST<String, Commit> commits;
    private BranchTree branches;
    private RefTable refs;
    private StagingArea stagingArea;

    private String headBranch;
    private String detachedHeadCommitId;

    private MyStack<UndoEntry> undoStack;

    public Repository(BranchTree branches) {
        this.commits = new BST<>();
        this.branches = branches;
        this.refs = new RefTable();
        this.stagingArea = new StagingArea();
        this.undoStack = new MyStack<>();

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

    public MyStack<UndoEntry> getUndoStack() {
        return undoStack;
    }
    public void setUndoStack(MyStack<UndoEntry> undoStack) {
        this.undoStack = undoStack;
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
