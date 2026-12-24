package service;

import core.*;
import datastructures.BranchTree;
import datastructures.MyArrayList;
import datastructures.MyStack;

public interface RepositoryStorageInterface {
    boolean isInitialized();

    void initRepository();

    Repository loadRepository();

    Config loadConfig();

    void saveConfig(Config config);

    void saveCommit(Commit commit);

    void saveBranches(BranchTree branches);

    void saveStaging(StagingArea stagingArea);

    void saveHead(Repository repository);

    MergeState loadMergeState();

    void clearStagingFiles();

    void saveStagedFile(String relativePath);

    void deleteStagedFile(String relativePath);

    boolean workingFileExists(String relativePath);

    byte[] readWorkingFile(String relativePath);

    void deleteWorkingFile(String relativePath);

    MyArrayList<String> getWorkingFiles(String relativePath);

    void restoreWorkingArea(Commit currentCommit, Commit targetCommit);

    void saveMergeState(MergeState mergeState);

    void clearMergeState();

    byte[] readCommitFile(Commit commit, String relativePath);

    void writeWorkingFile(String relativePath, byte[] content);

    RepositoryStorageInterface openAt(String path);

    void copyRepositoryFrom(RepositoryStorageInterface source);

    void copyCommitFrom(RepositoryStorageInterface source, String commitId);

    void saveBranch(Branch branch, String parentName);

    void savePullRequest(PullRequest pullRequest);

    MyArrayList<PullRequest> loadPullRequests();

    byte[] readStagedFile(String relativePath);

    MyStack<UndoEntry> loadUndoStack();

    void saveUndoStack(MyStack<UndoEntry> undoStack);

    void writeStagedFile(String relativePath, byte[] content);

}
