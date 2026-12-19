package service;

import algorithms.Hasher;
import core.*;
import datastructures.MyArrayList;
import exceptions.BranchNotFoundException;
import exceptions.CommitNotFoundException;
import exceptions.VcsException;

public class WorkspaceService {

    private Repository repository;
    private RepositoryStorageInterface storage;
    private Hasher hasher;

    public WorkspaceService(Repository repository, RepositoryStorageInterface storage, Hasher hasher) {
        this.repository = repository;
        this.storage = storage;
        this.hasher = hasher;
    }

    public void add(String path) {

        if (path == null || path.trim().isEmpty()) {
            throw new VcsException("Path cannot be empty.");
        }

        String selectedPath = normalizePath(path);
        Commit headCommit = getHeadCommit();
        StagingArea staging = repository.getStagingArea();

        MyArrayList<String> workingFiles = storage.getWorkingFiles(selectedPath);

        if (headCommit != null) {
            headCommit.getFiles().forEachInOrder((filePath, trackedFile) -> {

                if (matchesPath(selectedPath, filePath) && !storage.workingFileExists(filePath)) {

                    staging.stage(filePath, StagingArea.ChangeType.DELETED, null);

                    storage.deleteStagedFile(filePath);
                }
            });
        }

        MyArrayList<String> removedNewFiles = new MyArrayList<>();

        staging.forEachEntry((filePath, entry) -> {

            if (matchesPath(selectedPath, filePath) && entry.getType() == StagingArea.ChangeType.ADDED && !storage.workingFileExists(filePath)) {
                removedNewFiles.add(filePath);
            }
        });

        for (int i = 0; i < removedNewFiles.size(); i++) {

            String filePath = removedNewFiles.get(i);

            staging.remove(filePath);
            storage.deleteStagedFile(filePath);
        }

        for (int i = 0; i < workingFiles.size(); i++) {
            String filePath = workingFiles.get(i);

            byte[] content = storage.readWorkingFile(filePath);
            String hash = hasher.hashBlob(content);
            TrackedFile trackedFile = null;

            if (headCommit != null) {
                trackedFile = headCommit.getFiles().get(filePath);
            }

            if (trackedFile != null && trackedFile.getHash().equals(hash)) {
                staging.remove(filePath);
                storage.deleteStagedFile(filePath);

                continue;
            }

            StagingArea.ChangeType type;

            if (trackedFile == null) {
                type = StagingArea.ChangeType.ADDED;
            } else {
                type = StagingArea.ChangeType.MODIFIED;
            }

            storage.saveStagedFile(filePath);

            staging.stage(filePath, type, hash);
        }

        storage.saveStaging(staging);
    }

    public void remove(String path) {

        if (path == null || path.trim().isEmpty()) {
            throw new VcsException("Path cannot be empty.");
        }

        String filePath = normalizePath(path);
        Commit headCommit = getHeadCommit();
        StagingArea staging = repository.getStagingArea();

        TrackedFile trackedFile = null;

        if (headCommit != null) {
            trackedFile = headCommit.getFiles().get(filePath);
        }

        StagingArea.StagedEntry stagedEntry = staging.get(filePath);

        if (trackedFile == null && stagedEntry == null) {
            throw new VcsException("File is not tracked: " + filePath);
        }

        if (storage.workingFileExists(filePath)) {
            storage.deleteWorkingFile(filePath);
        }

        if (trackedFile == null && stagedEntry.getType() == StagingArea.ChangeType.ADDED) {
            staging.remove(filePath);
            storage.deleteStagedFile(filePath);
        } else {

            staging.stage(filePath, StagingArea.ChangeType.DELETED, null);
            storage.deleteStagedFile(filePath);
        }

        storage.saveStaging(staging);
    }

    private Commit getHeadCommit() {
        String commitId;

        if (repository.isDetachedHead()) {
            commitId = repository.getDetachedHeadCommitId();
        } else {

            Branch branch = repository.getBranches().getBranch(repository.getHeadBranch());

            if (branch == null) {
                throw new BranchNotFoundException("Active branch does not exist.");
            }

            commitId = branch.getLatestCommitId();
        }

        if (commitId == null) {
            return null;
        }

        Commit commit = repository.getCommit(commitId);
        if (commit == null) {
            throw new CommitNotFoundException("HEAD commit was not found.");
        }

        return commit;
    }

    private String normalizePath(String path) {
        String result = path.trim().replace("\\", "/");

        while (result.startsWith("./")) {
            result = result.substring(2);
        }

        return result;
    }

    private boolean matchesPath(String selectedPath, String filePath) {
        if (selectedPath.equals(".")) {
            return true;
        }
        return filePath.equals(selectedPath) || filePath.startsWith(selectedPath + "/");
    }

}
