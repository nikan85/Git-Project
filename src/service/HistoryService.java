package service;

import algorithms.DiffEngine;
import core.Branch;
import core.Commit;
import core.Repository;
import core.TrackedFile;
import datastructures.MyArrayList;
import datastructures.MyLinkedList;
import datastructures.MyPriorityQueue;
import datastructures.MyTrie;
import exceptions.CommitNotFoundException;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public class HistoryService {
    private Repository repository;
    private RepositoryStorageInterface storage;

    private DiffEngine diffEngine;
    private MyTrie commitTrie;
    private MyTrie branchTrie;

    private DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

    public HistoryService(Repository repository, RepositoryStorageInterface storage, DiffEngine diffEngine) {
        this.repository = repository;
        this.storage = storage;
        this.diffEngine = diffEngine;
        commitTrie = new MyTrie();
        branchTrie = new MyTrie();
        buildIndexes();
    }

    public String log() {

        StringBuilder result = new StringBuilder();
        MyArrayList<String> addedIds = new MyArrayList<>();

        if (repository.isDetachedHead()) {

            String currentId = repository.getDetachedHeadCommitId();

            while (currentId != null) {

                Commit commit = repository.getCommit(currentId);
                if (commit == null) {
                    throw new CommitNotFoundException(currentId);
                }

                appendCommit(result, commit);
                addedIds.add(currentId);

                currentId = commit.getParentHash();
            }

        }
        else {
            Branch currentBranch = repository.getBranches().getBranch(repository.getHeadBranch());

            if (currentBranch == null) {
                return "No commits yet";
            }

            String headId = currentBranch.getLatestCommitId();

            if (headId != null
                    && !currentBranch.hasCommit(headId)
                    && !headId.equals(currentBranch.getForkCommitId())) {

                String currentId = headId;

                while (currentId != null) {

                    Commit commit = repository.getCommit(currentId);

                    if (commit == null) {
                        throw new CommitNotFoundException(currentId);
                    }

                    appendCommit(result, commit);
                    addedIds.add(currentId);

                    currentId = commit.getParentHash();
                }

            } else {
                appendBranchCommits(result, addedIds, currentBranch, -1);

                String forkId = currentBranch.getForkCommitId();

                Branch parent = repository.getBranches().getParentBranch(currentBranch.getName());

                while (parent != null && forkId != null) {

                    int index = findCommitIndex(parent, forkId);

                    if (index >= 0) {
                        appendBranchCommits(result, addedIds, parent, index);
                    }

                    forkId = parent.getForkCommitId();

                    parent = repository.getBranches().getParentBranch(parent.getName());
                }
            }
        }


        if (result.length() == 0) {
            return "No commits yet";
        }

        return result.toString();
    }
    private void appendBranchCommits(StringBuilder result, MyArrayList<String> addedIds, Branch branch, int lastIndex) {

        MyLinkedList<String> commits = branch.getCommits();

        int start;

        if (lastIndex == -1) {
            start = commits.size() - 1;
        } else {
            start = lastIndex;
        }

        for (int i = start; i >= 0; i--) {

            String commitId = commits.get(i);

            if (addedIds.contains(commitId)) {
                continue;
            }

            Commit commit = repository.getCommit(commitId);

            if (commit == null) {
                throw new CommitNotFoundException(commitId);
            }

            appendCommit(result, commit);
            addedIds.add(commitId);
        }
    }
    private int findCommitIndex(Branch branch, String commitId) {

        MyLinkedList<String> commits = branch.getCommits();

        for (int i = 0; i < commits.size(); i++) {

            if (commits.get(i).equals(commitId)) {
                return i;
            }
        }

        return -1;
    }
    private void appendCommit(StringBuilder result, Commit commit) {

        result.append("Commit: ")
                .append(commit.getCommitId())
                .append("\n");

        result.append("Author: ")
                .append(commit.getAuthorName())
                .append(" <")
                .append(commit.getAuthorEmail())
                .append(">\n");

        result.append("Date: ")
                .append(formatter.format(
                        Instant.ofEpochMilli(commit.getTimestamp())
                ))
                .append("\n");

        result.append("Message: ")
                .append(commit.getMessage())
                .append("\n");

        result.append("----------------------------------------\n");
    }

    public String show(String commitId) {

        Commit commit = repository.getCommit(commitId);

        if (commit == null) {
            throw new CommitNotFoundException(commitId);
        }

        StringBuilder result = new StringBuilder();

        result.append("Commit: ").append(commit.getCommitId()).append("\n");
        result.append("Parent: ").append(commit.getParentHash() == null ? "None" : commit.getParentHash()).append("\n");
        result.append("Author: ").append(commit.getAuthorName()).append(" <").append(commit.getAuthorEmail()).append(">\n");
        result.append("Date: ").append(formatter.format(Instant.ofEpochMilli(commit.getTimestamp()))).append("\n");
        result.append("Message: ").append(commit.getMessage()).append("\n\n");

        Commit parent;

        if (commit.getParentHash() != null) {
            parent = repository.getCommit(commit.getParentHash());
        } else {
            parent = null;
        }

        result.append("Changes:\n");

        Commit finalParent = parent;

        commit.getFiles().forEachInOrder((path, newFile) -> {

            TrackedFile oldFile = null;

            if (finalParent != null) {
                oldFile = finalParent.getFiles().get(path);
            }

            if (oldFile == null) {
                result.append("\nAdded: ").append(path).append("\n");

                byte[] newBytes = storage.readCommitFile(commit, path);
                String newContent = new String(newBytes, StandardCharsets.UTF_8);

                result.append(diffEngine.diff("", newContent));

            } else if (!oldFile.getHash().equals(newFile.getHash())) {

                result.append("\nModified: ").append(path).append("\n");

                byte[] oldBytes = storage.readCommitFile(finalParent, path);
                byte[] newBytes = storage.readCommitFile(commit, path);

                String oldContent = new String(oldBytes, StandardCharsets.UTF_8);
                String newContent = new String(newBytes, StandardCharsets.UTF_8);

                result.append(diffEngine.diff(oldContent, newContent));
            }
        });

        if (parent != null) {

            parent.getFiles().forEachInOrder((path, oldFile) -> {

                if (!commit.getFiles().containsKey(path)) {

                    result.append("\nDeleted: ").append(path).append("\n");

                    byte[] oldBytes = storage.readCommitFile(parent, path);
                    String oldContent = new String(oldBytes, StandardCharsets.UTF_8);

                    result.append(diffEngine.diff(oldContent, ""));
                }
            });
        }

        return result.toString();
    }

    private static class SearchResult implements Comparable<SearchResult> {

        private Commit commit;
        private int score;

        public SearchResult(Commit commit, int score) {
            this.commit = commit;
            this.score = score;
        }

        @Override
        public int compareTo(SearchResult other) {

            if (score != other.score) {
                return Integer.compare(score, other.score);
            }

            return Long.compare(
                    commit.getTimestamp(),
                    other.commit.getTimestamp()
            );
        }
    }

    public String search(String keyword) {

        if (keyword == null || keyword.trim().isEmpty()) {
            return "Search keyword cannot be empty.";
        }

        keyword = keyword.trim().toLowerCase();

        MyPriorityQueue<SearchResult> results = new MyPriorityQueue<>(MyPriorityQueue.Order.MAX);

        String finalKeyword = keyword;

        repository.getCommits().forEachInOrder((id, commit) -> {

            String message = commit.getMessage().toLowerCase();

            int score = countOccurrences(message, finalKeyword);

            if (score > 0) {
                results.add(new SearchResult(commit, score));
            }
        });

        if (results.isEmpty()) {
            return "No matching commits found.";
        }

        StringBuilder output = new StringBuilder();

        output.append("Search results for: ")
                .append(keyword)
                .append("\n\n");

        while (!results.isEmpty()) {

            SearchResult item = results.removeFirst();

            output.append("Commit: ").append(item.commit.getCommitId()).append("\n");
            output.append("Score: ").append(item.score).append("\n");
            output.append("Date: ").append(formatter.format(Instant.ofEpochMilli(item.commit.getTimestamp()))).append("\n");
            output.append("Message: ").append(item.commit.getMessage()).append("\n");

            output.append("----------------------------------------\n");
        }

        return output.toString();
    }
    private int countOccurrences(String text, String keyword) {

        int count = 0;
        int index = 0;

        while ((index = text.indexOf(keyword, index)) != -1) {

            count++;
            index += keyword.length();
        }

        return count;
    }


    private void buildIndexes() {
        repository.getCommits().forEachInOrder((id, commit) -> {
            indexCommit(commit);
        });

        repository.getBranches().forEachBranch(branch -> {
            indexBranch(branch);
        });
    }

    public void indexCommit(Commit commit) {
        if (commit == null) return;

        String[] words = commit.getMessage().split("[^\\p{L}\\p{N}_-]+");

        for (String word : words) {
            if (!word.isEmpty()) {
                commitTrie.insert(word, commit.getCommitId());
            }
        }
    }

    public void indexBranch(Branch branch) {
        if (branch == null) return;

        branchTrie.insert(branch.getName(), branch.getName());
    }


    private static class PrefixSearchResult implements Comparable<PrefixSearchResult> {

        private Commit commit;

        public PrefixSearchResult(Commit commit) {
            this.commit = commit;
        }

        @Override
        public int compareTo(PrefixSearchResult other) {

            int result = Long.compare(commit.getTimestamp(), other.commit.getTimestamp());

            if (result != 0) return result;

            return commit.getCommitId().compareTo(other.commit.getCommitId());
        }
    }


    public String searchPrefix(String prefix) {

        if (prefix == null || prefix.trim().isEmpty()) {
            return "Search prefix cannot be empty.";
        }

        prefix = prefix.trim().toLowerCase();

        MyArrayList<String> matchingBranches = branchTrie.searchPrefix(prefix);
        MyArrayList<String> matchingCommitIds = commitTrie.searchPrefix(prefix);
        MyPriorityQueue<PrefixSearchResult> results = new MyPriorityQueue<>(MyPriorityQueue.Order.MAX);

        for (int i = 0; i < matchingCommitIds.size(); i++) {

            String commitId = matchingCommitIds.get(i);
            Commit commit = repository.getCommit(commitId);

            if (commit != null) {
                results.add(new PrefixSearchResult(commit));
            }
        }

        StringBuilder output = new StringBuilder();

        output.append("Prefix search: ")
                .append(prefix)
                .append("\n\n");

        output.append("Matching branches:\n");

        if (matchingBranches.isEmpty()) {
            output.append("  No matching branches.\n");
        } else {
            for (int i = 0; i < matchingBranches.size(); i++) {
                output.append("  ")
                        .append(matchingBranches.get(i))
                        .append("\n");
            }
        }

        output.append("\nMatching commits:\n");

        if (results.isEmpty()) {
            output.append("  No matching commits.\n");
        } else {

            while (!results.isEmpty()) {

                PrefixSearchResult item = results.removeFirst();

                output.append("  Commit: ")
                        .append(item.commit.getCommitId())
                        .append("\n");

                output.append("  Message: ")
                        .append(item.commit.getMessage())
                        .append("\n");

                output.append("----------------------------------------\n");
            }
        }

        return output.toString();
    }



}

