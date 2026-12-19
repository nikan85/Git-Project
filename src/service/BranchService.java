package service;

import algorithms.Hasher;
import core.Branch;
import core.Commit;
import core.Repository;
import core.TrackedFile;
import exceptions.*;

public class BranchService {

    private Repository repository;
    private RepositoryStorageInterface storage;
    private Hasher hasher;

    public BranchService(Repository repository, RepositoryStorageInterface storage, Hasher hasher) {
        this.repository = repository;
        this.storage = storage;
        this.hasher = hasher;
    }

    public void createBranch(String branchName) {
        if(branchName == null || !branchName.matches("[a-zA-Z0-9_-]+")) {
            throw new InvalidBranchNameException(branchName);
        }

        if (repository.isDetachedHead()) {
            throw new DetachedHeadException();
        }

        if (repository.getBranches().contains(branchName)) {
            throw new VcsException("Branch already exists: " + branchName);
        }

        Branch parent = repository.getBranches().getBranch(repository.getHeadBranch());
        if(parent == null) {
            throw new BranchNotFoundException(repository.getHeadBranch());
        }

        String forkCommitId = parent.getLatestCommitId();
        if (forkCommitId == null) {
            throw new VcsException("Cannot create a branch before the first commit.");
        }

        Branch newBranch = new Branch(branchName, forkCommitId);
        repository.getBranches().addBranch(parent.getName(), newBranch);

        repository.getRefs().update(branchName, forkCommitId);
        storage.saveBranches(repository.getBranches());
    }

    public String listBranches() {
        StringBuilder result = new StringBuilder();

        repository.getBranches().forEachBranch(branch -> {

            if (result.length() > 0) {
                result.append("\n");
            }

            if (!repository.isDetachedHead()
                    && branch.getName().equals(repository.getHeadBranch())) {

                result.append("* ");

            } else {
                result.append("  ");
            }

            result.append(branch.getName());
        });

        if (repository.isDetachedHead()) {
            result.append("\nHEAD is detached at ").append(repository.getDetachedHeadCommitId());
        }

        return result.toString();
    }

    public void checkout(String target) {
        if (target == null || target.trim().isEmpty()) {
            throw new VcsException("Checkout target cannot be empty.");
        }

        target = target.trim();

        Branch targetBranch = repository.getBranches().getBranch(target);

        Commit targetCommit;
        String targetBranchName = null;

        if (targetBranch != null) {

            targetBranchName = targetBranch.getName();

            if (!repository.isDetachedHead() && targetBranchName.equals(repository.getHeadBranch())) {
                return;
            }

            String commitId = targetBranch.getLatestCommitId();

            targetCommit = commitId == null ? null : repository.getCommit(commitId);

            if (commitId != null && targetCommit == null) {
                throw new CommitNotFoundException(commitId);
            }

        } else {

            targetCommit = repository.getCommit(target);
            if (targetCommit == null) {
                throw new CommitNotFoundException(target);
            }

            if (repository.isDetachedHead() && target.equals(repository.getDetachedHeadCommitId())) {
                return;
            }
        }

        checkCheckoutAllowed();

        Commit currentCommit = getHeadCommit();
        storage.restoreWorkingArea(currentCommit, targetCommit);

        if (targetBranchName != null) {
            repository.setHeadBranch(targetBranchName);
        } else {
            repository.setDetachedHead(targetCommit.getCommitId());
        }

        storage.saveHead(repository);
    }

    private void checkCheckoutAllowed() {
        if (storage.loadMergeState() != null) {
            throw new MergeInProgressException();
        }

        if (!repository.getStagingArea().isEmpty()) {
            throw new UncommittedChangesException();
        }

        Commit headCommit = getHeadCommit();

        datastructures.MyArrayList<String> workingFiles = storage.getWorkingFiles(".");

        int trackedCount = headCommit == null ? 0 : headCommit.getFiles().size();

        if (workingFiles.size() != trackedCount) {
            throw new UncommittedChangesException();
        }

        for (int i = 0; i < workingFiles.size(); i++) {

            String path = workingFiles.get(i);

            if (headCommit == null) {
                throw new UncommittedChangesException();
            }

            TrackedFile trackedFile = headCommit.getFiles().get(path);

            if (trackedFile == null) {
                throw new UncommittedChangesException();
            }

            byte[] content = storage.readWorkingFile(path);

            String currentHash = hasher.hashBlob(content);

            if (!currentHash.equals(trackedFile.getHash())) {
                throw new UncommittedChangesException();
            }
        }
    }

    private Commit getHeadCommit() {
        String commitId;

        if (repository.isDetachedHead()) {

            commitId = repository.getDetachedHeadCommitId();

        } else {

            Branch branch = repository.getBranches().getBranch(repository.getHeadBranch());

            if (branch == null) {
                throw new BranchNotFoundException(repository.getHeadBranch());
            }

            commitId = branch.getLatestCommitId();
        }

        if (commitId == null) return null;

        Commit commit = repository.getCommit(commitId);

        if (commit == null) {
            throw new CommitNotFoundException(commitId);
        }

        return commit;
    }
}
