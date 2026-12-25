package view;

import java.util.Scanner;

public class ConsoleView {

    private final Scanner scanner;

    public ConsoleView() {
        scanner = new Scanner(System.in);
    }

    public String readCommand(String currentDirectory) {

        System.out.print(
                ConsoleColors.BOLD + ConsoleColors.WHITE + "mygit:"
                        + ConsoleColors.RESET
                        + ConsoleColors.BLUE + currentDirectory
                        + ConsoleColors.RESET
                        + ConsoleColors.BOLD + ConsoleColors.GRAY + " $ "
                        + ConsoleColors.RESET
        );

        return scanner.nextLine().trim();
    }

    public String readInput(String message) {

        System.out.print(
                ConsoleColors.BOLD + ConsoleColors.CYAN
                        + message
                        + ConsoleColors.RESET
        );

        return scanner.nextLine().trim();
    }

    public boolean readConfirmation(String message) {

        System.out.print(
                ConsoleColors.BOLD + ConsoleColors.YELLOW
                        + message
                        + ConsoleColors.CYAN + " (y/n): "
                        + ConsoleColors.RESET
        );

        String answer = scanner.nextLine().trim();
        return answer.equalsIgnoreCase("y");
    }

    public void print(String message) {
        System.out.println(message);
    }

    public void printSuccess(String message) {
        printStyled(ConsoleColors.GREEN, "✓ ", message);
    }

    public void printError(String message) {
        printStyled(ConsoleColors.RED, "✗ Error: ", message);
    }

    public void printWarning(String message) {
        printStyled(ConsoleColors.YELLOW, "! ", message);
    }

    public void printInfo(String message) {
        printStyled(ConsoleColors.BLUE, "ℹ ", message);
    }

    public void printSection(String title) {
        System.out.println();
        System.out.println(
                ConsoleColors.BOLD +
                        ConsoleColors.CYAN +
                        "━━ " + title + " ━━" +
                        ConsoleColors.RESET
        );
    }

    private void printStyled(String color, String prefix, String message) {
        System.out.println();
        System.out.println(color + prefix + message + ConsoleColors.RESET);
        System.out.println();
    }

    public void showWelcome() {

        System.out.println();

        System.out.println(ConsoleColors.CYAN + ConsoleColors.BOLD);
        System.out.println("  __  __         ____ _ _");
        System.out.println(" |  \\/  |_   _  / ___(_) |_");
        System.out.println(" | |\\/| | | | | | |  _| | __|");
        System.out.println(" | |  | | |_| | | |_| | | |_");
        System.out.println(" |_|  |_|\\__, |  \\____|_|\\__|");
        System.out.println("         |___/");
        System.out.println(ConsoleColors.RESET);

        System.out.println(ConsoleColors.BOLD + "        MyGit - Version Control System" + ConsoleColors.RESET);
        System.out.println(ConsoleColors.BLUE + "  ----------------------------------------" + ConsoleColors.RESET);

        System.out.println("  Type " + ConsoleColors.GREEN + "help" + ConsoleColors.RESET
                + " to see available commands.");

        System.out.println("  Type " + ConsoleColors.YELLOW + "exit" + ConsoleColors.RESET
                + " to quit the application.");

        System.out.println();
    }

    public void showHelp() {

        System.out.println();

        printHelpSection("Repository");
        System.out.println("  init");
        System.out.println("  register <name> <email>");

        printHelpSection("Workspace");
        System.out.println("  add <path>");
        System.out.println("  git rm <file-path>");
        System.out.println("  ls-files");
        System.out.println("  status");
        System.out.println("  restore <file-path>");
        System.out.println("  restore --staged <file-path>");
        System.out.println("  write [-a] <file> \"<text>\"");
        System.out.println("  touch <file>");
        System.out.println("  mkdir <dir>");
        System.out.println("  cat <file>");
        System.out.println("  cd <dir>");
        System.out.println("  ls [dir]");
        System.out.println("  rm [-r] <path>");
        System.out.println("  tree [dir]");

        printHelpSection("Commit");
        System.out.println("  commit -m \"message\"");
        System.out.println("  commit --auto");
        System.out.println("  commit --voice");

        printHelpSection("Branch");
        System.out.println("  branch");
        System.out.println("  branch <name>");
        System.out.println("  checkout <branch-or-commit>");

        printHelpSection("Merge");
        System.out.println("  merge <source-branch>");
        System.out.println("  merge --abort");
        System.out.println("  conflict resolve <file-path> --use <ours | theirs | manual>");

        printHelpSection("History");
        System.out.println("  log");
        System.out.println("  show <commit-id>");
        System.out.println("  search <keyword>");
        System.out.println("  search --prefix <prefix>");
        System.out.println("  revert <commit-id>");
        System.out.println("  reset [--soft | --mixed | --hard] <commit-id>");
        System.out.println("  reset --undo");

        printHelpSection("Remote");
        System.out.println("  remote <remote-path>");
        System.out.println("  push <branch-name>");
        System.out.println("  pull <branch-name>");
        System.out.println("  pull-request <source> <target> -m \"<title>\"");
        System.out.println("  pull-request --list");
        System.out.println("  pull-request --reject <id>");
        System.out.println("  pull-request --accept <id>");
        System.out.println("  clone <remote-path> <local-path>");

        printHelpSection("Diff");
        System.out.println("  diff [path]");
        System.out.println("  diff --staged [path]");

        printHelpSection("General");
        System.out.println("  help");
        System.out.println("  exit");

        System.out.println();
    }

    private void printHelpSection(String title) {

        System.out.println();

        System.out.println(
                ConsoleColors.BOLD
                        + ConsoleColors.CYAN
                        + "  ━━ " + title + " ━━"
                        + ConsoleColors.RESET
        );
    }

    public void printStatus(String status) {

        System.out.println();

        String[] lines = status.split("\\R");

        String sectionColor = ConsoleColors.RESET;

        for (String line : lines) {

            String trimmedLine = line.trim();

            if (trimmedLine.startsWith("On branch")) {

                System.out.println(
                        ConsoleColors.BOLD
                                + ConsoleColors.CYAN
                                + line
                                + ConsoleColors.RESET
                );

            } else if (trimmedLine.startsWith("Merge in progress")) {

                System.out.println(ConsoleColors.YELLOW + line + ConsoleColors.RESET);

            } else if (trimmedLine.equals("Unresolved conflicts:")) {

                System.out.println(ConsoleColors.RED + line + ConsoleColors.RESET);

            } else if (trimmedLine.equals("Staged:")) {

                sectionColor = ConsoleColors.GREEN;

                System.out.println(
                        ConsoleColors.BOLD + sectionColor
                                + line + ConsoleColors.RESET
                );

            } else if (trimmedLine.equals("Modified:")) {

                sectionColor = ConsoleColors.YELLOW;

                System.out.println(
                        ConsoleColors.BOLD + sectionColor
                                + line + ConsoleColors.RESET
                );

            } else if (trimmedLine.equals("Deleted:")) {

                sectionColor = ConsoleColors.RED;

                System.out.println(
                        ConsoleColors.BOLD + sectionColor
                                + line + ConsoleColors.RESET
                );

            } else if (trimmedLine.equals("Untracked:")) {

                sectionColor = ConsoleColors.BLUE;

                System.out.println(
                        ConsoleColors.BOLD + sectionColor
                                + line + ConsoleColors.RESET
                );

            } else if (trimmedLine.equals("Working tree clean.")) {

                System.out.println(
                        ConsoleColors.GREEN + ConsoleColors.BOLD
                                + "✓ " + trimmedLine
                                + ConsoleColors.RESET
                );

            } else if (trimmedLine.equals("(none)")) {

                System.out.println(ConsoleColors.WHITE + line + ConsoleColors.RESET);

            } else if (trimmedLine.startsWith("ADDED:")) {

                System.out.println(ConsoleColors.GREEN + line + ConsoleColors.RESET);

            } else if (trimmedLine.startsWith("MODIFIED:")) {

                System.out.println(ConsoleColors.YELLOW + line + ConsoleColors.RESET);

            } else if (trimmedLine.startsWith("DELETED:")) {

                System.out.println(ConsoleColors.RED + line + ConsoleColors.RESET);

            } else {

                System.out.println(sectionColor + line + ConsoleColors.RESET);
            }
        }

        System.out.println();
    }

    public void printLog(String log) {

        System.out.println();

        if (log == null || log.trim().equals("No commits yet")) {
            printWarning("No commits yet.");
            return;
        }

        String[] lines = log.split("\\R");

        boolean insideMessage = false;

        for (String line : lines) {

            String trimmedLine = line.trim();

            if (trimmedLine.startsWith("Commit:")) {

                String commitId = trimmedLine.substring("Commit:".length()).trim();

                System.out.println(
                        ConsoleColors.BOLD
                                + ConsoleColors.CYAN
                                + "● Commit: "
                                + commitId
                                + ConsoleColors.RESET
                );

            } else if (trimmedLine.startsWith("Author:")) {

                System.out.println(ConsoleColors.WHITE + line + ConsoleColors.RESET);

            } else if (trimmedLine.startsWith("Date:")) {

                System.out.println(ConsoleColors.PURPLE + line + ConsoleColors.RESET);

            } else if (trimmedLine.startsWith("Message:")) {

                insideMessage = true;
                System.out.println(ConsoleColors.GREEN + line + ConsoleColors.RESET);

            } else if (trimmedLine.startsWith("---")) {

                insideMessage = false;
                System.out.println(ConsoleColors.BLUE + line + ConsoleColors.RESET);
                System.out.println();

            }else if (insideMessage) {

                System.out.println(ConsoleColors.GREEN + line + ConsoleColors.RESET);
            } else {

                System.out.println(line);
            }
        }

        System.out.println();
    }

    public void printDiff(String diff) {

        System.out.println();

        if (diff == null || diff.equals("No differences found.")) {
            printInfo("No differences found.");
            return;
        }

        String[] lines = diff.split("\\R", -1);

        for (String line : lines) {

            if (line.startsWith("ADDED:")) {

                System.out.println(ConsoleColors.GREEN + ConsoleColors.BOLD + line + ConsoleColors.RESET);

            } else if (line.startsWith("DELETED:")) {

                System.out.println(ConsoleColors.RED + ConsoleColors.BOLD + line + ConsoleColors.RESET);

            } else if (line.startsWith("MODIFIED:")) {

                System.out.println(ConsoleColors.YELLOW + ConsoleColors.BOLD + line + ConsoleColors.RESET);

            } else if (line.startsWith("+")) {

                System.out.println(ConsoleColors.GREEN + line + ConsoleColors.RESET);

            } else if (line.startsWith("-")) {

                System.out.println(ConsoleColors.RED + line + ConsoleColors.RESET);

            } else if (line.startsWith(" ")) {

                System.out.println(ConsoleColors.GRAY + line + ConsoleColors.RESET);

            } else {
                System.out.println(line);
            }
        }

        System.out.println();
    }

    public void printBranches(String branches) {

        System.out.println();

        if (branches == null || branches.trim().equals("No branches found.")) {
            printWarning("No branches found.");
            return;
        }

        String[] lines = branches.split("\\R");

        for (String line : lines) {

            String trimmedLine = line.trim();

            if (trimmedLine.equals("Branch Tree:")) {

                System.out.println(
                        ConsoleColors.BOLD
                                + ConsoleColors.CYAN
                                + "🌿 " + trimmedLine
                                + ConsoleColors.RESET
                );

            } else if (trimmedLine.startsWith("HEAD is detached")) {

                System.out.println(ConsoleColors.YELLOW + line + ConsoleColors.RESET);

            } else if (trimmedLine.endsWith("*")) {

                System.out.println(
                        ConsoleColors.BOLD
                                + ConsoleColors.GREEN
                                + line
                                + ConsoleColors.RESET
                );

            } else {

                System.out.println(ConsoleColors.WHITE + line + ConsoleColors.RESET);
            }
        }

        System.out.println();
    }

    public void printShow(String show) {

        System.out.println();

        if (show == null || show.isBlank()) {
            printWarning("No commit information found.");
            return;
        }

        String[] lines = show.split("\\R", -1);

        boolean insideMessage = false;

        for (String line : lines) {

            String trimmedLine = line.trim();

            if (trimmedLine.startsWith("Commit:")) {

                System.out.println(
                        ConsoleColors.BOLD + ConsoleColors.CYAN
                                + "● " + line + ConsoleColors.RESET
                );

            } else if (trimmedLine.startsWith("Parent:")) {

                System.out.println(ConsoleColors.GRAY + line + ConsoleColors.RESET);

            } else if (trimmedLine.startsWith("Author:")) {

                System.out.println(ConsoleColors.WHITE + line + ConsoleColors.RESET);

            } else if (trimmedLine.startsWith("Date:")) {

                System.out.println(ConsoleColors.PURPLE + line + ConsoleColors.RESET);

            } else if (trimmedLine.startsWith("Message:")) {

                insideMessage = true;
                System.out.println(ConsoleColors.GREEN + line + ConsoleColors.RESET);

            } else if (trimmedLine.equals("Changes:")) {

                insideMessage = false;
                System.out.println();
                System.out.println(
                        ConsoleColors.BOLD + ConsoleColors.CYAN
                                + "Changes:" + ConsoleColors.RESET
                );

            }else if (insideMessage) {

                System.out.println(ConsoleColors.GREEN + line + ConsoleColors.RESET);

            } else if (trimmedLine.startsWith("Added:")) {

                System.out.println(
                        ConsoleColors.BOLD + ConsoleColors.GREEN
                                + line + ConsoleColors.RESET
                );

            } else if (trimmedLine.startsWith("Modified:")) {

                System.out.println(
                        ConsoleColors.BOLD + ConsoleColors.YELLOW
                                + line + ConsoleColors.RESET
                );

            } else if (trimmedLine.startsWith("Deleted:")) {

                System.out.println(
                        ConsoleColors.BOLD + ConsoleColors.RED
                                + line + ConsoleColors.RESET
                );

            } else if (line.startsWith("+")) {

                System.out.println(ConsoleColors.GREEN + line + ConsoleColors.RESET);

            } else if (line.startsWith("-")) {

                System.out.println(ConsoleColors.RED + line + ConsoleColors.RESET);

            } else if (line.startsWith(" ")) {

                System.out.println(ConsoleColors.GRAY + line + ConsoleColors.RESET);

            } else {

                System.out.println(line);
            }
        }

        System.out.println();
    }

    public void printMergeResult(String result) {

        System.out.println();

        if (result == null || result.isBlank()) {
            printWarning("No merge information available.");
            return;
        }

        String[] lines = result.split("\\R");

        if (lines[0].equals("Merge completed successfully.")) {

            printSuccess(lines[0]);

        } else if (lines[0].equals("Already up to date.")) {

            printInfo(lines[0]);

        } else if (lines[0].startsWith("Merge stopped. Conflicts:")) {

            System.out.println(
                    ConsoleColors.BOLD + ConsoleColors.YELLOW
                            + "! " + lines[0] + ConsoleColors.RESET
            );

            for (int i = 1; i < lines.length; i++) {

                if (lines[i].startsWith("- ")) {

                    System.out.println(ConsoleColors.RED + lines[i] + ConsoleColors.RESET);
                }
            }

        } else {

            print(result);
        }

        System.out.println();
    }

    public void printConflictResult(String result) {

        System.out.println();

        if (result == null || result.isBlank()) {
            printWarning("No conflict information available.");
            return;
        }

        if (result.startsWith("Resolved:")) {

            printSuccess(result);

        } else if (result.equals("All conflicts resolved. Merge commit created.")) {

            System.out.println(
                    ConsoleColors.BOLD + ConsoleColors.BRIGHT_GREEN
                            + "✓ " + result + ConsoleColors.RESET
            );

        } else {

            print(result);
        }

        System.out.println();
    }

    public void printPullRequests(String result) {

        System.out.println();

        if (result == null || result.isBlank()
                || result.trim().equals("No pull requests found.")) {

            printWarning("No pull requests found.");
            return;
        }

        String[] lines = result.split("\\R");

        for (String line : lines) {

            String trimmedLine = line.trim();

            if (trimmedLine.startsWith("ID:")) {

                System.out.println(
                        ConsoleColors.BOLD + ConsoleColors.CYAN
                                + "● " + line + ConsoleColors.RESET
                );

            } else if (trimmedLine.startsWith("Title:")) {

                System.out.println(ConsoleColors.GREEN + line + ConsoleColors.RESET);

            } else if (trimmedLine.startsWith("Source:")) {

                System.out.println(ConsoleColors.WHITE + line + ConsoleColors.RESET);

            } else if (trimmedLine.startsWith("Target:")) {

                System.out.println(ConsoleColors.WHITE + line + ConsoleColors.RESET);

            } else if (trimmedLine.startsWith("Status:")) {

                if (trimmedLine.endsWith("OPEN")) {

                    System.out.println(
                            ConsoleColors.BOLD + ConsoleColors.BRIGHT_GREEN
                                    + line + ConsoleColors.RESET
                    );

                } else if (trimmedLine.endsWith("MERGED")) {

                    System.out.println(
                            ConsoleColors.BOLD + ConsoleColors.BLUE
                                    + line + ConsoleColors.RESET
                    );

                } else if (trimmedLine.endsWith("REJECTED")) {

                    System.out.println(
                            ConsoleColors.BOLD + ConsoleColors.RED
                                    + line + ConsoleColors.RESET
                    );

                } else {
                    System.out.println(line);
                }

            } else if (trimmedLine.startsWith("---")) {

                System.out.println(ConsoleColors.GRAY + line + ConsoleColors.RESET);

                System.out.println();

            } else {

                System.out.println(line);
            }
        }

        System.out.println();
    }

    public void printSearch(String result) {

        System.out.println();

        if (result == null || result.trim().isEmpty()) {
            printWarning("No search results.");
            return;
        }

        if (result.equals("No matching commits found.")) {
            printInfo(result);
            return;
        }

        if (result.equals("Search keyword cannot be empty.")
                || result.equals("Search prefix cannot be empty.")) {
            printWarning(result);
            return;
        }

        String[] lines = result.split("\\R");
        boolean insideMessage = false;

        for (String line : lines) {

            String trimmedLine = line.trim();

            if (trimmedLine.startsWith("---")) {

                insideMessage = false;
                System.out.println(ConsoleColors.GRAY + line + ConsoleColors.RESET);

            } else if (trimmedLine.startsWith("Search results for:") || trimmedLine.startsWith("Prefix search:")) {

                insideMessage = false;
                System.out.println(
                        ConsoleColors.BOLD + ConsoleColors.CYAN
                                + line + ConsoleColors.RESET
                );

            } else if (trimmedLine.equals("Matching branches:") || trimmedLine.equals("Matching commits:")) {

                insideMessage = false;
                System.out.println(
                        ConsoleColors.BOLD + ConsoleColors.CYAN
                                + line + ConsoleColors.RESET
                );

            } else if (trimmedLine.startsWith("Commit:")) {

                insideMessage = false;
                System.out.println(ConsoleColors.BOLD + ConsoleColors.CYAN + line + ConsoleColors.RESET);

            } else if (trimmedLine.startsWith("Score:")) {

                insideMessage = false;
                System.out.println(ConsoleColors.YELLOW + line + ConsoleColors.RESET);

            } else if (trimmedLine.startsWith("Date:")) {

                insideMessage = false;
                System.out.println(ConsoleColors.PURPLE + line + ConsoleColors.RESET);

            } else if (trimmedLine.startsWith("Message:")) {

                insideMessage = true;
                System.out.println(ConsoleColors.GREEN + line + ConsoleColors.RESET);

            } else if (insideMessage) {

                System.out.println(ConsoleColors.GREEN + line + ConsoleColors.RESET);

            } else if (trimmedLine.startsWith("No matching")) {

                System.out.println(ConsoleColors.YELLOW + line + ConsoleColors.RESET);

            } else if (!trimmedLine.isEmpty() && !trimmedLine.startsWith(" ")) {

                System.out.println(ConsoleColors.BLUE + line + ConsoleColors.RESET);

            } else {

                System.out.println(line);
            }
        }

        System.out.println();
    }

    public void printFileList(String result) {

        System.out.println();

        if (result == null || result.trim().isEmpty()
                || result.equals("No tracked files.")) {
            printInfo("No tracked files.");
            return;
        }

        System.out.println(
                ConsoleColors.BOLD + ConsoleColors.CYAN
                        + "Tracked Files:" + ConsoleColors.RESET
        );

        String[] files = result.split("\\R");

        for (String file : files) {

            System.out.println(
                    ConsoleColors.GREEN + "  ✓ "
                            + file + ConsoleColors.RESET
            );
        }

        System.out.println();
    }

    public void printTree(String result) {

        System.out.println();

        if (result == null || result.trim().isEmpty()) {
            printInfo("Directory is empty.");
            return;
        }

        String[] lines = result.split("\\R");

        System.out.println(
                ConsoleColors.BOLD + ConsoleColors.CYAN
                        + lines[0] + ConsoleColors.RESET
        );

        for (int i = 1; i < lines.length; i++) {

            String line = lines[i];

            if (line.trim().isEmpty()) {
                continue;
            }

            int branchIndex = line.lastIndexOf("├──");

            if (branchIndex == -1) {
                branchIndex = line.lastIndexOf("└──");
            }

            if (branchIndex == -1) {
                System.out.println(line);
                continue;
            }

            String prefix = line.substring(0, branchIndex + 3);
            String name = line.substring(branchIndex + 3);

            System.out.println(
                    ConsoleColors.GRAY + prefix + ConsoleColors.RESET
                            + ConsoleColors.WHITE + name + ConsoleColors.RESET
            );
        }

        System.out.println();
    }

    public void printExplanation(String explanation) {

        System.out.println();

        System.out.println(
                ConsoleColors.BOLD + ConsoleColors.CYAN
                        + "━━ Error Explanation ━━"
                        + ConsoleColors.RESET
        );

        if (explanation == null || explanation.isBlank()) {
            printWarning("No explanation received.");
            return;
        }

        String[] lines = explanation.split("\\R", -1);

        for (String line : lines) {

            if (line.isBlank()) {
                System.out.println();
            } else {
                System.out.println(
                        ConsoleColors.WHITE + "  " + line
                                + ConsoleColors.RESET
                );
            }
        }

        System.out.println();
    }

    public void printCommitMessage(String title, String message) {

        System.out.println();

        System.out.println(
                ConsoleColors.BOLD + ConsoleColors.CYAN
                        + "━━ " + title + " ━━"
                        + ConsoleColors.RESET
        );

        if (message == null || message.isBlank()) {
            printWarning("Commit message is empty.");
            return;
        }

        String[] lines = message.split("\\R", -1);

        for (String line : lines) {

            System.out.println(
                    ConsoleColors.GREEN + "  " + line
                            + ConsoleColors.RESET
            );
        }

        System.out.println();
    }

    public void printDirectoryListing(String listing) {

        System.out.println();

        if (listing == null || listing.isBlank()
                || listing.trim().equals("Directory is empty.")) {
            printInfo("Directory is empty.");
            return;
        }

        System.out.println(
                ConsoleColors.BOLD + ConsoleColors.CYAN
                        + "  Directory Contents"
                        + ConsoleColors.RESET
        );

        String[] entries = listing.split("\\R");

        for (String entry : entries) {

            if (entry.endsWith("/")) {

                System.out.println(
                        ConsoleColors.BOLD + ConsoleColors.BLUE
                                + "  📁 " + entry
                                + ConsoleColors.RESET
                );

            } else {

                System.out.println(
                        ConsoleColors.WHITE
                                + "  📄 " + entry
                                + ConsoleColors.RESET
                );
            }
        }

        System.out.println();
    }

    public void printFileContent(String path, String content) {

        System.out.println();

        System.out.println(
                ConsoleColors.BOLD + ConsoleColors.CYAN
                        + "━━ File: " + path + " ━━"
                        + ConsoleColors.RESET
        );

        if (content == null || content.isEmpty()) {
            printInfo("File is empty.");
            return;
        }

        String[] lines = content.split("\\R", -1);

        for (int i = 0; i < lines.length; i++) {

            System.out.printf(
                    "%s%3d │ %s%s%s%n",
                    ConsoleColors.GRAY,
                    i + 1,
                    ConsoleColors.RESET,
                    ConsoleColors.WHITE + lines[i],
                    ConsoleColors.RESET
            );
        }

        System.out.println();
    }

    public void close() {
        scanner.close();
    }
}
