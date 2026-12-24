package service;

import algorithms.DiffEngine;
import algorithms.Hasher;
import core.*;
import datastructures.MyArrayList;
import exceptions.BranchNotFoundException;
import exceptions.CommitNotFoundException;
import exceptions.VcsException;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

public class WorkspaceService {

    private Repository repository;
    private RepositoryStorageInterface storage;
    private Hasher hasher;
    private DiffEngine diffEngine = new DiffEngine();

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

    public String listFiles() {
        Commit headCommit = getHeadCommit();
        StagingArea staging = repository.getStagingArea();

        MyArrayList<String> paths = new MyArrayList<>();

        if (headCommit != null) {
            headCommit.getFiles().forEachInOrder((path, file) ->
                    paths.add(path)
            );
        }

        staging.forEachEntry((path, entry) -> {
            int index = findPathIndex(paths, path);

            if (entry.getType() == StagingArea.ChangeType.DELETED) {
                if (index >= 0) {
                    paths.remove(index);
                }
            } else if (index < 0) {
                paths.add(path);
            }
        });

        if (paths.isEmpty()) {
            return "No tracked files.";
        }

        StringBuilder result = new StringBuilder();

        for (int i = 0; i < paths.size(); i++) {
            result.append(paths.get(i)).append('\n');
        }

        return result.toString().trim();
    }

    public String status() {
        Commit headCommit = getHeadCommit();
        StagingArea staging = repository.getStagingArea();

        MyArrayList<String> staged = new MyArrayList<>();
        MyArrayList<String> modified = new MyArrayList<>();
        MyArrayList<String> deleted = new MyArrayList<>();
        MyArrayList<String> untracked = new MyArrayList<>();

        staging.forEachEntry((path, entry) -> {
            staged.add(entry.getType().name() + ": " + path);
        });

        MyArrayList<String> workingFiles = storage.getWorkingFiles(".");

        for (int i = 0; i < workingFiles.size(); i++) {
            String path = workingFiles.get(i);

            StagingArea.StagedEntry entry = staging.get(path);

            TrackedFile headFile = headCommit == null ? null : headCommit.getFiles().get(path);

            if (entry == null && headFile == null) {
                untracked.add(path);
                continue;
            }

            if (entry != null && entry.getType() == StagingArea.ChangeType.DELETED) {
                untracked.add(path);
                continue;
            }
            String referenceHash;

            if (entry != null) {
                referenceHash = entry.getHash();
            } else {
                referenceHash = headFile.getHash();
            }

            String workingHash = hasher.hashBlob(storage.readWorkingFile(path));

            if (!workingHash.equals(referenceHash)) {
                modified.add(path);
            }
        }

        if (headCommit != null) {
            headCommit.getFiles().forEachInOrder((path, file) -> {
                StagingArea.StagedEntry entry = staging.get(path);

                if (entry != null && entry.getType() == StagingArea.ChangeType.DELETED) {
                    return;
                }

                if (!storage.workingFileExists(path)) {
                    deleted.add(path);
                }
            });
        }

        staging.forEachEntry((path, entry) -> {
            if (entry.getType() != StagingArea.ChangeType.DELETED && !storage.workingFileExists(path) && !contains(deleted, path)) {

                deleted.add(path);
            }
        });

        StringBuilder result = new StringBuilder();

        result.append("On branch ");

        if (repository.isDetachedHead()) {
            result.append(repository.getDetachedHeadCommitId());
        } else {
            result.append(repository.getHeadBranch());
        }

        result.append('\n');

        MergeState mergeState = storage.loadMergeState();

        if (mergeState != null) {
            result.append("Merge in progress: ")
                    .append(mergeState.getSourceBranch())
                    .append(" into ")
                    .append(mergeState.getTargetBranch())
                    .append('\n');

            result.append("Unresolved conflicts:\n");

            boolean hasUnresolvedConflict = false;

            for (int i = 0; i < mergeState.getConflicts().size(); i++) {
                Conflict conflict = mergeState.getConflicts().get(i);

                if (!conflict.isResolved()) {
                    result.append("  ").append(conflict.getFilePath()).append('\n');

                    hasUnresolvedConflict = true;
                }
            }

            if (!hasUnresolvedConflict) {
                result.append("  (none)\n");
            }
        }

        appendSection(result, "Staged", staged);
        appendSection(result, "Modified", modified);
        appendSection(result, "Deleted", deleted);
        appendSection(result, "Untracked", untracked);

        if (staged.isEmpty() && modified.isEmpty() && deleted.isEmpty() && untracked.isEmpty()) {
            result.append("Working tree clean.\n");
        }

        return result.toString().trim();
    }

    public void restore(String path, boolean stagedOnly) {
        if (path == null || path.trim().isEmpty()) {
            throw new VcsException("Path cannot be empty.");
        }

        String filePath = normalizePath(path);

        if (filePath.equals(".")) {
            throw new VcsException("Restore requires a file path.");
        }

        StagingArea staging = repository.getStagingArea();

        StagingArea.StagedEntry entry = staging.get(filePath);

        if (stagedOnly) {
            if (entry == null) {
                throw new VcsException("File is not staged: " + filePath);
            }

            staging.remove(filePath);
            storage.deleteStagedFile(filePath);
            storage.saveStaging(staging);

            return;
        }

        if (entry != null) {

            if (entry.getType() == StagingArea.ChangeType.DELETED) {
                if (storage.workingFileExists(filePath)) {
                    storage.deleteWorkingFile(filePath);
                }

                return;
            }

            byte[] content = storage.readStagedFile(filePath);

            storage.writeWorkingFile(filePath, content);

            return;
        }

        Commit headCommit = getHeadCommit();

        TrackedFile headFile = headCommit == null ? null : headCommit.getFiles().get(filePath);

        if (headFile == null) {
            throw new VcsException("File is not tracked: " + filePath);
        }

        byte[] content = storage.readCommitFile(headCommit, filePath);

        storage.writeWorkingFile(filePath, content);
    }

    public String diff(boolean stagedOnly, String path) {

        Commit headCommit = getHeadCommit();
        StagingArea staging = repository.getStagingArea();

        String selectedPath = path == null ? "." : normalizePath(path);

        MyArrayList<String> paths = new MyArrayList<>();

        if (!stagedOnly) {
            MyArrayList<String> workingFiles = storage.getWorkingFiles(selectedPath);

            for (int i = 0; i < workingFiles.size(); i++) {
                String filePath = workingFiles.get(i);

                if (!contains(paths, filePath)) {
                    paths.add(filePath);
                }
            }
        }
        staging.forEachEntry((filePath, entry) -> {
            if (matchesPath(selectedPath, filePath) && !contains(paths, filePath)) {
                paths.add(filePath);
            }
        });

        if (headCommit != null) {
            headCommit.getFiles().forEachInOrder((filePath, file) -> {
                if (matchesPath(selectedPath, filePath) && !contains(paths, filePath)) {
                    paths.add(filePath);
                }
            });
        }

        StringBuilder result = new StringBuilder();

        for (int i = 0; i < paths.size(); i++) {

            String filePath = paths.get(i);

            StagingArea.StagedEntry entry = staging.get(filePath);
            TrackedFile headFile = headCommit == null ? null : headCommit.getFiles().get(filePath);

            byte[] oldBytes;
            byte[] newBytes;
            boolean oldExists;
            boolean newExists;

            if (stagedOnly) {
                oldExists = headFile != null;

                oldBytes = oldExists ? storage.readCommitFile(headCommit, filePath) : new byte[0];

                newExists = entry == null ? oldExists : entry.getType() != StagingArea.ChangeType.DELETED;

                if (entry == null) {
                    newBytes = oldBytes;
                } else if (newExists) {
                    newBytes = storage.readStagedFile(filePath);
                } else {
                    newBytes = new byte[0];
                }

            } else {

                if (entry != null) {
                    oldExists = entry.getType() != StagingArea.ChangeType.DELETED;

                    oldBytes = oldExists ? storage.readStagedFile(filePath) : new byte[0];

                } else {
                    oldExists = headFile != null;

                    oldBytes = oldExists ? storage.readCommitFile(headCommit, filePath) : new byte[0];
                }

                newExists = storage.workingFileExists(filePath);

                newBytes = newExists ? storage.readWorkingFile(filePath) : new byte[0];
            }

            if (oldExists == newExists && (!oldExists || Arrays.equals(oldBytes, newBytes))) {
                continue;
            }

            String changeType;

            if (!oldExists) {
                changeType = "ADDED";
            } else if (!newExists) {
                changeType = "DELETED";
            } else {
                changeType = "MODIFIED";
            }

            result.append(changeType).append(": ").append(filePath).append("\n");

            String oldContent = new String(oldBytes, StandardCharsets.UTF_8);
            String newContent = new String(newBytes, StandardCharsets.UTF_8);

            result.append(diffEngine.diff(oldContent, newContent)).append("\n\n");
        }

        if (result.length() == 0) {
            return "No differences found.";
        }

        return result.toString().trim();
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
        return selectedPath.equals(".")
                || filePath.equals(selectedPath)
                || filePath.startsWith(selectedPath + "/");
    }

    private int findPathIndex(MyArrayList<String> paths, String path) {
        for (int i = 0; i < paths.size(); i++) {
            if (paths.get(i).equals(path)) {
                return i;
            }
        }

        return -1;
    }

    private boolean contains(MyArrayList<String> paths, String path) {
        return findPathIndex(paths, path) >= 0;
    }

    private void appendSection(StringBuilder result, String title, MyArrayList<String> items) {
        result.append(title).append(":\n");

        if (items.isEmpty()) {
            result.append("  (none)\n");
        } else {
            for (int i = 0; i < items.size(); i++) {
                result.append("  ").append(items.get(i)).append('\n');
            }
        }
    }
}
