package view;

import algorithms.DiffEngine;
import algorithms.Hasher;
import core.Commit;
import datastructures.MyArrayList;
import exceptions.VcsException;
import service.*;

import java.nio.file.Path;

public class CLI {

    private final RepositoryService repositoryService;
    private final RepositoryStorageInterface storage;
    private final Hasher hasher;
    private final ConsoleView consoleView;

    private CommitService commitService;
    private WorkspaceService workspaceService;
    private BranchService branchService;
    private HistoryService historyService;

    private final FileManagementService fileManagementService;

    public CLI(RepositoryService repositoryService, RepositoryStorageInterface storage, Hasher hasher, ConsoleView consoleView, Path workingArea) {
        this.repositoryService = repositoryService;
        this.storage = storage;
        this.hasher = hasher;
        this.consoleView = consoleView;

        this.fileManagementService = new FileManagementService(workingArea);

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
            consoleView.print("Goodbye!");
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
                consoleView.print("Repository initialized successfully.");
                break;

            case "register":
                requireSize(parts, 4);
                repositoryService.register(parts.get(2), parts.get(3));
                consoleView.print("User registered successfully.");
                break;

            case "add":
                requireSize(parts, 3);
                ensureRepositoryReady();
                workspaceService.add(fileManagementService.toWorkingAreaRelativePath(parts.get(2)));
                consoleView.print("Files added to staging area.");
                break;

            case "remove":
                requireSize(parts, 3);
                ensureRepositoryReady();
                workspaceService.remove(fileManagementService.toWorkingAreaRelativePath(parts.get(2)));
                consoleView.print("File removed successfully.");
                break;

            case "commit":
                if (parts.size() != 4 || !parts.get(2).equals("-m")) {
                    throw new VcsException("Usage: git commit -m \"commit message\"");
                }

                ensureRepositoryReady();
                Commit newCommit = commitService.commit(parts.get(3));
                historyService.indexCommit(newCommit);
                consoleView.print("Commit created successfully.");
                break;

            case "branch":
                ensureRepositoryReady();

                if (parts.size() == 2) {
                    consoleView.print(branchService.listBranches());
                } else if (parts.size() == 3) {
                    branchService.createBranch(parts.get(2));
                    historyService.indexBranch(repositoryService.getRepository().getBranches().getBranch(parts.get(2)));
                    consoleView.print("Branch created successfully.");

                } else {
                    throw new VcsException("Usage: git branch [branch-name]");
                }
                break;

            case "checkout":
                requireSize(parts, 3);
                ensureRepositoryReady();
                branchService.checkout(parts.get(2));
                consoleView.print("Checkout completed successfully.");
                break;

            case "log":
                requireSize(parts, 2);
                ensureRepositoryReady();
                consoleView.print(historyService.log());
                break;

            case "show":
                requireSize(parts, 3);
                ensureRepositoryReady();
                consoleView.print(historyService.show(parts.get(2)));
                break;

            case "search":
                if (parts.size() < 3) {
                    throw new VcsException("Usage: git search \"keyword\" OR git search --prefix \"prefix\"");
                }
                ensureRepositoryReady();

                if (parts.size() == 4 && parts.get(2).equals("--prefix")) {
                    consoleView.print(historyService.searchPrefix(parts.get(3)));
                } else {
                    String keyword = joinParts(parts, 2);
                    consoleView.print(historyService.search(keyword));
                }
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
                consoleView.print(workspaceService.diff(stagedOnly, diffPath));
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
                consoleView.print("File written successfully.");
                break;

            case "touch":
                requireSize(parts, 2);
                fileManagementService.touch(parts.get(1));
                consoleView.print("File created successfully.");
                break;

            case "mkdir":
                requireSize(parts, 2);
                fileManagementService.mkdir(parts.get(1));
                consoleView.print("Directory created successfully.");
                break;

            case "cat":
                requireSize(parts, 2);
                consoleView.print(fileManagementService.cat(parts.get(1)));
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
                consoleView.print(fileManagementService.ls(lsPath));
                break;

            case "rm":
                if (parts.size() == 2) {
                    fileManagementService.rm(parts.get(1), false);
                } else if (parts.size() == 3 && parts.get(1).equals("-r")) {
                    fileManagementService.rm(parts.get(2), true);
                } else {
                    throw new VcsException("Usage: rm [-r] <path>");
                }
                consoleView.print("Removed successfully.");
                break;

            case "tree":
                if (parts.size() > 2) {
                    throw new VcsException("Usage: tree [directory]");
                }
                String treePath = parts.size() == 2 ? parts.get(1) : null;
                consoleView.print(fileManagementService.tree(treePath));
                break;

            default:
                throw new VcsException("Unknown command. Type 'help' to see available commands.");
        }
    }
    private void refreshServices() {

        var repository = repositoryService.getRepository();
        var config = repositoryService.getConfig();

        commitService = new CommitService(repository, config, storage, hasher);

        workspaceService = new WorkspaceService(repository, storage, hasher);

        branchService = new BranchService(repository, storage, hasher);

        historyService = new HistoryService(repository, storage, new DiffEngine());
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

}
