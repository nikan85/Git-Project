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
                  remove <path>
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

                Branch:
                  branch
                  branch <name>
                  checkout <branch-or-commit>

                History:
                  log
                  show <commit-id>
                  search <keyword>
                  search --prefix <prefix>
                  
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
