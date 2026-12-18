package core;

import datastructures.AVLTree;

import java.util.function.BiConsumer;

public class StagingArea {

    public enum ChangeType {
        ADDED, MODIFIED, DELETED
    }

    public static class StagedEntry {

        private String path;
        private ChangeType type;
        private String hash;

        public StagedEntry(String path, ChangeType type, String hash) {
            this.path = path;
            this.type = type;
            this.hash = hash;
        }

        public String getPath() {
            return path;
        }

        public ChangeType getType() {
            return type;
        }

        public String getHash() {
            return hash;
        }

        public void setType(ChangeType type) {
            this.type = type;
        }

        public void setHash(String hash) {
            this.hash = hash;
        }
    }

    private AVLTree<String, StagedEntry> entries;

    public StagingArea() {
        entries = new AVLTree<>();
    }

    public void stage(String path, ChangeType type, String hash) {
        StagedEntry entry = new StagedEntry(path, type, hash);
        entries.put(path, entry);
    }

    public StagedEntry get(String path) {
        return entries.get(path);
    }

    public boolean contains(String path) {
        return entries.containsKey(path);
    }

    public void remove(String path) {
        entries.remove(path);
    }

    public boolean isEmpty() {
        return entries.isEmpty();
    }

    public int size() {
        return entries.size();
    }

    public void clear() {
        entries.clear();
    }

    public void forEachEntry(BiConsumer<String, StagedEntry> action) {
        entries.forEachInOrder(action);
    }
}
