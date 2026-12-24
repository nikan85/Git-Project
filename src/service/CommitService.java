package service;

import algorithms.Hasher;
import core.*;
import exceptions.*;

public class CommitService {

    private Repository repository;
    private Config config;
    private RepositoryStorageInterface storage;
    private Hasher hasher;

    public CommitService(Repository repository, Config config, RepositoryStorageInterface storage, Hasher hasher) {
        this.repository = repository;
        this.config = config;
        this.storage = storage;
        this.hasher = hasher;
    }

    public Commit commit(String message) {
        if (message == null || message.trim().isEmpty()) {
            throw new VcsException("Commit message cannot be empty.");
        }

        if(repository.isDetachedHead()) {
            throw new DetachedHeadException();
        }

        StagingArea staging = repository.getStagingArea();
        if (staging.isEmpty()) {
            throw new EmptyStagingAreaException();
        }

        if(!config.isRegistered()) {
            throw new UserNotRegisteredException();
        }

        if (storage.loadMergeState() != null) {
            throw new MergeInProgressException();
        }

        String branchName = repository.getHeadBranch();
        Branch branch = repository.getBranches().getBranch(branchName);

        if(branch == null) {
            throw new BranchNotFoundException("Active branch does not exist.");
        }

        String parentId = branch.getLatestCommitId();
        Commit parentCommit = null;

        if(parentId != null) {
            parentCommit = repository.getCommit(parentId);

            if(parentCommit == null) {
                throw new CommitNotFoundException("Parent commit was not found");
            }
        }

        long timestamp = System.currentTimeMillis();

        Commit newCommit = new Commit(null, parentId, config.getUserName(), config.getUserEmail(), timestamp, message.trim());

        if(parentCommit != null) {
            copyParentFiles(parentCommit, newCommit, parentId);
        }

        applyStagedChanges(staging, newCommit, parentId);

        String[] paths = new String[newCommit.getFiles().size()];
        String[] hashes = new String[newCommit.getFiles().size()];

        final int[] index = {0};

        newCommit.getFiles().forEachInOrder((path, file) -> {
            paths[index[0]] = path;
            hashes[index[0]] = file.getHash();
            index[0]++;
        });

        String commitId = hasher.hashCommit(parentId, paths, hashes, timestamp, config.getUserName(), config.getUserEmail(), message.trim());

        Commit commit = new Commit(commitId, parentId, config.getUserName(), config.getUserEmail(), timestamp, message.trim());

        newCommit.getFiles().forEachInOrder((path, file) -> {
            commit.getFiles().put(path, file);
        });

        storage.saveCommit(commit);
        repository.addCommit(commit);

        UndoEntry undoEntry = new UndoEntry(branchName, parentId);
        repository.getUndoStack().push(undoEntry);
        storage.saveUndoStack(repository.getUndoStack());

        branch.addCommit(commitId);
        repository.getRefs().update(branchName, commitId);

        staging.clear();

        storage.saveBranches(repository.getBranches());
        storage.saveStaging(staging);
        storage.clearStagingFiles();

        return commit;
    }

    private void copyParentFiles(Commit parentCommit, Commit newCommit, String parentId) {

        parentCommit.getFiles().forEachInOrder((path, oldFile) -> {
            String sourceCommitId;

            if (oldFile.hasSourceCommit()) {
                sourceCommitId = oldFile.getSourceCommitId();
            } else {
                sourceCommitId = parentId;
            }

            TrackedFile newFile = new TrackedFile(path, oldFile.getHash(), sourceCommitId);

            newCommit.getFiles().put(path, newFile);
        });
    }

    private void applyStagedChanges(StagingArea staging, Commit newCommit, String parentId) {

        staging.forEachEntry((path, entry) -> {

            if (entry.getType() == StagingArea.ChangeType.DELETED) {
                newCommit.getFiles().remove(path);

            } else {

                TrackedFile oldFile = newCommit.getFiles().get(path);

                if (oldFile != null && oldFile.getHash().equals(entry.getHash())) return;

                TrackedFile newFile = new TrackedFile(path, entry.getHash(), null);
                newCommit.getFiles().put(path, newFile);
            }
        });
    }
}
