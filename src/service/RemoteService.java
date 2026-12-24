package service;

import algorithms.Hasher;
import core.*;
import datastructures.MyArrayList;
import exceptions.*;

import java.nio.file.Paths;

public class RemoteService {

    private Repository repository;
    private Config config;
    private RepositoryStorageInterface storage;
    private Hasher hasher;

    public RemoteService(Repository repository, Config config, RepositoryStorageInterface storage, Hasher hasher) {
        this.repository = repository;
        this.config = config;
        this.storage = storage;
        this.hasher = hasher;
    }

    public void remote(String remotePath) {

        if (remotePath == null || remotePath.trim().isEmpty()) {
            throw new RemoteException("Remote path cannot be empty.");
        }

        config.setRemotePath(Paths.get(remotePath).toAbsolutePath().normalize().toString());
        storage.saveConfig(config);
    }
    private RepositoryStorageInterface getRemoteStorage() {

        if (!config.hasRemote()) {
            throw new RemoteException("Remote repository is not configured.");
        }

        RepositoryStorageInterface remoteStorage = storage.openAt(config.getRemotePath());

        return remoteStorage;
    }

    public Repository cloneRepository(String remotePath, String localPath) {

        if (remotePath == null || remotePath.trim().isEmpty()
                || localPath == null || localPath.trim().isEmpty()) {
            throw new RemoteException("Clone paths cannot be empty.");
        }

        RepositoryStorageInterface remoteStorage =
                storage.openAt(remotePath);

        if (!remoteStorage.isInitialized()) {
            throw new RemoteException("Remote repository does not exist.");
        }

        RepositoryStorageInterface localStorage =
                storage.openAt(localPath);

        if (localStorage.isInitialized()) {
            throw new RemoteException("Destination is already a repository.");
        }

        localStorage.copyRepositoryFrom(remoteStorage);

        Repository clonedRepository = localStorage.loadRepository();

        Branch mainBranch = clonedRepository.getBranches().getBranch("main");

        if (mainBranch == null) {
            throw new RemoteException("Remote repository has no main branch.");
        }

        String mainHead = mainBranch.getLatestCommitId();

        if (mainHead != null) {

            Commit mainCommit = clonedRepository.getCommit(mainHead);

            if (mainCommit == null) {
                throw new CommitNotFoundException(mainHead);
            }

            localStorage.restoreWorkingArea(null, mainCommit);
        }

        Config clonedConfig = new Config(config.getUserName(), config.getUserEmail(), Paths.get(remotePath).toAbsolutePath().normalize().toString());

        localStorage.saveConfig(clonedConfig);

        return clonedRepository;
    }

    public void push(String branchName) {

        if (repository.isDetachedHead()) {
            throw new DetachedHeadException();
        }

        if (branchName == null || branchName.trim().isEmpty()) {
            throw new BranchNotFoundException("Branch name cannot be empty.");
        }

        if (storage.loadMergeState() != null) {
            throw new MergeInProgressException();
        }

        if (!repository.getStagingArea().isEmpty()) {
            throw new UncommittedChangesException();
        }

        ensureWorkingAreaClean();

        Branch localBranch = repository.getBranches().getBranch(branchName);

        if (localBranch == null) {
            throw new BranchNotFoundException(branchName);
        }

        String localHead = localBranch.getLatestCommitId();

        if (localHead == null) {
            throw new RemoteException("Branch has no commits.");
        }

        RepositoryStorageInterface remoteStorage = getRemoteStorage();
        if (!remoteStorage.isInitialized()) {
            remoteStorage.initRepository();
        }

        Repository remoteRepository = remoteStorage.loadRepository();

        Branch remoteBranch = remoteRepository.getBranches().getBranch(branchName);

        String remoteHead;

        if (remoteBranch != null) {
            remoteHead = remoteBranch.getLatestCommitId();
        } else {
            remoteHead = localBranch.getForkCommitId();
        }

        MyArrayList<Commit> newCommits = new MyArrayList<>();

        String currentId = localHead;

        while (currentId != null && !remoteRepository.getCommits().containsKey(currentId)) {

            Commit commit = repository.getCommit(currentId);

            if (commit == null) {
                throw new CommitNotFoundException(currentId);
            }

            newCommits.add(commit);
            currentId = commit.getParentHash();
        }

        if (remoteHead != null && !remoteHead.equals(currentId)) {
            throw new RemoteException("Push rejected. Remote branch contains commits not present in local history.");
        }

        if (remoteHead != null
                && !remoteRepository.getCommits().containsKey(remoteHead)) {
            throw new RemoteException("Remote branch points to an invalid commit.");
        }

        for (int i = newCommits.size() - 1; i >= 0; i--) {

            Commit commit = newCommits.get(i);

            remoteStorage.copyCommitFrom(storage, commit.getCommitId());

            remoteRepository.addCommit(commit);
        }

        Branch parent = repository.getBranches().getParentBranch(branchName);

        String parentName = parent == null ? null : parent.getName();

        if (parentName != null && !remoteRepository.getBranches().contains(parentName)) {
            throw new RemoteException("Parent branch must be pushed before this branch.");
        }

        remoteStorage.saveBranch(localBranch, parentName);

        System.out.println("Push completed successfully.");
    }

    public void pull(String branchName) {

        if (repository.isDetachedHead()) {
            throw new DetachedHeadException();
        }

        if (branchName == null || branchName.trim().isEmpty()) {
            throw new BranchNotFoundException("Branch name cannot be empty.");
        }

        if (storage.loadMergeState() != null) {
            throw new MergeInProgressException();
        }

        if (!repository.getStagingArea().isEmpty()) {
            throw new UncommittedChangesException();
        }

        ensureWorkingAreaClean();

        RepositoryStorageInterface remoteStorage = getRemoteStorage();

        if (!remoteStorage.isInitialized()) {
            throw new RemoteException("Remote repository does not exist.");
        }

        Repository remoteRepository = remoteStorage.loadRepository();

        Branch remoteBranch = remoteRepository.getBranches().getBranch(branchName);

        if (remoteBranch == null) {
            throw new BranchNotFoundException(branchName);
        }

        Branch localBranch = repository.getBranches().getBranch(branchName);

        String remoteHead = remoteBranch.getLatestCommitId();

        if (remoteHead == null) {
            throw new RemoteException("Remote branch has no commits.");
        }

        String localHead = localBranch == null ? null : localBranch.getLatestCommitId();

        if (localHead != null && !isAncestor(localHead, remoteHead, remoteRepository)) {

            throw new RemoteException("Pull rejected. Local branch contains unpushed commits.");
        }

        remoteRepository.getCommits().forEachInOrder((id, commit) -> {

            if (!repository.getCommits().containsKey(id)) {

                storage.copyCommitFrom(remoteStorage, id);

                repository.addCommit(commit);
            }
        });

        if (localBranch == null) {

            Branch remoteParent = remoteRepository.getBranches().getParentBranch(branchName);

            String parentName = remoteParent == null ? null : remoteParent.getName();

            Branch newBranch = new Branch(remoteBranch.getName(), remoteBranch.getForkCommitId(), remoteBranch.getHeadCommitId());

            for (int i = 0; i < remoteBranch.getCommits().size(); i++) {
                newBranch.addCommit(remoteBranch.getCommits().get(i));
            }

            newBranch.setHeadCommitId(remoteBranch.getHeadCommitId());

            if (parentName == null) {

                if (repository.getBranches().isEmpty()) {
                    repository.getBranches().addRoot(newBranch);
                } else {
                    throw new RemoteException("Cannot add another root branch.");
                }

            } else {

                if (!repository.getBranches().contains(parentName)) {
                    throw new RemoteException("Parent branch does not exist locally: " + parentName);
                }

                repository.getBranches().addBranch(parentName, newBranch);
            }

            localBranch = newBranch;

        } else {

            for (int i = 0; i < remoteBranch.getCommits().size(); i++) {

                String commitId = remoteBranch.getCommits().get(i);

                if (!localBranch.hasCommit(commitId)) {
                    localBranch.addCommit(commitId);
                }
            }

            localBranch.setHeadCommitId(remoteHead);
        }

        if (localBranch != null && localHead != null && !localHead.equals(remoteHead)) {

            UndoEntry undoEntry = new UndoEntry(branchName, localHead);

            repository.getUndoStack().push(undoEntry);
            storage.saveUndoStack(repository.getUndoStack());
        }

        repository.getRefs().update(branchName, remoteHead);

        repository.getRefs().update(branchName, remoteHead);

        storage.saveBranches(repository.getBranches());

        if (branchName.equals(repository.getHeadBranch())) {

            Commit oldCommit = localHead == null ? null : repository.getCommit(localHead);

            Commit newCommit = repository.getCommit(remoteHead);

            storage.restoreWorkingArea(oldCommit, newCommit);
        }

        System.out.println("Pull completed successfully.");
    }

    public PullRequest createPullRequest(String sourceBranch, String targetBranch, String title) {

        if (title == null || title.trim().isEmpty()) {
            throw new RemoteException("Pull request title cannot be empty.");
        }

        if (sourceBranch == null || targetBranch == null
                || sourceBranch.equals(targetBranch)) {
            throw new RemoteException("Invalid source or target branch.");
        }

        RepositoryStorageInterface remoteStorage = getRemoteStorage();

        if (!remoteStorage.isInitialized()) {
            throw new RemoteException("Remote repository does not exist.");
        }

        Repository remoteRepository = remoteStorage.loadRepository();

        Branch source = remoteRepository.getBranches().getBranch(sourceBranch);

        Branch target = remoteRepository.getBranches().getBranch(targetBranch);

        if (source == null || target == null) {
            throw new BranchNotFoundException("Both branches must exist on remote.");
        }

        MyArrayList<PullRequest> requests = remoteStorage.loadPullRequests();

        int nextId = 1;

        for (int i = 0; i < requests.size(); i++) {

            PullRequest request = requests.get(i);

            if (request.getStatus() == PullRequest.Status.OPEN) {
                throw new RemoteException("Another OPEN pull request already exists.");
            }

            if (request.getId() >= nextId) {
                nextId = request.getId() + 1;
            }
        }

        String sourceHead = source.getLatestCommitId();
        String targetHead = target.getLatestCommitId();

        if (sourceHead == null || targetHead == null) {
            throw new RemoteException("Both branches must have commits.");
        }

        if (!isAncestor(targetHead, sourceHead, remoteRepository)) {
            throw new RemoteException("Pull request is not Fast-Forward.");
        }

        PullRequest request = new PullRequest(nextId, title.trim(), sourceBranch, targetBranch);

        remoteStorage.savePullRequest(request);

        return request;
    }

    public String listPullRequests() {

        RepositoryStorageInterface remoteStorage = getRemoteStorage();

        if (!remoteStorage.isInitialized()) {
            throw new RemoteException("Remote repository does not exist.");
        }

        MyArrayList<PullRequest> requests =
                remoteStorage.loadPullRequests();

        if (requests.isEmpty()) {
            return "No pull requests found.";
        }

        StringBuilder result = new StringBuilder();

        for (int i = 0; i < requests.size(); i++) {

            PullRequest request = requests.get(i);

            result.append("ID: ")
                    .append(request.getId())
                    .append("\n");

            result.append("Title: ")
                    .append(request.getTitle())
                    .append("\n");

            result.append("Source: ")
                    .append(request.getSourceBranch())
                    .append("\n");

            result.append("Target: ")
                    .append(request.getTargetBranch())
                    .append("\n");

            result.append("Status: ")
                    .append(request.getStatus())
                    .append("\n");

            result.append("-----------------------------\n");
        }

        return result.toString();
    }

    public void rejectPullRequest(int id) {

        RepositoryStorageInterface remoteStorage = getRemoteStorage();

        PullRequest request = findPullRequest(remoteStorage, id);

        if (request == null) {
            throw new RemoteException("Pull request not found: " + id);
        }

        if (request.getStatus() != PullRequest.Status.OPEN) {
            throw new RemoteException("Pull request is not OPEN.");
        }

        request.reject();

        remoteStorage.savePullRequest(request);
    }

    public void acceptPullRequest(int id) {

        RepositoryStorageInterface remoteStorage = getRemoteStorage();

        Repository remoteRepository = remoteStorage.loadRepository();

        PullRequest request = findPullRequest(remoteStorage, id);

        if (request == null) {
            throw new RemoteException("Pull request not found: " + id);
        }

        if (request.getStatus() != PullRequest.Status.OPEN) {
            throw new RemoteException("Pull request is not OPEN.");
        }

        Branch source = remoteRepository.getBranches().getBranch(request.getSourceBranch());

        Branch target = remoteRepository.getBranches().getBranch(request.getTargetBranch());

        if (source == null || target == null) {
            throw new BranchNotFoundException("Pull request branch not found.");
        }

        String sourceHead = source.getLatestCommitId();
        String targetHead = target.getLatestCommitId();

        if (sourceHead == null || targetHead == null || !isAncestor(targetHead, sourceHead, remoteRepository)) {

            throw new RemoteException("Pull request is no longer Fast-Forward.");
        }


        target.setHeadCommitId(sourceHead);

        Branch targetParent = remoteRepository.getBranches().getParentBranch(target.getName());

        String parentName = targetParent == null ? null : targetParent.getName();

        remoteStorage.saveBranch(target, parentName);

        request.merge();

        remoteStorage.savePullRequest(request);
    }

    private PullRequest findPullRequest(RepositoryStorageInterface remoteStorage, int id) {

        MyArrayList<PullRequest> requests = remoteStorage.loadPullRequests();

        for (int i = 0; i < requests.size(); i++) {
            if (requests.get(i).getId() == id) {
                return requests.get(i);
            }
        }

        return null;
    }

    private boolean isAncestor(String ancestorId, String descendantId, Repository targetRepository) {

        String currentId = descendantId;

        while (currentId != null) {

            if (currentId.equals(ancestorId)) {
                return true;
            }

            Commit commit = targetRepository.getCommit(currentId);

            if (commit == null) {
                return false;
            }

            currentId = commit.getParentHash();
        }

        return false;
    }

    private void ensureWorkingAreaClean() {

        if (!repository.getStagingArea().isEmpty()) {
            throw new UncommittedChangesException();
        }

        if (repository.isDetachedHead()) {
            throw new DetachedHeadException();
        }

        Branch branch = repository.getBranches().getBranch(repository.getHeadBranch());

        if (branch == null) {
            throw new BranchNotFoundException(repository.getHeadBranch());
        }

        String headId = branch.getLatestCommitId();

        Commit headCommit = headId == null ? null : repository.getCommit(headId);

        if (headId != null && headCommit == null) {
            throw new CommitNotFoundException(headId);
        }


        if (headCommit != null) {
            final boolean[] clean = {true};

            headCommit.getFiles().forEachInOrder((path, trackedFile) -> {

                if (!storage.workingFileExists(path)) {
                    clean[0] = false;
                    return;
                }

                byte[] content = storage.readWorkingFile(path);
                String currentHash = hasher.hashBlob(content);

                if (!currentHash.equals(trackedFile.getHash())) {
                    clean[0] = false;
                }
            });

            if (!clean[0]) {
                throw new UncommittedChangesException();
            }
        }

        MyArrayList<String> workingFiles = storage.getWorkingFiles(".");

        for (int i = 0; i < workingFiles.size(); i++) {

            String path = workingFiles.get(i);

            if (headCommit == null || !headCommit.getFiles().containsKey(path)) {
                throw new UncommittedChangesException();
            }
        }
    }
}
