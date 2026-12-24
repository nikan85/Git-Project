package service;

import algorithms.Hasher;
import core.*;
import datastructures.MyArrayList;
import exceptions.*;

public class RevertService {

    private Repository repository;
    private Config config;
    private RepositoryStorageInterface storage;
    private Hasher hasher;
    private CommitService commitService;

    public RevertService(Repository repository, Config config, RepositoryStorageInterface storage, Hasher hasher, CommitService commitService) {
        this.repository = repository;
        this.config = config;
        this.storage = storage;
        this.hasher = hasher;
        this.commitService = commitService;
    }

    public Commit revert(String targetCommitId) {

        if (repository.isDetachedHead()) {
            throw new DetachedHeadException();
        }
        if (storage.loadMergeState() != null) {
            throw new MergeInProgressException();
        }
        if (!config.isRegistered()) {
            throw new UserNotRegisteredException();
        }
        if (targetCommitId == null || targetCommitId.trim().isEmpty()) {
            throw new VcsException("Commit ID cannot be empty.");
        }

        Branch activeBranch = repository.getBranches().getBranch(repository.getHeadBranch());
        if (activeBranch == null) {
            throw new BranchNotFoundException(repository.getHeadBranch());
        }

        String headId = activeBranch.getLatestCommitId();
        if (headId == null) {
            throw new CommitNotFoundException("The active branch has no commits.");
        }

        Commit headCommit = repository.getCommit(headId);
        Commit targetCommit = repository.getCommit(targetCommitId);

        if (headCommit == null || targetCommit == null) {
            throw new CommitNotFoundException(targetCommitId);
        }

        if (!isAncestor(targetCommitId, headId)) {
            throw new VcsException("The target commit is not in the active branch history.");
        }

        if (!isWorkingAreaClean(headCommit)) {
            throw new VcsException("Revert requires a clean Working Area and Staging Area.");
        }

        Commit parentCommit = null;

        if (targetCommit.getParentHash() != null) {
            parentCommit = repository.getCommit(targetCommit.getParentHash());

            if (parentCommit == null) {
                throw new CommitNotFoundException(targetCommit.getParentHash());
            }
        }

        MyArrayList<String> changedPaths = getChangedPaths(parentCommit, targetCommit);

        if (changedPaths.isEmpty()) {
            throw new VcsException("Cannot revert a commit that contains no file changes.");
        }

        checkNoLaterChanges(changedPaths, targetCommit, headCommit);
        applyReverseChanges(changedPaths, parentCommit, targetCommit);

        storage.saveStaging(repository.getStagingArea());

        return commitService.commit("Revert \"" + targetCommit.getMessage() + "\"");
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

    private boolean isWorkingAreaClean(Commit headCommit) {

        if (!repository.getStagingArea().isEmpty()) return false;

        MyArrayList<String> workingFiles = storage.getWorkingFiles(".");

        for (int i = 0; i < workingFiles.size(); i++) {

            String path = workingFiles.get(i);
            TrackedFile trackedFile = headCommit.getFiles().get(path);

            if (trackedFile == null) return false;

            String workingHash = hasher.hashBlob(storage.readWorkingFile(path));

            if (!workingHash.equals(trackedFile.getHash())) return false;
        }

        final boolean[] missingFile = {false};

        headCommit.getFiles().forEachInOrder((path, trackedFile) -> {
            if (!storage.workingFileExists(path)) {
                missingFile[0] = true;
            }
        });

        return !missingFile[0];
    }

    private MyArrayList<String> getChangedPaths(Commit parentCommit, Commit targetCommit) {
        MyArrayList<String> paths = new MyArrayList<>();

        if (parentCommit != null) {
            parentCommit.getFiles().forEachInOrder((path, file) -> {
                if (!paths.contains(path)) {
                    paths.add(path);
                }
            });
        }

        targetCommit.getFiles().forEachInOrder((path, file) -> {
            if (!paths.contains(path)) {
                paths.add(path);
            }
        });

        MyArrayList<String> changedPaths = new MyArrayList<>();

        for (int i = 0; i < paths.size(); i++) {

            String path = paths.get(i);

            TrackedFile parentFile = parentCommit == null ? null : parentCommit.getFiles().get(path);
            TrackedFile targetFile = targetCommit.getFiles().get(path);

            if (!sameFileState(parentFile, targetFile)) {
                changedPaths.add(path);
            }
        }

        return changedPaths;
    }

    private boolean sameFileState(TrackedFile first, TrackedFile second) {

        if (first == null && second == null) return true;

        if (first == null || second == null) return false;

        return first.getHash().equals(second.getHash());
    }

    private void checkNoLaterChanges(
            MyArrayList<String> changedPaths,
            Commit targetCommit,
            Commit headCommit
    ) {
        for (int i = 0; i < changedPaths.size(); i++) {

            String path = changedPaths.get(i);

            TrackedFile targetFile = targetCommit.getFiles().get(path);
            TrackedFile headFile = headCommit.getFiles().get(path);

            if (!sameFileState(targetFile, headFile)) {
                throw new VcsException(
                        "Cannot revert because this file changed in a later commit: "
                                + path
                );
            }
        }
    }

    private void applyReverseChanges(MyArrayList<String> changedPaths, Commit parentCommit, Commit targetCommit) {
        StagingArea staging = repository.getStagingArea();

        for (int i = 0; i < changedPaths.size(); i++) {

            String path = changedPaths.get(i);

            TrackedFile parentFile = parentCommit == null ? null : parentCommit.getFiles().get(path);

            TrackedFile targetFile = targetCommit.getFiles().get(path);

            if (parentFile == null && targetFile != null) {

                storage.deleteWorkingFile(path);

                staging.stage(path, StagingArea.ChangeType.DELETED, null);

            } else if (parentFile != null && targetFile == null) {

                byte[] parentContent = storage.readCommitFile(parentCommit, path);

                storage.writeWorkingFile(path, parentContent);
                storage.writeStagedFile(path, parentContent);

                staging.stage(path, StagingArea.ChangeType.ADDED, parentFile.getHash());

            } else if (parentFile != null && targetFile != null) {

                byte[] parentContent = storage.readCommitFile(parentCommit, path);

                storage.writeWorkingFile(path, parentContent);
                storage.writeStagedFile(path, parentContent);

                staging.stage(path, StagingArea.ChangeType.MODIFIED, parentFile.getHash());
            }
        }
    }
}