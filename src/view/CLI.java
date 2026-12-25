package view;

import algorithms.DiffEngine;
import algorithms.Hasher;
import core.Commit;
import core.Config;
import core.PullRequest;
import core.Repository;
import datastructures.BranchTree;
import datastructures.MyArrayList;
import exceptions.VcsException;
import service.*;
import storage.RepositoryStorage;

import java.nio.file.Path;

public class CLI {

    private RepositoryService repositoryService;
    private RepositoryStorageInterface storage;
    private final Hasher hasher;
    private final ConsoleView consoleView;
    private Path workingArea;

    private CommitService commitService;
    private WorkspaceService workspaceService;
    private BranchService branchService;
    private HistoryService historyService;
    private MergeService mergeService;
    private RevertService revertService;
    private RemoteService remoteService;

    private FileManagementService fileManagementService;
    private ResetService resetService;

    private AutoCommitService autoCommitService;
    private String lastFailedCommand;
    private String lastErrorMessage;
    private ExplainService explainService;
    private VoiceCommitService voiceCommitService;

    public CLI(RepositoryService repositoryService, RepositoryStorageInterface storage, Hasher hasher, ConsoleView consoleView, Path workingArea) {
        this.repositoryService = repositoryService;
        this.storage = storage;
        this.hasher = hasher;
        this.consoleView = consoleView;

        this.workingArea = workingArea.toAbsolutePath().normalize();
        this.fileManagementService = new FileManagementService(this.workingArea);

        if (repositoryService.isInitialized()) {
            repositoryService.openRepository();
            refreshServices();
        }
    }

    public void run() {
        consoleView.showWelcome();
        boolean running = true;

        while(running) {
            String input = consoleView.readCommand(fileManagementService.getCurrentDirectoryDisplay());

            if(input.isEmpty()) continue;

            try {
                running = execute(input);
            } catch (VcsException e) {
                lastFailedCommand = input;
                lastErrorMessage = e.getMessage();

                consoleView.printError(e.getMessage());
            }
        }

        consoleView.close();
    }

    private boolean execute(String input) {

        MyArrayList<String> parts = parseCommand(input);

        if(parts.isEmpty()) return true;

        String command = parts.get(0);

        if(command.equals("exit")) {
            consoleView.print("Goodbye! See you again.");
            return false;
        }
        if (command.equals("help")) {
            consoleView.showHelp();
            return true;
        }
        if (!command.equals("git")) {
            executeFileCommand(parts);
            return true;
        }
        if (parts.size() < 2) {
            throw new VcsException("Missing git command.");
        }

        String gitCommand = parts.get(1);

        switch (gitCommand) {

            case "init":
                requireSize(parts, 2);
                repositoryService.init();
                refreshServices();
                consoleView.printSuccess("Repository initialized successfully.");
                break;

            case "register":
                requireSize(parts, 4);
                repositoryService.register(parts.get(2), parts.get(3));
                consoleView.printSuccess("User registered successfully.");
                break;

            case "add":
                requireSize(parts, 3);
                ensureRepositoryReady();
                workspaceService.add(fileManagementService.toWorkingAreaRelativePath(parts.get(2)));
                consoleView.printSuccess("Files added to staging area.");
                break;

            case "rm":
            case "remove":
                requireSize(parts, 3);
                ensureRepositoryReady();
                workspaceService.remove(fileManagementService.toWorkingAreaRelativePath(parts.get(2)));
                consoleView.printSuccess("File removed successfully.");
                break;

            case "ls-files":
                requireSize(parts, 2);
                ensureRepositoryReady();
                consoleView.printFileList(workspaceService.listFiles());
                break;

            case "status":
                requireSize(parts, 2);
                ensureRepositoryReady();
                consoleView.printSection("Working Tree Status");
                consoleView.printStatus(workspaceService.status());
                consoleView.print("");
                break;

            case "restore":
                ensureRepositoryReady();
                boolean stagedOnlyRestore;
                String restorePath;
                if (parts.size() == 3) {
                    stagedOnlyRestore = false;
                    restorePath = parts.get(2);
                } else if (parts.size() == 4 && parts.get(2).equals("--staged")) {
                    stagedOnlyRestore = true;
                    restorePath = parts.get(3);
                } else {
                    throw new VcsException("Usage: git restore [--staged] <file-path>");
                }
                workspaceService.restore(fileManagementService.toWorkingAreaRelativePath(restorePath), stagedOnlyRestore);
                consoleView.printSuccess(stagedOnlyRestore ? "File removed from staging." : "File restored successfully.");
                break;

            case "commit":
                ensureRepositoryReady();
                if (parts.size() == 3 && parts.get(2).equals("--auto")) {
                    executeAutoCommit();
                } else if (parts.size() == 3 && parts.get(2).equals("--voice")) {
                    executeVoiceCommit();
                } else if (parts.size() == 4 && parts.get(2).equals("-m")) {
                    Commit newCommit = commitService.commit(parts.get(3));
                    historyService.indexCommit(newCommit);
                    consoleView.printSuccess("Commit created successfully.");
                } else {
                    throw new VcsException("Usage: git commit -m \"message\" OR git commit --auto OR git commit --voice");
                }
                break;

            case "branch":
                ensureRepositoryReady();

                if (parts.size() == 2) {
                    consoleView.printSection("Branches");
                    consoleView.printBranches(branchService.listBranches());
                } else if (parts.size() == 3) {
                    branchService.createBranch(parts.get(2));
                    historyService.indexBranch(repositoryService.getRepository().getBranches().getBranch(parts.get(2)));
                    consoleView.printSuccess("Branch created successfully.");

                } else {
                    throw new VcsException("Usage: git branch [branch-name]");
                }
                break;

            case "checkout":
                requireSize(parts, 3);
                ensureRepositoryReady();
                branchService.checkout(parts.get(2));
                consoleView.printSuccess("Checkout completed successfully.");
                break;

            case "log":
                requireSize(parts, 2);
                ensureRepositoryReady();
                consoleView.printSection("Commit History");
                consoleView.printLog(historyService.log());
                break;

            case "show":
                requireSize(parts, 3);
                ensureRepositoryReady();
                consoleView.printSection("Commit Details");
                consoleView.printShow(historyService.show(parts.get(2)));
                break;

            case "search":
                if (parts.size() < 3) {
                    throw new VcsException("Usage: git search \"keyword\" OR git search --prefix \"prefix\"");
                }
                ensureRepositoryReady();

                if (parts.size() == 4 && parts.get(2).equals("--prefix")) {
                    consoleView.printSearch(historyService.searchPrefix(parts.get(3)));
                } else {
                    String keyword = joinParts(parts, 2);
                    consoleView.printSearch(historyService.search(keyword));
                }
                break;

            case "merge":
                ensureRepositoryReady();
                if (parts.size() == 3 && parts.get(2).equals("--abort")) {
                    mergeService.abort();
                    consoleView.printSuccess("Merge aborted successfully.");
                } else if (parts.size() == 3) {
                    String result = mergeService.merge(parts.get(2));
                    consoleView.printMergeResult(result);
                } else {
                    throw new VcsException("Usage: git merge <source-branch> OR git merge --abort");
                }
                break;

            case "conflict":
                ensureRepositoryReady();
                if (parts.size() != 6 || !parts.get(2).equals("resolve") || !parts.get(4).equals("--use")) {
                    throw new VcsException("Usage: git conflict resolve <file-path> --use <ours | theirs | manual>");
                }
                String conflictPath = fileManagementService.toWorkingAreaRelativePath(parts.get(3));
                String resolveResult = mergeService.resolve(conflictPath, parts.get(5));
                consoleView.printConflictResult(resolveResult);
                break;

            case "diff":
                ensureRepositoryReady();

                boolean stagedOnly = false;
                String diffPath = null;
                if (parts.size() == 3) {
                    if (parts.get(2).equals("--staged")) {
                        stagedOnly = true;
                    } else {
                        diffPath = parts.get(2);
                    }
                } else if (parts.size() == 4) {
                    if (!parts.get(2).equals("--staged")) {
                        throw new VcsException("Usage: git diff [--staged] [path]");
                    }
                    stagedOnly = true;
                    diffPath = parts.get(3);

                } else if (parts.size() > 4) {
                    throw new VcsException("Usage: git diff [--staged] [path]");
                }
                if (diffPath != null) {
                    diffPath = fileManagementService.toWorkingAreaRelativePath(diffPath);
                }
                consoleView.printSection("File Differences");
                consoleView.printDiff(workspaceService.diff(stagedOnly, diffPath));
                break;

            case "reset":
                ensureRepositoryReady();
                if (parts.size() == 3 && parts.get(2).equals("--undo")) {

                    boolean confirmed = consoleView.readConfirmation("Undo will restore files in Working Area. Continue?");
                    if (!confirmed) {
                        consoleView.printWarning("Undo cancelled.");
                        break;
                    }
                    resetService.undo();
                    consoleView.printSuccess("Undo completed successfully.");
                    break;
                }
                ResetService.ResetMode resetMode = ResetService.ResetMode.MIXED;
                String targetCommitId;

                if (parts.size() == 3) {
                    targetCommitId = parts.get(2);

                } else if (parts.size() == 4) {

                    if (parts.get(2).equals("--soft")) {
                        resetMode = ResetService.ResetMode.SOFT;

                    } else if (parts.get(2).equals("--mixed")) {
                        resetMode = ResetService.ResetMode.MIXED;

                    } else if (parts.get(2).equals("--hard")) {
                        resetMode = ResetService.ResetMode.HARD;

                    } else {
                        throw new VcsException("Usage: git reset [--soft | --mixed | --hard] <commit-id>");
                    }
                    targetCommitId = parts.get(3);

                } else {
                    throw new VcsException("Usage: git reset [--soft | --mixed | --hard] <commit-id>");
                }
                if (resetMode == ResetService.ResetMode.HARD) {

                    boolean confirmed = consoleView.readConfirmation("This operation will change files in Working Area. Continue?");

                    if (!confirmed) {
                        consoleView.printWarning("Reset cancelled.");
                        break;
                    }
                }
                resetService.reset(targetCommitId, resetMode);
                consoleView.printSuccess("Reset completed successfully.");
                break;

            case "revert":
                requireSize(parts, 3);
                ensureRepositoryReady();
                Commit revertedCommit = revertService.revert(parts.get(2));
                historyService.indexCommit(revertedCommit);
                consoleView.printSuccess("Revert completed successfully. New commit: " + revertedCommit.getCommitId());
                break;

            case "remote":
                requireSize(parts, 3);
                ensureRepositoryReady();
                remoteService.remote(parts.get(2));
                consoleView.printSuccess("Remote repository configured successfully.");
                break;


            case "clone":
                requireSize(parts, 4);
                Config cloneConfig;
                Repository cloneContext;
                if (repositoryService.isInitialized()) {
                    cloneConfig = repositoryService.getConfig();
                    cloneContext = repositoryService.getRepository();
                } else {
                    cloneConfig = new Config();
                    cloneContext = new Repository(new BranchTree());
                }
                RemoteService cloneService = new RemoteService(cloneContext, cloneConfig, storage, hasher);
                Path clonedPath = Path.of(parts.get(3)).toAbsolutePath().normalize();
                cloneService.cloneRepository(parts.get(2), clonedPath.toString());
                workingArea = clonedPath;
                storage = new RepositoryStorage(workingArea);
                repositoryService = new RepositoryService(storage);
                repositoryService.openRepository();
                fileManagementService = new FileManagementService(workingArea);
                refreshServices();
                consoleView.printSuccess("Repository cloned successfully.");
                consoleView.printInfo("Working Area: " + workingArea);
                break;


            case "push":
                requireSize(parts, 3);
                ensureRepositoryReady();
                remoteService.push(parts.get(2));
                consoleView.printSuccess("Push completed successfully.");
                break;

            case "pull":
                requireSize(parts, 3);
                ensureRepositoryReady();
                remoteService.pull(parts.get(2));
                consoleView.printSuccess("Pull completed successfully.");
                break;

            case "pull-request":
                ensureRepositoryReady();
                if (parts.size() == 3 && parts.get(2).equals("--list")) {
                    consoleView.printSection("Pull Requests");
                    consoleView.printPullRequests(remoteService.listPullRequests());
                } else if (parts.size() == 4 && parts.get(2).equals("--reject")) {
                    int requestId = parsePullRequestId(parts.get(3));
                    remoteService.rejectPullRequest(requestId);
                    consoleView.printSuccess("Pull request rejected successfully.");
                } else if (parts.size() == 4 && parts.get(2).equals("--accept")) {
                    int requestId = parsePullRequestId(parts.get(3));
                    remoteService.acceptPullRequest(requestId);
                    consoleView.printSuccess("Pull request accepted successfully.");
                } else if (parts.size() == 6 && parts.get(4).equals("-m")) {
                    PullRequest request = remoteService.createPullRequest(parts.get(2), parts.get(3), parts.get(5));
                    consoleView.printSuccess("Pull request created successfully. ID: " + request.getId());
                } else {
                    throw new VcsException("Usage:\n" + "git pull-request <source> <target> -m \"<title>\"\n" + "git pull-request --list\n" + "git pull-request --reject <id>\n" + "git pull-request --accept <id>");
                }

                break;

            case "explain":
                if (parts.size() != 2) {
                    throw new VcsException("Usage: git explain");
                }
                if (lastFailedCommand == null || lastErrorMessage == null) {
                    consoleView.printWarning("There is no failed command to explain.");
                    break;
                }
                consoleView.printInfo("Analyzing the last error with Groq...");
                String explanation = explainService.explain(lastFailedCommand, lastErrorMessage);
                consoleView.printExplanation(explanation);
                break;

            default:
                throw new VcsException("Unknown git command: " + gitCommand);
        }

        return true;
    }
    private void executeFileCommand(MyArrayList<String> parts) {
        String command = parts.get(0);

        switch (command) {

            case "write":
                if (parts.size() == 3) {
                    fileManagementService.write(parts.get(1), parts.get(2), false);

                } else if (parts.size() == 4 && parts.get(1).equals("-a")) {
                    fileManagementService.write(parts.get(2), parts.get(3), true);

                } else {
                    throw new VcsException("Usage: write [-a] <file> \"<text>\"");
                }
                String writtenPath = parts.get(1).equals("-a")
                        ? parts.get(2)
                        : parts.get(1);

                consoleView.printSuccess("File written successfully: " + writtenPath);
                break;

            case "touch":
                requireSize(parts, 2);
                fileManagementService.touch(parts.get(1));
                consoleView.printSuccess("File created successfully: " + parts.get(1));
                break;

            case "mkdir":
                requireSize(parts, 2);
                fileManagementService.mkdir(parts.get(1));
                consoleView.printSuccess("Directory created successfully: " + parts.get(1));
                break;

            case "cat":
                requireSize(parts, 2);
                consoleView.printFileContent(parts.get(1), fileManagementService.cat(parts.get(1)));
                break;

            case "cd":
                requireSize(parts, 2);
                fileManagementService.cd(parts.get(1));
                break;

            case "ls":
                if (parts.size() > 2) {
                    throw new VcsException("Usage: ls [directory]");
                }
                String lsPath = parts.size() == 2 ? parts.get(1) : null;
                consoleView.printDirectoryListing(fileManagementService.ls(lsPath));
                break;

            case "rm":
                if (parts.size() == 2) {
                    fileManagementService.rm(parts.get(1), false);
                } else if (parts.size() == 3 && parts.get(1).equals("-r")) {
                    fileManagementService.rm(parts.get(2), true);
                } else {
                    throw new VcsException("Usage: rm [-r] <path>");
                }
                String removedPath = parts.size() == 2 ? parts.get(1) : parts.get(2);
                consoleView.printSuccess("Removed successfully: " + removedPath);
                break;

            case "tree":
                if (parts.size() > 2) {
                    throw new VcsException("Usage: tree [directory]");
                }
                String treePath = parts.size() == 2 ? parts.get(1) : null;
                consoleView.printTree(fileManagementService.tree(treePath));
                break;

            default:
                throw new VcsException("Unknown command. Type 'help' to see available commands.");
        }
    }
    private void executeAutoCommit() {

        consoleView.printInfo("Generating commit message with Groq...");

        String proposedMessage = autoCommitService.generateCommitMessage();

        consoleView.printCommitMessage("Suggested Commit Message", proposedMessage);

        while (true) {

            String choice = consoleView.readInput("Choose: (y) accept, (e) edit, (n) cancel: ");

            if (choice.equalsIgnoreCase("y")) {
                Commit newCommit = commitService.commit(proposedMessage);
                historyService.indexCommit(newCommit);
                consoleView.printSuccess("Commit created successfully.");
                break;

            } else if (choice.equalsIgnoreCase("e")) {

                String editedMessage = consoleView.readInput("Enter your commit message: ");

                if (editedMessage.isBlank()) {
                    consoleView.printWarning("Commit message cannot be empty.");
                    continue;
                }
                Commit newCommit = commitService.commit(editedMessage);
                historyService.indexCommit(newCommit);
                consoleView.printSuccess("Commit created successfully.");
                break;

            } else if (choice.equalsIgnoreCase("n")) {
                consoleView.printWarning("Auto commit cancelled.");
                break;

            } else {
                consoleView.printWarning("Invalid choice. Enter y, e, or n.");
            }
        }
    }
    private void executeVoiceCommit() {

        consoleView.printInfo("Starting voice commit...");

        String message = voiceCommitService.generateCommitMessage();

        if (message == null) {
            consoleView.printWarning("Voice commit cancelled.");
            return;
        }

        consoleView.printCommitMessage("Confirmed Commit Message", message);

        Commit newCommit = commitService.commit(message);

        historyService.indexCommit(newCommit);

        consoleView.printSuccess("Commit created successfully.");
    }
    private void refreshServices() {

        var repository = repositoryService.getRepository();
        var config = repositoryService.getConfig();

        commitService = new CommitService(repository, config, storage, hasher);

        workspaceService = new WorkspaceService(repository, storage, hasher);

        branchService = new BranchService(repository, storage, hasher);

        historyService = new HistoryService(repository, storage, new DiffEngine());

        resetService = new ResetService(repositoryService.getRepository(), storage);

        mergeService = new MergeService(repositoryService.getRepository(), repositoryService.getConfig(), storage, hasher);

        revertService = new RevertService(repository, config, storage, hasher, commitService);

        remoteService = new RemoteService(repository, config, storage, hasher);

        autoCommitService = new AutoCommitService(repositoryService.getRepository(), repositoryService.getConfig(), storage, new GroqService());

        explainService = new ExplainService(new GroqService());

        voiceCommitService = new VoiceCommitService(repositoryService.getRepository(), storage, workingArea);
    }
    private MyArrayList<String> parseCommand(String input) {

        MyArrayList<String> parts = new MyArrayList<>();
        StringBuilder current = new StringBuilder();

        boolean insideQuotes = false;
        boolean tokenStarted = false;
        char quoteChar = '\0';

        for (int i = 0; i < input.length(); i++) {

            char c = input.charAt(i);

            if (insideQuotes) {

                if (c == '\\' && i + 1 < input.length()
                        && (input.charAt(i + 1) == quoteChar
                        || input.charAt(i + 1) == '\\')) {

                    current.append(input.charAt(++i));

                } else if (c == quoteChar) {

                    insideQuotes = false;

                } else {

                    current.append(c);
                }

            } else {

                if (c == '"' || c == '\'') {

                    insideQuotes = true;
                    quoteChar = c;
                    tokenStarted = true;

                } else if (Character.isWhitespace(c)) {

                    if (tokenStarted) {
                        parts.add(current.toString());
                        current.setLength(0);
                        tokenStarted = false;
                    }

                } else {

                    current.append(c);
                    tokenStarted = true;
                }
            }
        }

        if (insideQuotes) {
            throw new VcsException("Missing closing quotation mark.");
        }

        if (tokenStarted) {
            parts.add(current.toString());
        }

        return parts;
    }
    private void requireSize(MyArrayList<String> parts, int expected) {

        if (parts.size() != expected) {
            throw new VcsException("Invalid command format.");
        }
    }
    private void ensureRepositoryReady() {

        if (!repositoryService.isInitialized() || commitService == null) {

            throw new VcsException(
                    "Repository is not initialized. Run 'git init' first."
            );
        }
    }
    private String joinParts(MyArrayList<String> parts, int start) {

        StringBuilder result = new StringBuilder();

        for (int i = start; i < parts.size(); i++) {

            if (i > start) {
                result.append(" ");
            }

            result.append(parts.get(i));
        }

        return result.toString();
    }
    private int parsePullRequestId(String value) {
        try {
            return Integer.parseInt(value);

        } catch (NumberFormatException e) {
            throw new VcsException("Pull request ID must be a number.");
        }
    }

}
