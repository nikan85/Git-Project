package service;

import algorithms.Hasher;
import core.*;
import datastructures.MyArrayList;
import datastructures.MyHashMap;
import exceptions.*;

import java.nio.charset.StandardCharsets;

public class MergeService {

    private Repository repository;
    private Config config;
    private RepositoryStorageInterface storage;
    private Hasher hasher;

    public MergeService(Repository repository, Config config, RepositoryStorageInterface storage, Hasher hasher) {
        this.repository = repository;
        this.config = config;
        this.storage = storage;
        this.hasher = hasher;
    }

    public String merge(String sourceBranchName) {

        if(repository.isDetachedHead()) {
            throw new DetachedHeadException();
        }

        if (!config.isRegistered()) {
            throw new UserNotRegisteredException();
        }

        if (storage.loadMergeState() != null) {
            throw new MergeInProgressException();
        }

        if(!repository.getStagingArea().isEmpty()) {
            throw new UncommittedChangesException();
        }

        String targetBranchName = repository.getHeadBranch();

        if(targetBranchName.equals(sourceBranchName)){
            throw new MergeConflictException("Cannot merge a branch into itself.");
        }

        Branch sourceBranch = repository.getBranches().getBranch(sourceBranchName);

        if (sourceBranch == null) {
            throw new BranchNotFoundException(sourceBranchName);
        }

        Branch targetBranch = repository.getBranches().getBranch(targetBranchName);

        String sourceCommitId = sourceBranch.getLatestCommitId();
        String targetCommitId = targetBranch.getLatestCommitId();

        if (sourceCommitId == null || targetCommitId == null) {
            throw new CommitNotFoundException("Both branches must have at least one commit.");
        }

        Commit sourceCommit = repository.getCommit(sourceCommitId);
        Commit targetCommit = repository.getCommit(targetCommitId);

        if (sourceCommit == null || targetCommit == null) {
            throw new CommitNotFoundException("Branch HEAD commit was not found.");
        }

        ensureWorkingAreaClean(targetCommit);

        Commit baseCommit = findLCA(sourceCommitId, targetCommitId);
        if (baseCommit == null) {
            throw new MergeConflictException("No common ancestor was found.");
        }

        if (baseCommit.getCommitId().equals(sourceCommitId)) {
            return "Already up to date.";
        }

        MergeState mergeState = new MergeState(sourceBranchName, targetBranchName, sourceCommitId, targetCommitId);

        MyHashMap<String, Boolean> processed = new MyHashMap<>();

        baseCommit.getFiles().forEachInOrder((path, baseFile) -> {

            TrackedFile sourceFile = sourceCommit.getFiles().get(path);

            if (sourceFile == null || !sourceFile.getHash().equals(baseFile.getHash())) {
                processFile(path, baseCommit, sourceCommit, targetCommit, mergeState);

                processed.put(path, true);
            }
        });

        sourceCommit.getFiles().forEachInOrder((path, sourceFile) -> {

            if (!processed.containsKey(path) &&
                    !baseCommit.getFiles().containsKey(path)) {

                processFile(path, baseCommit, sourceCommit, targetCommit, mergeState);

                processed.put(path, true);
            }
        });

        storage.saveStaging(repository.getStagingArea());

        if (mergeState.getConflictCount() > 0) {

            storage.saveMergeState(mergeState);

            return buildConflictMessage(mergeState);
        }

        createMergeCommit(sourceBranchName, targetBranchName);

        return "Merge completed successfully.";
    }

    private void processFile(String path, Commit baseCommit, Commit sourceCommit, Commit targetCommit, MergeState mergeState) {

        TrackedFile baseFile = baseCommit.getFiles().get(path);
        TrackedFile sourceFile = sourceCommit.getFiles().get(path);
        TrackedFile targetFile = targetCommit.getFiles().get(path);

        boolean targetUnchanged = sameFile(baseFile, targetFile);
        boolean sameResult = sameFile(sourceFile, targetFile);

        if (targetUnchanged) {
            applyFileFromSource(path, sourceCommit, sourceFile, targetFile);

            return;
        }

        if (sameResult) return;

        String oursContent = readFileContent(targetCommit, targetFile, path);
        String theirsContent = readFileContent(sourceCommit, sourceFile, path);

        boolean oursDeleted = targetFile == null;
        boolean theirsDeleted = sourceFile == null;

        Conflict conflict = new Conflict(path, oursContent, theirsContent, oursDeleted, theirsDeleted);

        mergeState.addConflict(conflict);

        String conflictContent =
                "<<<<<<< ours\n" +
                        oursContent +
                        (oursContent.endsWith("\n") || oursContent.isEmpty()
                                ? "" : "\n") +
                        "=======\n" +
                        theirsContent +
                        (theirsContent.endsWith("\n") || theirsContent.isEmpty()
                                ? "" : "\n") +
                        ">>>>>>> theirs\n";

        storage.writeWorkingFile(path, conflictContent.getBytes(StandardCharsets.UTF_8));
    }
    private boolean sameFile(TrackedFile first, TrackedFile second) {

        if (first == null && second == null) {
            return true;
        }

        if (first == null || second == null) {
            return false;
        }

        return first.getHash().equals(second.getHash());
    }
    private void applyFileFromSource(String path, Commit sourceCommit, TrackedFile sourceFile, TrackedFile targetFile) {

        StagingArea staging = repository.getStagingArea();

        if (sourceFile == null) {
            storage.deleteWorkingFile(path);
            staging.stage(path, StagingArea.ChangeType.DELETED, null);
            storage.deleteStagedFile(path);

            return;
        }

        byte[] content = storage.readCommitFile(sourceCommit, path);
        storage.writeWorkingFile(path, content);

        StagingArea.ChangeType type = targetFile == null ? StagingArea.ChangeType.ADDED : StagingArea.ChangeType.MODIFIED;

        staging.stage(path, type, sourceFile.getHash());

        storage.saveStagedFile(path);
    }
    private String readFileContent(Commit commit, TrackedFile file, String path) {

        if (file == null) return "";

        byte[] content = storage.readCommitFile(commit, path);

        return new String(content, StandardCharsets.UTF_8);
    }
    private Commit findLCA(String sourceCommitId, String targetCommitId) {

        MyHashMap<String, Boolean> ancestors = new MyHashMap<>();

        String currentId = targetCommitId;

        while (currentId != null) {

            ancestors.put(currentId, true);

            Commit current = repository.getCommit(currentId);

            if (current == null) {
                break;
            }

            currentId = current.getParentHash();
        }

        currentId = sourceCommitId;

        while (currentId != null) {

            if (ancestors.containsKey(currentId)) {
                return repository.getCommit(currentId);
            }

            Commit current = repository.getCommit(currentId);

            if (current == null) break;

            currentId = current.getParentHash();
        }

        return null;
    }
    private void ensureWorkingAreaClean(Commit headCommit) {

        if (!repository.getStagingArea().isEmpty()) {
            throw new UncommittedChangesException();
        }

        final boolean[] dirty = {false};

        var workingFiles = storage.getWorkingFiles(".");

        for (int i = 0; i < workingFiles.size(); i++) {

            String path = workingFiles.get(i);

            if (!headCommit.getFiles().containsKey(path)) {
                dirty[0] = true;
                break;
            }

            byte[] content = storage.readWorkingFile(path);
            String currentHash = hasher.hashBlob(content);

            TrackedFile trackedFile = headCommit.getFiles().get(path);

            if (!currentHash.equals(trackedFile.getHash())) {
                dirty[0] = true;
                break;
            }
        }
        headCommit.getFiles().forEachInOrder((path, file) -> {

            if (!storage.workingFileExists(path)) {
                dirty[0] = true;
            }
        });

        if (dirty[0]) {
            throw new UncommittedChangesException();
        }
    }

    public String resolve(String path, String mode) {

        MergeState state = storage.loadMergeState();

        if (state == null) {
            throw new MergeConflictException("There is no merge in progress.");
        }

        Conflict conflict = state.getConflict(path);

        if (conflict == null) {
            throw new MergeConflictException("This file has no conflict: " + path);
        }

        if (conflict.isResolved()) {
            throw new MergeConflictException("This conflict is already resolved.");
        }

        if (mode.equals("ours")) {

            applyResolvedVersion(path, conflict.getOursContent(), conflict.isOursDeleted(), state.getTargetCommitId());

        } else if (mode.equals("theirs")) {

            applyResolvedVersion(path, conflict.getTheirsContent(), conflict.isTheirsDeleted(), state.getTargetCommitId());

        } else if (mode.equals("manual")) {

            if (!storage.workingFileExists(path)) {
                stageResolvedDeletion(path);
            } else {

                String content = new String(storage.readWorkingFile(path), StandardCharsets.UTF_8);

                if (containsConflictMarkers(content)) {
                    throw new MergeConflictException("Conflict markers still exist in the file.");
                }

                stageResolvedContent(path, content);
            }

        } else {
            throw new MergeConflictException("Resolve mode must be ours, theirs or manual.");
        }

        conflict.setResolved(true);

        if (state.areAllConflictsResolved()) {

            createMergeCommit(state.getSourceBranch(), state.getTargetBranch());

            return "All conflicts resolved. Merge commit created.";
        }

        storage.saveMergeState(state);
        storage.saveStaging(repository.getStagingArea());

        return "Resolved: " + path;
    }
    private void applyResolvedVersion(String path, String content, boolean deleted, String targetCommitId) {

        if (deleted) {
            storage.deleteWorkingFile(path);
            stageResolvedDeletion(path);
        } else {
            storage.writeWorkingFile(path, content.getBytes(StandardCharsets.UTF_8));

            stageResolvedContent(path, content);
        }
    }
    private void stageResolvedDeletion(String path) {

        repository.getStagingArea().stage(path, StagingArea.ChangeType.DELETED, null);

        storage.deleteStagedFile(path);
    }
    private void stageResolvedContent(String path, String content) {
        String hash = hasher.hashBlob(content);

        Commit targetCommit = repository.getCommit(repository.getHeadBranch() == null ? null : repository.getBranches().getBranch(repository.getHeadBranch()).getLatestCommitId());

        boolean existed = targetCommit != null && targetCommit.getFiles().containsKey(path);

        repository.getStagingArea().stage(
                path,
                existed
                        ? StagingArea.ChangeType.MODIFIED
                        : StagingArea.ChangeType.ADDED,
                hash
        );

        storage.saveStagedFile(path);
    }
    private boolean containsConflictMarkers(String content) {

        return content.contains("<<<<<<< ours") ||
                content.contains("=======") ||
                content.contains(">>>>>>> theirs");
    }
    private void createMergeCommit(String sourceBranchName, String targetBranchName) {

        Branch targetBranch = repository.getBranches().getBranch(targetBranchName);
        String parentId = targetBranch.getLatestCommitId();
        Commit parentCommit = repository.getCommit(parentId);
        StagingArea staging = repository.getStagingArea();

        Commit newCommit = new Commit(
                null,
                parentId,
                config.getUserName(),
                config.getUserEmail(),
                System.currentTimeMillis(),
                "Merge branch '" + sourceBranchName +
                        "' into '" + targetBranchName + "'"
        );

        parentCommit.getFiles().forEachInOrder((path, file) -> {

            String sourceId = file.hasSourceCommit() ? file.getSourceCommitId() : parentId;
            newCommit.getFiles().put(path, new TrackedFile(path, file.getHash(), sourceId));
        });

        staging.forEachEntry((path, entry) -> {

            if (entry.getType() == StagingArea.ChangeType.DELETED) {
                newCommit.getFiles().remove(path);
            } else {
                newCommit.getFiles().put(path, new TrackedFile(path, entry.getHash(), null));
            }
        });

        String[] paths = new String[newCommit.getFiles().size()];
        String[] hashes = new String[newCommit.getFiles().size()];

        final int[] index = {0};

        newCommit.getFiles().forEachInOrder((path, file) -> {
            paths[index[0]] = path;
            hashes[index[0]] = file.getHash();
            index[0]++;
        });

        long timestamp = newCommit.getTimestamp();

        String message = newCommit.getMessage();

        String commitId = hasher.hashCommit(parentId, paths, hashes, timestamp, config.getUserName(), config.getUserEmail(), message);

        Commit mergeCommit = new Commit(commitId, parentId, config.getUserName(), config.getUserEmail(), timestamp, message);

        newCommit.getFiles().forEachInOrder((path, file) -> {
            mergeCommit.getFiles().put(path, file);
        });

        storage.saveCommit(mergeCommit);
        repository.addCommit(mergeCommit);

        UndoEntry undoEntry = new UndoEntry(targetBranchName, parentId);
        repository.getUndoStack().push(undoEntry);
        storage.saveUndoStack(repository.getUndoStack());

        targetBranch.addCommit(commitId);
        repository.getRefs().update(targetBranchName, commitId);

        staging.clear();

        storage.saveBranches(repository.getBranches());
        storage.saveStaging(staging);
        storage.clearStagingFiles();
        storage.clearMergeState();
    }
    private String buildConflictMessage(MergeState state) {

        StringBuilder result = new StringBuilder();

        result.append("Merge stopped. Conflicts:\n");

        for (int i = 0; i < state.getConflicts().size(); i++) {
            result.append("- ")
                    .append(state.getConflicts().get(i).getFilePath())
                    .append("\n");
        }

        return result.toString();
    }

    public void abort() {

        MergeState state = storage.loadMergeState();
        if (state == null) {
            throw new MergeConflictException("There is no merge in progress.");
        }

        Commit targetCommit = repository.getCommit(state.getTargetCommitId());

        if (targetCommit == null) {
            throw new CommitNotFoundException(state.getTargetCommitId());
        }

        MyArrayList<String> workingFiles = storage.getWorkingFiles(".");

        for (int i = 0; i < workingFiles.size(); i++) {
            storage.deleteWorkingFile(workingFiles.get(i));
        }

        storage.restoreWorkingArea(null, targetCommit);

        repository.getStagingArea().clear();

        storage.saveStaging(repository.getStagingArea());
        storage.clearStagingFiles();
        storage.clearMergeState();
    }
}
