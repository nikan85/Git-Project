package view;

import algorithms.Hasher;
import service.RepositoryService;
import storage.RepositoryStorage;

import java.nio.file.Path;

public class Main {
    public static void main(String[] args) {

        Path workingArea;

        if(args.length > 0) {
            workingArea = Path.of(args[0]);
        } else {
            workingArea = Path.of(".");
        }

        RepositoryStorage storage = new RepositoryStorage(workingArea);

        RepositoryService repositoryService = new RepositoryService(storage);

        Hasher hasher = new Hasher();
        ConsoleView consoleView = new ConsoleView();

        CLI cli = new CLI(repositoryService, storage, hasher, consoleView, workingArea);

        cli.run();
    }
}
