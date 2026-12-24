package storage;

import core.*;
import datastructures.BranchTree;
import datastructures.MyArrayList;
import datastructures.MyStack;
import exceptions.StorageException;
import service.RepositoryStorageInterface;

import java.nio.file.Path;
import java.nio.file.Paths;

public class RepositoryStorage implements RepositoryStorageInterface {

    private final FileManager fileManager;
    private final Path workingArea;
    private final Path gitDirectory;

    public RepositoryStorage(Path workingArea) {
        this.fileManager = new FileManager();
        this.workingArea = workingArea.toAbsolutePath().normalize();
        this.gitDirectory = this.workingArea.resolve(".mygit");
    }

    public boolean isInitialized() {
        return fileManager.isDirectory(gitDirectory);
    }

    public void initRepository() {
        if(isInitialized()) {
            throw new StorageException("Repository is already initialized.");
        }

        fileManager.createDirectories(gitDirectory.resolve("commits"));
        fileManager.createDirectories(gitDirectory.resolve("staging/files"));
        fileManager.createDirectories(gitDirectory.resolve("refs/heads"));
        fileManager.createDirectories(gitDirectory.resolve("pull-requests"));

        fileManager.writeFile(gitDirectory.resolve("HEAD"), "ref: main");
        fileManager.writeFile(gitDirectory.resolve("config"), "");
        fileManager.writeFile(gitDirectory.resolve("staging/index"), "");

        fileManager.writeFile(gitDirectory.resolve("refs/heads/main"), "\n\n0\n");
    }

    public void saveConfig(Config config) {
        String content =
                nullToEmpty(config.getUserName()) + "\n" +
                nullToEmpty(config.getUserEmail()) + "\n" +
                nullToEmpty(config.getRemotePath());

        fileManager.writeFile(gitDirectory.resolve("config"), content);
    }

    public Config loadConfig() {
        Path path = gitDirectory.resolve("config");

        if(!fileManager.exists(path)) {
            return new Config();
        }

        String[] values = fileManager.readFile(path).split("\n", -1);

        String name = values.length > 0 ? emptyToNull(values[0]) : null;
        String email = values.length > 1 ? emptyToNull(values[1]) : null;
        String remote = values.length > 2 ? emptyToNull(values[2]) : null;

        return new Config(name, email, remote);
    }

    public void saveHead(Repository repository) {
        String content;

        if(repository.isDetachedHead()) {
            content = repository.getDetachedHeadCommitId();
        } else {
            content = "ref: " + repository.getHeadBranch();
        }

        fileManager.writeFile(gitDirectory.resolve("HEAD"), content == null ? "" : content);
    }

    public void saveCommit(Commit commit) {
        Path commitDirectory = gitDirectory.resolve("commits").resolve(commit.getCommitId());

        Path filesDirectory = commitDirectory.resolve("files");

        fileManager.createDirectories(filesDirectory);

        fileManager.writeFile(commitDirectory.resolve("commitId"), commit.getCommitId());
        fileManager.writeFile(commitDirectory.resolve("parentHash"), nullToEmpty(commit.getParentHash()));
        fileManager.writeFile(commitDirectory.resolve("authorName"), commit.getAuthorName());
        fileManager.writeFile(commitDirectory.resolve("authorEmail"), commit.getAuthorEmail());
        fileManager.writeFile(commitDirectory.resolve("timestamp"), String.valueOf(commit.getTimestamp()));
        fileManager.writeFile(commitDirectory.resolve("message"), commit.getMessage());

        StringBuilder index = new StringBuilder();

        commit.getFiles().forEachInOrder((path, trackedFile) -> {

            index.append(path).append("\t")
                    .append(trackedFile.getHash()).append("\t")
                    .append(nullToEmpty(trackedFile.getSourceCommitId()))
                    .append("\n");

            if (!trackedFile.hasSourceCommit()) {

                Path stagedSource = resolveInside(gitDirectory.resolve("staging/files"), path);
                Path source;

                if (fileManager.exists(stagedSource)) {
                    source = stagedSource;
                } else {
                    source = resolveInside(workingArea, path);
                }

                Path destination = resolveInside(filesDirectory, path);

                fileManager.copyFile(source, destination);
            }
        });

        fileManager.writeFile(commitDirectory.resolve("files.index"), index.toString());
    }


    public void saveBranches(BranchTree branches) {

        branches.forEachBranch(branch -> {

            Branch parent = branches.getParentBranch(branch.getName());

            String parentName = parent == null ? null : parent.getName();

            StringBuilder content = new StringBuilder();

            content.append(parentName == null ? "" : parentName).append("\n");
            content.append(nullToEmpty(branch.getForkCommitId())).append("\n");
            content.append(nullToEmpty(branch.getHeadCommitId())).append("\n");
            content.append(branch.getCommits().size()).append("\n");

            for (int i = 0; i < branch.getCommits().size(); i++) {
                content.append(branch.getCommits().get(i)).append("\n");
            }

            Path branchFile = resolveInside(
                    gitDirectory.resolve("refs/heads"),
                    branch.getName()
            );

            fileManager.writeFile(branchFile, content.toString());
        });
    }


    public void saveStaging(StagingArea stagingArea) {

        StringBuilder content = new StringBuilder();

        stagingArea.forEachEntry((path, entry) -> {
            content.append(path).append("\t")
                    .append(entry.getType().name()).append("\t")
                    .append(nullToEmpty(entry.getHash()))
                    .append("\n");
        });

        fileManager.writeFile(gitDirectory.resolve("staging/index"), content.toString());
    }

    public void saveStagedFile(String relativePath) {
        Path source = resolveInside(workingArea, relativePath);

        Path destination = resolveInside(gitDirectory.resolve("staging/files"), relativePath);

        fileManager.copyFile(source, destination);
    }

    @Override
    public byte[] readStagedFile(String relativePath) {
        Path path = resolveInside(
                gitDirectory.resolve("staging/files"),
                relativePath
        );

        return fileManager.readBytes(path);
    }

    public Path getStagedFilePath(String relativePath) {
        return resolveInside(gitDirectory.resolve("staging/files"), relativePath);
    }

    public void savePullRequest(PullRequest pullRequest) {
        Path directory = gitDirectory.resolve("pull-requests").resolve(String.valueOf(pullRequest.getId()));

        fileManager.createDirectories(directory);
        fileManager.writeFile(directory.resolve("title"), pullRequest.getTitle());
        fileManager.writeFile(directory.resolve("sourceBranch"), pullRequest.getSourceBranch());
        fileManager.writeFile(directory.resolve("targetBranch"), pullRequest.getTargetBranch());
        fileManager.writeFile(directory.resolve("status"), pullRequest.getStatus().name());
    }

    public void saveMergeState(MergeState mergeState) {
        Path directory = gitDirectory.resolve("MERGE_STATE");

        fileManager.createDirectories(directory);

        fileManager.writeFile(directory.resolve("sourceBranch"), mergeState.getSourceBranch());
        fileManager.writeFile(directory.resolve("targetBranch"), mergeState.getTargetBranch());
        fileManager.writeFile(directory.resolve("sourceCommitId"), mergeState.getSourceCommitId());
        fileManager.writeFile(directory.resolve("targetCommitId"), mergeState.getTargetCommitId());

        Path conflictsDirectory = directory.resolve("conflicts");
        fileManager.createDirectories(conflictsDirectory);

        for (int i = 0; i < mergeState.getConflicts().size(); i++) {
            Conflict conflict = mergeState.getConflicts().get(i);

            Path conflictDirectory = conflictsDirectory.resolve(String.valueOf(i));

            fileManager.createDirectories(conflictDirectory);

            fileManager.writeFile(conflictDirectory.resolve("filePath"), conflict.getFilePath());
            fileManager.writeFile(conflictDirectory.resolve("oursContent"), conflict.getOursContent());
            fileManager.writeFile(conflictDirectory.resolve("theirsContent"), conflict.getTheirsContent());
            fileManager.writeFile(conflictDirectory.resolve("oursDeleted"), String.valueOf(conflict.isOursDeleted()));
            fileManager.writeFile(conflictDirectory.resolve("theirsDeleted"), String.valueOf(conflict.isTheirsDeleted()));
            fileManager.writeFile(conflictDirectory.resolve("resolved"), String.valueOf(conflict.isResolved()));
        }

        fileManager.writeFile(directory.resolve("conflictCount"), String.valueOf(mergeState.getConflictCount()));
    }

    public MergeState loadMergeState() {
        Path directory = gitDirectory.resolve("MERGE_STATE");

        if (!fileManager.exists(directory)) {
            return null;
        }

        String sourceBranch = fileManager.readFile(directory.resolve("sourceBranch"));
        String targetBranch = fileManager.readFile(directory.resolve("targetBranch"));
        String sourceCommitId = fileManager.readFile(directory.resolve("sourceCommitId"));
        String targetCommitId = fileManager.readFile(directory.resolve("targetCommitId"));

        MergeState state = new MergeState(sourceBranch, targetBranch, sourceCommitId, targetCommitId);

        int count = Integer.parseInt(fileManager.readFile(directory.resolve("conflictCount")));

        for (int i = 0; i < count; i++) {
            Path conflictDirectory = directory.resolve("conflicts").resolve(String.valueOf(i));

            Conflict conflict = new Conflict(
                    fileManager.readFile(conflictDirectory.resolve("filePath")),
                    fileManager.readFile(conflictDirectory.resolve("oursContent")),
                    fileManager.readFile(conflictDirectory.resolve("theirsContent")),
                    Boolean.parseBoolean(fileManager.readFile(conflictDirectory.resolve("oursDeleted"))),
                    Boolean.parseBoolean(fileManager.readFile(conflictDirectory.resolve("theirsDeleted")))
            );

            boolean resolved = Boolean.parseBoolean(fileManager.readFile(conflictDirectory.resolve("resolved")));

            conflict.setResolved(resolved);
            state.addConflict(conflict);
        }

        return state;
    }

    public Repository loadRepository() {
        if (!isInitialized()) {
            throw new StorageException("Repository is not initialized.");
        }

        loadConfig();

        BranchTree branches = loadBranches();

        Repository repository = new Repository(branches);

        loadCommits(repository);
        loadRefs(repository);
        loadHead(repository);
        loadStaging(repository);

        repository.setUndoStack(loadUndoStack());

        return repository;
    }

    private void loadCommits(Repository repository) {
        Path commitsDirectory = gitDirectory.resolve("commits");
        MyArrayList<Path> paths = fileManager.listFiles(commitsDirectory);

        for (int i = 0; i < paths.size(); i++) {
            Path path = paths.get(i);

            if (!fileManager.isDirectory(path)) {
                continue;
            }

            String commitId = fileManager.readFile(path.resolve("commitId"));
            String parentHash = emptyToNull(fileManager.readFile(path.resolve("parentHash")));

            String authorName = fileManager.readFile(path.resolve("authorName"));
            String authorEmail = fileManager.readFile(path.resolve("authorEmail"));

            long timestamp = Long.parseLong(fileManager.readFile(path.resolve("timestamp")));

            String message = fileManager.readFile(path.resolve("message"));

            Commit commit = new Commit(commitId, parentHash, authorName, authorEmail, timestamp, message);

            Path indexPath = path.resolve("files.index");

            if (fileManager.exists(indexPath)) {
                String[] entries = fileManager.readFile(indexPath).split("\n");

                for (String entry : entries) {
                    if (entry.isEmpty()) continue;

                    String[] fields = entry.split("\t", -1);

                    String filePath = fields[0];
                    String hash = fields[1];
                    String sourceCommitId = emptyToNull(fields[2]);

                    commit.getFiles().put(filePath, new TrackedFile(filePath, hash, sourceCommitId));
                }
            }

            repository.addCommit(commit);
        }
    }


    private BranchTree loadBranches() {

        Path branchesDirectory = gitDirectory.resolve("refs/heads");

        BranchTree tree = new BranchTree();
        MyArrayList<BranchRecord> records = new MyArrayList<>();

        MyArrayList<Path> paths = fileManager.walkFiles(branchesDirectory);

        for (int i = 0; i < paths.size(); i++) {

            Path path = paths.get(i);

            if (!fileManager.isFile(path)) {
                continue;
            }

            String branchName = branchesDirectory
                    .relativize(path)
                    .toString()
                    .replace("\\", "/");

            String[] lines = fileManager.readFile(path).split("\n", -1);

            String parentName = lines.length > 0 ? lines[0] : "";

            if (parentName.equals("null")) {
                parentName = "";
            }

            String forkCommitId = lines.length > 1 ? emptyToNull(lines[1]) : null;

            int headIndex;
            int countIndex;

            if (lines.length > 2 && isInteger(lines[2])) {

                headIndex = -1;
                countIndex = 2;

            } else {

                headIndex = 2;
                countIndex = 3;
            }

            String headCommitId;

            if (headIndex == -1) {
                headCommitId = forkCommitId;
            } else {
                headCommitId = emptyToNull(lines[headIndex]);
            }

            int commitCount = lines.length > countIndex
                    ? Integer.parseInt(lines[countIndex]) : 0;

            Branch branch = new Branch(
                    branchName,
                    forkCommitId,
                    headCommitId
            );

            for (int j = 0; j < commitCount; j++) {

                int commitIndex = countIndex + 1 + j;

                if (commitIndex < lines.length) {
                    branch.addCommit(lines[commitIndex]);
                }
            }

            branch.setHeadCommitId(headCommitId);

            records.add(new BranchRecord(branch, parentName));
        }

        for (int i = 0; i < records.size(); i++) {

            BranchRecord record = records.get(i);

            if (record.parentName.isEmpty()) {
                tree.addRoot(record.branch);
                break;
            }
        }

        int remaining = records.size() - tree.size();

        while (remaining > 0) {

            boolean added = false;

            for (int i = 0; i < records.size(); i++) {

                BranchRecord record = records.get(i);

                if (!tree.contains(record.branch.getName())
                        && tree.contains(record.parentName)) {

                    tree.addBranch(record.parentName, record.branch);

                    remaining--;
                    added = true;
                }
            }

            if (!added) {
                throw new StorageException("Could not rebuild branch tree.");
            }
        }

        return tree;
    }

    private boolean isInteger(String value) {

        try {
            Integer.parseInt(value);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }


    private void loadRefs(Repository repository) {
        repository.getBranches().forEachBranch(branch -> {
            String latestCommitId = branch.getLatestCommitId();

            if (latestCommitId != null) {
                repository.getRefs().update(
                        branch.getName(),
                        latestCommitId
                );
            }
        });
    }

    private void loadHead(Repository repository) {
        Path headPath = gitDirectory.resolve("HEAD");

        if (!fileManager.exists(headPath)) {
            return;
        }

        String head = fileManager.readFile(headPath).trim();

        if (head.startsWith("ref: ")) {
            repository.setHeadBranch(head.substring(5));
        } else if (!head.isEmpty()) {
            repository.setDetachedHead(head);
        }
    }

    private void loadStaging(Repository repository) {
        Path indexPath = gitDirectory.resolve("staging/index");

        if (!fileManager.exists(indexPath)) {
            return;
        }

        String[] entries = fileManager.readFile(indexPath).split("\n");

        for (String entry : entries) {
            if (entry.isEmpty()) {
                continue;
            }

            String[] fields = entry.split("\t", -1);

            String path = fields[0];
            StagingArea.ChangeType type = StagingArea.ChangeType.valueOf(fields[1]);

            String hash = emptyToNull(fields[2]);

            repository.getStagingArea().stage(path, type, hash);
        }
    }


    public void clearStagingFiles() {
        Path stagingFiles = gitDirectory.resolve("staging/files");

        if (fileManager.exists(stagingFiles)) {
            fileManager.deleteDirectory(stagingFiles);
        }

        fileManager.createDirectories(stagingFiles);
    }




    private Path resolveInside(Path base, String relativePath) {

        Path result = base.resolve(relativePath).normalize();

        if (!result.startsWith(base.normalize())) {
            throw new StorageException(
                    "Invalid relative path: " + relativePath
            );
        }

        return result;
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private String emptyToNull(String value) {
        return value == null || value.isEmpty() ? null : value;
    }

    private static class BranchRecord {
        private final Branch branch;
        private final String parentName;

        private BranchRecord(Branch branch, String parentName) {
            this.branch = branch;
            this.parentName = parentName;
        }
    }


    public boolean workingFileExists(String relativePath) {
        Path path = resolveWorkingPath(relativePath);
        return fileManager.isFile(path);
    }

    public byte[] readWorkingFile(String relativePath) {
        Path path = resolveWorkingPath(relativePath);
        return fileManager.readBytes(path);
    }

    public void deleteWorkingFile(String relativePath) {
        Path path = resolveWorkingPath(relativePath);
        fileManager.deleteFile(path);
    }

    public void deleteStagedFile(String relativePath) {
        Path path = resolveInside(
                gitDirectory.resolve("staging/files"),
                relativePath
        );

        fileManager.deleteFile(path);
    }

    public MyArrayList<String> getWorkingFiles(String relativePath) {

        Path target = resolveWorkingPath(relativePath);

        MyArrayList<String> result = new MyArrayList<>();

        if (fileManager.isFile(target)) {
            result.add(workingArea.relativize(target).toString().replace("\\", "/"));

            return result;
        }

        if (!fileManager.isDirectory(target)) {
            return result;
        }

        MyArrayList<Path> paths = fileManager.walkFiles(target);

        for (int i = 0; i < paths.size(); i++) {

            Path path = paths.get(i);

            if (!fileManager.isFile(path)) continue;

            String filePath = workingArea.relativize(path).toString().replace("\\", "/");

            if (filePath.equals(".mygit") || filePath.startsWith(".mygit/")) {
                continue;
            }

            result.add(filePath);
        }

        return result;
    }

    private Path resolveWorkingPath(String relativePath) {

        if (relativePath == null || relativePath.trim().isEmpty()) {
            throw new StorageException("Path cannot be empty.");
        }

        String normalized = relativePath.replace("\\", "/");

        if (normalized.equals(".mygit") || normalized.startsWith(".mygit/")) {
            throw new StorageException("Access to .mygit is not allowed.");
        }

        Path path = resolveInside(workingArea, normalized);

        if (path.equals(gitDirectory)) {
            throw new StorageException("Access to .mygit is not allowed.");
        }

        return path;
    }


    public void restoreWorkingArea(Commit currentCommit, Commit targetCommit) {
        if (currentCommit != null) {

            currentCommit.getFiles().forEachInOrder((path, file) -> {

                Path workingFile = resolveInside(workingArea, path);

                fileManager.deleteFile(workingFile);

                deleteEmptyParentDirectories(workingFile.getParent());
            });
        }

        if (targetCommit == null) return;

        targetCommit.getFiles().forEachInOrder((path, trackedFile) -> {
            String sourceCommitId;

            if (trackedFile.hasSourceCommit()) {
                sourceCommitId = trackedFile.getSourceCommitId();
            } else {
                sourceCommitId = targetCommit.getCommitId();
            }

            Path source = resolveInside(
                    gitDirectory.resolve("commits").resolve(sourceCommitId).resolve("files"), path
            );

            Path destination = resolveInside(workingArea, path);

            fileManager.copyFile(source, destination);
        });
    }

    private void deleteEmptyParentDirectories(Path directory) {
        Path current = directory;

        while (current != null && !current.equals(workingArea)) {
            try {
                java.nio.file.Files.deleteIfExists(current);
                current = current.getParent();

            } catch (java.nio.file.DirectoryNotEmptyException e) {
                break;

            } catch (java.io.IOException e) {
                throw new StorageException("Could not delete directory: " + current, e);
            }
        }
    }


    public void clearMergeState() {
        Path directory = gitDirectory.resolve("MERGE_STATE");

        if (fileManager.exists(directory)) {
            fileManager.deleteDirectory(directory);
        }
    }

    public byte[] readCommitFile(Commit commit, String relativePath) {
        TrackedFile trackedFile = commit.getFiles().get(relativePath);

        if (trackedFile == null) {
            return null;
        }

        String sourceCommitId;

        if (trackedFile.hasSourceCommit()) {
            sourceCommitId = trackedFile.getSourceCommitId();
        } else {
            sourceCommitId = commit.getCommitId();
        }

        Path filePath = resolveInside(
                gitDirectory.resolve("commits")
                        .resolve(sourceCommitId)
                        .resolve("files"),
                relativePath
        );

        return fileManager.readBytes(filePath);
    }

    public void writeWorkingFile(String relativePath, byte[] content) {
        Path path = resolveWorkingPath(relativePath);

        fileManager.writeBytes(path, content);
    }

    @Override
    public RepositoryStorageInterface openAt(String path) {
        return new RepositoryStorage(Paths.get(path));
    }


    @Override
    public void copyRepositoryFrom(RepositoryStorageInterface source) {

        if (!(source instanceof RepositoryStorage)) {
            throw new StorageException("Unsupported storage implementation.");
        }

        RepositoryStorage sourceStorage = (RepositoryStorage) source;

        if (!sourceStorage.isInitialized()) {
            throw new StorageException("Source repository is not initialized.");
        }

        copyDirectory(sourceStorage.gitDirectory, this.gitDirectory);
    }


    @Override
    public void copyCommitFrom(RepositoryStorageInterface source, String commitId) {

        if (!(source instanceof RepositoryStorage)) {
            throw new StorageException("Unsupported storage implementation.");
        }

        RepositoryStorage sourceStorage = (RepositoryStorage) source;

        Path sourceDirectory = sourceStorage.gitDirectory
                .resolve("commits")
                .resolve(commitId);

        if (!sourceStorage.fileManager.isDirectory(sourceDirectory)) {
            throw new StorageException("Commit not found: " + commitId);
        }

        Path destination = gitDirectory.resolve("commits").resolve(commitId);

        copyDirectory(sourceDirectory, destination);
    }


    private void copyDirectory(Path source, Path destination) {

        MyArrayList<Path> paths = fileManager.walkFiles(source);

        for (int i = 0; i < paths.size(); i++) {

            Path current = paths.get(i);
            Path relative = source.relativize(current);
            Path target = destination.resolve(relative);

            if (fileManager.isDirectory(current)) {
                fileManager.createDirectories(target);
            } else {
                fileManager.copyFile(current, target);
            }
        }
    }


    @Override
    public void saveBranch(Branch branch, String parentName) {

        StringBuilder content = new StringBuilder();

        content.append(nullToEmpty(parentName)).append("\n");
        content.append(nullToEmpty(branch.getForkCommitId())).append("\n");
        content.append(nullToEmpty(branch.getHeadCommitId())).append("\n");
        content.append(branch.getCommits().size()).append("\n");

        for (int i = 0; i < branch.getCommits().size(); i++) {
            content.append(branch.getCommits().get(i)).append("\n");
        }

        Path branchFile = resolveInside(
                gitDirectory.resolve("refs/heads"),
                branch.getName()
        );

        fileManager.writeFile(branchFile, content.toString());
    }


    @Override
    public MyArrayList<PullRequest> loadPullRequests() {

        MyArrayList<PullRequest> result = new MyArrayList<>();

        Path directory = gitDirectory.resolve("pull-requests");

        if (!fileManager.isDirectory(directory)) {
            return result;
        }

        MyArrayList<Path> paths = fileManager.listFiles(directory);

        for (int i = 0; i < paths.size(); i++) {

            Path requestDirectory = paths.get(i);

            if (!fileManager.isDirectory(requestDirectory)) {
                continue;
            }

            int id = Integer.parseInt(requestDirectory.getFileName().toString());

            String title = fileManager.readFile(requestDirectory.resolve("title"));
            String source = fileManager.readFile(requestDirectory.resolve("sourceBranch"));
            String target = fileManager.readFile(requestDirectory.resolve("targetBranch"));

            PullRequest.Status status = PullRequest.Status.valueOf(
                    fileManager.readFile(requestDirectory.resolve("status"))
            );

            PullRequest request = new PullRequest(id, title, source, target);
            request.setStatus(status);

            result.add(request);
        }

        return result;
    }

    @Override
    public void saveUndoStack(MyStack<UndoEntry> undoStack) {
        StringBuilder content = new StringBuilder();

        undoStack.forEach(entry -> {
            content.append(entry.getBranchName()).append("\t")
                    .append(nullToEmpty(entry.getPreviousCommitId()))
                    .append("\n");
        });

        fileManager.writeFile(gitDirectory.resolve("UNDO_STACK"), content.toString());
    }

    @Override
    public MyStack<UndoEntry> loadUndoStack() {

        MyStack<UndoEntry> undoStack = new MyStack<>();

        Path path = gitDirectory.resolve("UNDO_STACK");

        if (!fileManager.exists(path)) return undoStack;

        String content = fileManager.readFile(path);

        String[] entries = content.split("\n");

        for (String entry : entries) {

            if (entry.isEmpty()) continue;

            String[] fields = entry.split("\t", -1);
            if (fields.length != 2) {
                throw new StorageException("Invalid undo stack file.");
            }

            String branchName = fields[0];
            String previousCommitId = emptyToNull(fields[1]);

            undoStack.push(new UndoEntry(branchName, previousCommitId));
        }

        return undoStack;
    }

    @Override
    public void writeStagedFile(String relativePath, byte[] content) {
        Path path = resolveInside(gitDirectory.resolve("staging/files"), relativePath);
        fileManager.writeBytes(path, content);
    }
}
