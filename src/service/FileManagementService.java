package service;

import datastructures.FileTree;
import datastructures.MyArrayList;
import exceptions.VcsException;
import storage.FileManager;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;

public class FileManagementService {

    private final Path workingArea;
    private Path currentDirectory;
    private final FileManager fileManager;

    public FileManagementService(Path workingArea) {
        this.workingArea = workingArea.toAbsolutePath().normalize();
        this.currentDirectory = this.workingArea;
        this.fileManager = new FileManager();
    }

    private Path resolvePath(String input) {
        if(input == null || input.trim().isEmpty()) {
            throw new VcsException("Path cannot be empty.");
        }

        try {
            Path inputPath = Path.of(input);

            if (inputPath.isAbsolute()) {
                throw new VcsException("Absolute paths are not allowed.");
            }

            Path result = currentDirectory.resolve(inputPath).normalize();

            if (!result.startsWith(workingArea)) {
                throw new VcsException("You cannot leave the Working Area.");
            }

            if (containsGitDirectory(result)) {
                throw new VcsException("Access to .mygit is not allowed.");
            }

            return result;

        } catch (InvalidPathException e) {
            throw new VcsException("Invalid path.");
        }
    }

    private boolean containsGitDirectory(Path path) {

        Path relativePath = workingArea.relativize(path);

        for (Path part : relativePath) {
            if (part.toString().equalsIgnoreCase(".mygit")) {
                return true;
            }
        }

        return false;
    }

    public String getCurrentDirectoryDisplay() {

        Path relativePath = workingArea.relativize(currentDirectory);
        if (relativePath.toString().isEmpty()) return "/";

        return "/" + relativePath.toString().replace("\\", "/");
    }

    public String toWorkingAreaRelativePath(String input) {

        Path path = resolvePath(input);
        if (path.equals(workingArea)) return ".";

        return workingArea.relativize(path).toString().replace("\\", "/");
    }

    public void write(String path, String content, boolean append) {

        Path target = resolvePath(path);

        if (fileManager.isDirectory(target)) {
            throw new VcsException("Cannot write to a directory.");
        }

        String text = content.replace("\\n", "\n");

        if (append && fileManager.exists(target)) {
            String oldContent = fileManager.readFile(target);
            text = oldContent + text;
        }

        fileManager.writeFile(target, text);
    }

    public void touch(String path) {

        Path target = resolvePath(path);

        if (fileManager.isDirectory(target)) {
            throw new VcsException("A directory with this name already exists.");
        }

        if (!fileManager.exists(target)) {
            fileManager.writeFile(target, "");
        }
    }

    public void mkdir(String path) {

        Path target = resolvePath(path);

        if (fileManager.exists(target) && !fileManager.isDirectory(target)) {
            throw new VcsException("A file with this name already exists.");
        }

        fileManager.createDirectories(target);
    }

    public String cat(String path) {

        Path target = resolvePath(path);

        if (!fileManager.isFile(target)) {
            throw new VcsException("File not found: " + path);
        }

        return fileManager.readFile(target);
    }

    public void cd(String path) {

        if (path.equals("/")) {
            currentDirectory = workingArea;
            return;
        }

        Path target = resolvePath(path);

        if (!fileManager.isDirectory(target)) {
            throw new VcsException("Directory not found: " + path);
        }

        currentDirectory = target;
    }

    public String ls(String path) {

        Path target = path == null ? currentDirectory : resolvePath(path);

        if (!fileManager.isDirectory(target)) {
            throw new VcsException("Not a directory.");
        }

        MyArrayList<Path> entries = fileManager.listFiles(target);
        StringBuilder result = new StringBuilder();

        for (int i = 0; i < entries.size(); i++) {

            Path entry = entries.get(i);

            if (containsGitDirectory(entry)) continue;

            result.append(entry.getFileName());

            if (fileManager.isDirectory(entry)) {
                result.append("/");
            }

            result.append("\n");
        }

        if (result.length() == 0) return "Directory is empty.";

        return result.toString().trim();
    }

    public void rm(String path, boolean recursive) {

        Path target = resolvePath(path);

        if (target.equals(workingArea)) {
            throw new VcsException("Cannot remove the Working Area root.");
        }

        if (!fileManager.exists(target)) {
            throw new VcsException("Path not found: " + path);
        }

        if (fileManager.isDirectory(target)) {
            if (!recursive) {
                throw new VcsException("Use rm -r to remove a directory.");
            }
            fileManager.deleteDirectory(target);

        } else {
            fileManager.deleteFile(target);
        }
    }

    public String tree(String path) {

        Path target = path == null ? currentDirectory : resolvePath(path);

        if (!fileManager.isDirectory(target)) {
            throw new VcsException("Not a directory.");
        }

        String rootName = target.getFileName() == null ? "/" : target.getFileName().toString();

        FileTree fileTree = new FileTree(rootName);

        MyArrayList<Path> paths = fileManager.walkFiles(target);

        for (int i = 0; i < paths.size(); i++) {

            Path currentPath = paths.get(i);

            if (currentPath.equals(target)) continue;

            if (containsGitDirectory(currentPath)) continue;

            String relativePath = target.relativize(currentPath).toString().replace("\\", "/");

            if (fileManager.isDirectory(currentPath)) {
                fileTree.addDirectory(relativePath);
            } else {
                fileTree.addFile(relativePath);
            }
        }

        return fileTree.toTreeString();
    }
}
