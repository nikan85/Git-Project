package view;

import java.util.Scanner;

public class ConsoleView {

    private final Scanner scanner;

    public ConsoleView() {
        scanner = new Scanner(System.in);
    }

    public String readCommand(String currentDirectory) {
        System.out.print("mygit:" + currentDirectory + "$ ");
        return scanner.nextLine().trim();
    }

    public String readInput(String message) {
        System.out.print(message);
        return scanner.nextLine().trim();
    }

    public boolean readConfirmation(String message) {
        System.out.print(message + " (y/n): ");
        String answer = scanner.nextLine().trim();

        return answer.equalsIgnoreCase("y");
    }

    public void print(String message) {
        System.out.println(message);
    }

    public void printError(String message) {
        System.out.println("Error: " + message);
    }

    public void showWelcome() {
        System.out.println("Welcome to MyGit!");
        System.out.println("Type 'help' to see available commands.");
        System.out.println("Type 'exit' to quit.");
    }

    public void showHelp() {
        System.out.println("""
                Available commands:

                Repository:
                  init
                  register <name> <email>

                Workspace:
                  add <path>
                  git rm <file-path>
                  ls-files
                  status
                  restore <file-path>
                  restore --staged <file-path>
                  write [-a] <file> "<text>"
                  touch <file>
                  mkdir <dir>
                  cat <file>
                  cd <dir>
                  ls [dir]
                  rm [-r] <path>
                  tree [dir]
                  
                Commit:
                  commit -m "message"
                  commit --auto
                  commit --voice

                Branch:
                  branch
                  branch <name>
                  checkout <branch-or-commit>
                  Merge:
                     merge <source-branch>
                     merge --abort
                     conflict resolve <file-path> --use <ours | theirs | manual>

                History:
                  log
                  show <commit-id>
                  search <keyword>
                  search --prefix <prefix>
                  revert <commit-id>
                  reset [--soft | --mixed | --hard] <commit-id>
                  reset --undo
                  
                Remote:
                  remote <remote-path>
                  push <branch-name>
                  pull <branch-name>
                  pull-request <source> <target> -m "<title>"
                  pull-request --list
                  pull-request --reject <id>
                  pull-request --accept <id>
                  clone <remote-path> <local-path>
                 
                Diff:
                  diff [path]
                  diff --staged [path]

                General:
                  help
                  exit
                """);
    }

    public void close() {
        scanner.close();
    }
}
