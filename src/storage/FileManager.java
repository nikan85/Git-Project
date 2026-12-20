package storage;

import datastructures.MyArrayList;
import exceptions.StorageException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.stream.Stream;

public class FileManager {

    public boolean exists(Path path) {
        return Files.exists(path);
    }

    public boolean isFile(Path path) {
        return Files.isRegularFile(path);
    }

    public boolean isDirectory(Path path) {
        return Files.isDirectory(path);
    }

    public void createDirectories(Path path) {
        try {
            Files.createDirectories(path);
        } catch (IOException e) {
            throw new StorageException("Could not create directory: " + path, e);
        }
    }

    public String readFile(Path path) {
        try {
            return Files.readString(path, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new StorageException("Could not read file: " + path, e);
        }
    }

    public void writeFile(Path path, String content) {
        try {
            Path parent = path.getParent();

            if(parent != null) {
                Files.createDirectories(parent);
            }

            Files.writeString(path, content, StandardCharsets.UTF_8);

        } catch (IOException e) {
            throw new StorageException("Could not write file: " + path, e);
        }
    }

    public void copyFile(Path source, Path destination) {
        try {
            Path parent = destination.getParent();

            if(parent != null) {
                Files.createDirectories(parent);
            }

            Files.copy(source, destination, StandardCopyOption.REPLACE_EXISTING);

        } catch (IOException e) {
            throw new StorageException("Could not copy file: " + source, e);
        }
    }

    public void deleteFile(Path path) {
        try {
            Files.deleteIfExists(path);

        } catch (IOException e) {
            throw new StorageException("Could not delete file: " + path, e);
        }
    }

    public MyArrayList<Path> listFiles(Path directory) {
        MyArrayList<Path> result = new MyArrayList<>();

        try (Stream<Path> stream = Files.list(directory)) {
            stream.forEach(result::add);

        } catch (IOException e) {
            throw new StorageException("Could not list directory: " + directory, e);
        }

        return result;
    }

    public MyArrayList<Path> walkFiles(Path directory) {
        MyArrayList<Path> result = new MyArrayList<>();

        try (Stream<Path> stream = Files.walk(directory)) {
            stream.forEach(result::add);

        } catch (IOException e) {
            throw new StorageException("Could not walk directory: " + directory, e);
        }

        return result;
    }

    public void deleteDirectory(Path directory) {
        MyArrayList<Path> paths = walkFiles(directory);

        for (int i = paths.size() - 1; i >= 0; i--) {
            deleteFile(paths.get(i));
        }
    }


    public byte[] readBytes(Path path) {
        try {
            return Files.readAllBytes(path);
        } catch (IOException e) {
            throw new StorageException("Could not read file: " + path, e);
        }
    }

    public void writeBytes(Path path, byte[] content) {
        try {
            Path parent = path.getParent();

            if (parent != null) {
                Files.createDirectories(parent);
            }

            Files.write(path, content);

        } catch (IOException e) {
            throw new StorageException("Could not write file: " + path, e);
        }
    }
}
