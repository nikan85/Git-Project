package service;

import core.*;
import datastructures.MyArrayList;
import exceptions.*;

public class ResetService {

    public enum ResetMode {
        SOFT, MIXED, HARD
    }

    private Repository repository;
    private RepositoryStorageInterface storage;

    public ResetService(Repository repository, RepositoryStorageInterface storage) {
        this.repository = repository;
        this.storage = storage;
    }

    public void reset(String targetCommitId, ResetMode mode) {

        if (repository.isDetachedHead()) {
            throw new DetachedHeadException();
        }

        if (storage.loadMergeState() != null) {
            throw new MergeInProgressException();
        }

        if (targetCommitId == null || mode == null) {
            throw new VcsException("Invalid reset arguments.");
        }

        Branch activeBranch = repository.getBranches().getBranch(repository.getHeadBranch());
        if (activeBranch == null) {
            throw new BranchNotFoundException(repository.getHeadBranch());
        }

        Commit targetCommit = repository.getCommit(targetCommitId);
        if (targetCommit == null) {
            throw new CommitNotFoundException(targetCommitId);
        }

        String oldHeadId = activeBranch.getLatestCommitId();
        if (oldHeadId == null) {
            throw new VcsException("The active branch has no commits.");
        }

        Commit oldHead = repository.getCommit(oldHeadId);
        if (oldHead == null) {
            throw new CommitNotFoundException(oldHeadId);
        }

        int targetDistance = getAncestorDistance(oldHead, targetCommitId);
        if (targetDistance == -1) {
            throw new VcsException("Target commit is not in the active branch history.");
        }

        checkChildBranches(activeBranch, targetCommitId, oldHead);

        if (mode == ResetMode.SOFT) {
            prepareSoftReset(oldHead, targetCommit);
        } else if (mode == ResetMode.MIXED) {
            clearStaging();
        } else {
            clearStaging();
            storage.restoreWorkingArea(oldHead, targetCommit);
        }

        UndoEntry undoEntry = new UndoEntry(activeBranch.getName(), oldHeadId);

        repository.getUndoStack().push(undoEntry);
        storage.saveUndoStack(repository.getUndoStack());

        moveBranchHead(activeBranch, targetCommitId);

        storage.saveBranches(repository.getBranches());
        storage.saveHead(repository);
        storage.saveStaging(repository.getStagingArea());
    }

    public void undo() {

        if (repository.isDetachedHead()) {
            throw new DetachedHeadException();
        }
        if (storage.loadMergeState() != null) {
            throw new MergeInProgressException();
        }
        if (repository.getUndoStack().isEmpty()) {
            throw new VcsException("There is no operation to undo.");
        }

        UndoEntry undoEntry = repository.getUndoStack().peek();

        String activeBranchName = repository.getHeadBranch();

        if (!undoEntry.getBranchName().equals(activeBranchName)) {
            throw new VcsException("The latest undo operation belongs to another branch: " + undoEntry.getBranchName());
        }

        String previousCommitId = undoEntry.getPreviousCommitId();

        if (previousCommitId == null) {
            throw new VcsException("Undo is not possible because the branch had no previous commit.");
        }

        Branch activeBranch = repository.getBranches().getBranch(activeBranchName);

        if (activeBranch == null) {
            throw new BranchNotFoundException(activeBranchName);
        }

        String currentCommitId = activeBranch.getLatestCommitId();

        Commit currentCommit = repository.getCommit(currentCommitId);
        Commit previousCommit = repository.getCommit(previousCommitId);

        if (currentCommit == null || previousCommit == null) {
            throw new CommitNotFoundException("Undo commit was not found.");
        }

        checkUndoChildBranches(activeBranch, previousCommitId);

        rebuildBranchCommits(activeBranch, previousCommit);

        storage.restoreWorkingArea(currentCommit, previousCommit);

        repository.getStagingArea().clear();

        activeBranch.setHeadCommitId(previousCommitId);
        repository.getRefs().update(activeBranchName, previousCommitId);

        repository.getUndoStack().pop();

        storage.saveBranches(repository.getBranches());
        storage.saveHead(repository);
        storage.saveStaging(repository.getStagingArea());
        storage.clearStagingFiles();
        storage.saveUndoStack(repository.getUndoStack());
    }


    private void rebuildBranchCommits(Branch branch, Commit targetCommit) {

        MyArrayList<String> reverseCommits = new MyArrayList<>();

        Commit current = targetCommit;
        String forkCommitId = branch.getForkCommitId();

        while (current != null && !current.getCommitId().equals(forkCommitId)) {

            reverseCommits.add(current.getCommitId());

            String parentId = current.getParentHash();

            if (parentId == null) {
                current = null;
            } else {
                current = repository.getCommit(parentId);
            }
        }

        if (forkCommitId != null &&
                (current == null || !current.getCommitId().equals(forkCommitId))) {
            throw new VcsException("The previous commit does not belong to this branch history.");
        }

        branch.getCommits().clear();

        for (int i = reverseCommits.size() - 1; i >= 0; i--) {
            branch.addCommit(reverseCommits.get(i));
        }

        branch.setHeadCommitId(targetCommit.getCommitId());
    }

    private void prepareSoftReset(Commit oldHead, Commit targetCommit) {
        clearStaging();

        StagingArea staging = repository.getStagingArea();

        MyArrayList<String> paths = new MyArrayList<>();

        oldHead.getFiles().forEachInOrder((path, file) -> {
            if (!paths.contains(path)) {
                paths.add(path);
            }
        });

        targetCommit.getFiles().forEachInOrder((path, file) -> {
            if (!paths.contains(path)) {
                paths.add(path);
            }
        });

        for (int i = 0; i < paths.size(); i++) {

            String path = paths.get(i);

            TrackedFile oldFile = oldHead.getFiles().get(path);
            TrackedFile targetFile = targetCommit.getFiles().get(path);

            if (oldFile == null && targetFile != null) {

                staging.stage(path, StagingArea.ChangeType.DELETED, null);

            } else if (oldFile != null && targetFile == null) {

                byte[] content = storage.readCommitFile(oldHead, path);

                storage.writeStagedFile(path, content);

                staging.stage(path, StagingArea.ChangeType.ADDED, oldFile.getHash());

            } else if (oldFile != null && !oldFile.getHash().equals(targetFile.getHash())) {

                byte[] content = storage.readCommitFile(oldHead, path);

                storage.writeStagedFile(path, content);

                staging.stage(path, StagingArea.ChangeType.MODIFIED, oldFile.getHash());
            }
        }
    }

    private void clearStaging() {

        repository.getStagingArea().clear();

        storage.clearStagingFiles();
        storage.saveStaging(repository.getStagingArea());
    }

    private void moveBranchHead(Branch branch, String targetCommitId) {

        while (!branch.getCommits().isEmpty() && !branch.getLatestCommitId().equals(targetCommitId)) {
            branch.removeLastCommit();
        }

        if (branch.getLatestCommitId() == null || !branch.getLatestCommitId().equals(targetCommitId)) {
            branch.setHeadCommitId(targetCommitId);
        }

        repository.getRefs().update(branch.getName(), targetCommitId);
    }

    private int getAncestorDistance(Commit head, String targetCommitId) {

        Commit current = head;
        int distance = 0;

        while (current != null) {

            if (current.getCommitId().equals(targetCommitId)) return distance;

            String parentId = current.getParentHash();

            if (parentId == null) break;

            current = repository.getCommit(parentId);
            distance++;
        }

        return -1;
    }

    private void checkChildBranches(Branch activeBranch, String targetCommitId, Commit oldHead) {

        int targetDistance = getAncestorDistance(oldHead, targetCommitId);

        final boolean[] invalid = {false};

        repository.getBranches().forEachBranch(branch -> {

            Branch parent = repository.getBranches().getParentBranch(branch.getName());

            if (parent == null || !parent.getName().equals(activeBranch.getName())) return;

            String forkCommitId = branch.getForkCommitId();

            if (forkCommitId == null) return;

            int forkDistance = getAncestorDistance(oldHead, forkCommitId);

            if (forkDistance != -1 && targetDistance > forkDistance) {
                invalid[0] = true;
            }
        });

        if (invalid[0]) {
            throw new VcsException("Cannot reset before the fork point of a child branch.");
        }
    }

    private void checkUndoChildBranches(Branch activeBranch, String targetCommitId) {

        final boolean[] invalid = {false};

        repository.getBranches().forEachBranch(branch -> {

            Branch parent = repository.getBranches().getParentBranch(branch.getName());

            if (parent == null || !parent.getName().equals(activeBranch.getName())) return;

            String forkCommitId = branch.getForkCommitId();

            if (forkCommitId == null || forkCommitId.equals(targetCommitId)) return;

            if (isAncestor(targetCommitId, forkCommitId)) {
                invalid[0] = true;
            }
        });

        if (invalid[0]) {
            throw new VcsException("Cannot undo because it would move the branch before a child branch fork point.");
        }
    }

    private boolean isAncestor(String ancestorId, String descendantId) {
        String currentId = descendantId;

        while (currentId != null) {

            if (currentId.equals(ancestorId)) return true;

            Commit currentCommit = repository.getCommit(currentId);

            if (currentCommit == null) return false;

            currentId = currentCommit.getParentHash();
        }

        return false;
    }
}
