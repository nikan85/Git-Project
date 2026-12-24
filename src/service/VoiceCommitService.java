
package service;

import core.Repository;
import core.StagingArea;
import exceptions.VcsException;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class VoiceCommitService {

    private final Repository repository;
    private final RepositoryStorageInterface storage;
    private final Path workingArea;

    public VoiceCommitService(Repository repository, RepositoryStorageInterface storage, Path workingArea) {
        this.repository = repository;
        this.storage = storage;
        this.workingArea = workingArea.toAbsolutePath().normalize();
    }

    public String generateCommitMessage() {

        StagingArea staging = repository.getStagingArea();

        if (staging.isEmpty()) {
            throw new VcsException("Nothing to commit. Staging area is empty.");
        }

        String toolPath = System.getenv("MYGIT_VOICE");

        if (toolPath == null || toolPath.isBlank()) {
            throw new VcsException("MYGIT_VOICE environment variable is not set.");
        }

        Path voiceTool = Paths.get(toolPath);

        if (!Files.isRegularFile(voiceTool)) {
            throw new VcsException("Voice tool file was not found: " + toolPath);
        }

        Path requestFile = workingArea.resolve(".mygit").resolve("VOICE_REQUEST.txt");

        try {

            StringBuilder request = new StringBuilder();

            staging.forEachEntry((path, entry) -> {

                request.append(entry.getType().name())
                        .append(" ")
                        .append(path)
                        .append("\n");

                if (entry.getType() != StagingArea.ChangeType.DELETED) {

                    byte[] content = storage.readStagedFile(path);

                    request.append("--- content ---\n");
                    request.append(new String(content, StandardCharsets.UTF_8));
                    request.append("\n");
                }

                request.append("\n");
            });

            Files.writeString(requestFile, request.toString(), StandardCharsets.UTF_8);

            ProcessBuilder processBuilder = new ProcessBuilder("python", voiceTool.toString(), requestFile.toString());

            processBuilder.directory(workingArea.toFile());

            Process process = processBuilder.start();

            StringBuilder output = new StringBuilder();
            StringBuilder error = new StringBuilder();

            BufferedReader outputReader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8));

            BufferedReader errorReader = new BufferedReader(new InputStreamReader(process.getErrorStream(), StandardCharsets.UTF_8));

            String line;

            while ((line = outputReader.readLine()) != null) {
                output.append(line).append("\n");
            }

            while ((line = errorReader.readLine()) != null) {
                error.append(line).append("\n");
            }

            int exitCode = process.waitFor();

            if (exitCode == 0) {
                String message = output.toString().trim();

                if (message.isEmpty()) {
                    throw new VcsException("Voice tool returned an empty commit message.");
                }

                return message;
            }

            if (exitCode == 1) {
                return null;
            }

            throw new VcsException("Voice tool failed: " + error.toString().trim());

        } catch (VcsException e) {
            throw e;

        } catch (Exception e) {
            throw new VcsException("Could not execute voice tool: " + e.getMessage());

        } finally {
            try {
                Files.deleteIfExists(requestFile);
            } catch (Exception ignored) {
            }
        }
    }
}
