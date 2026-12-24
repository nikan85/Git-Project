
package service;

import core.*;
import exceptions.*;

import java.nio.charset.StandardCharsets;

public class AutoCommitService {

    private final Repository repository;
    private final Config config;
    private final RepositoryStorageInterface storage;
    private final GroqService groqService;

    public AutoCommitService(Repository repository, Config config, RepositoryStorageInterface storage, GroqService groqService) {
        this.repository = repository;
        this.config = config;
        this.storage = storage;
        this.groqService = groqService;
    }

    public String generateCommitMessage() {

        validateCommitPreconditions();

        StringBuilder changes = new StringBuilder();

        StagingArea staging = repository.getStagingArea();

        staging.forEachEntry((path, entry) -> {

            changes.append(entry.getType().name())
                    .append(" ")
                    .append(path)
                    .append("\n");

            if (entry.getType() != StagingArea.ChangeType.DELETED) {

                byte[] fileBytes = storage.readStagedFile(path);

                String content = new String(fileBytes, StandardCharsets.UTF_8);

                changes.append("--- new content ---\n");
                changes.append(getFirst200Lines(content));
                changes.append("\n");
            }

            changes.append("\n");
        });

        String systemPrompt =
                "You write commit messages. Reply with only one English "
                        + "line in Conventional Commits style (type: summary), "
                        + "under 72 characters.";

        String userPrompt = "Generate a commit message for these staged changes:\n\n" + changes;

        String message = groqService.sendMessage(systemPrompt, userPrompt);

        return message.trim();
    }

    private String getFirst200Lines(String content) {

        String[] lines = content.split("\n", -1);

        StringBuilder result = new StringBuilder();

        int limit = Math.min(lines.length, 200);

        for (int i = 0; i < limit; i++) {

            result.append(lines[i]);

            if (i < limit - 1) {
                result.append("\n");
            }
        }

        return result.toString();
    }

    private void validateCommitPreconditions() {

        if (repository.isDetachedHead()) {
            throw new DetachedHeadException();
        }

        StagingArea staging = repository.getStagingArea();

        if (staging.isEmpty()) {
            throw new EmptyStagingAreaException();
        }

        if (!config.isRegistered()) {
            throw new UserNotRegisteredException();
        }

        if (storage.loadMergeState() != null) {
            throw new MergeInProgressException();
        }

        String branchName = repository.getHeadBranch();

        Branch branch = repository.getBranches().getBranch(branchName);

        if (branch == null) {
            throw new BranchNotFoundException("Active branch does not exist.");
        }

        String parentId = branch.getLatestCommitId();

        if (parentId != null && repository.getCommit(parentId) == null) {
            throw new CommitNotFoundException("Parent commit was not found.");
        }
    }
}
