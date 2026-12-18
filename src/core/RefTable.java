package core;

import datastructures.MyHashMap;

public class RefTable {
    private MyHashMap<String, String> refs;

    public RefTable() {
        refs = new MyHashMap<>();
    }

    public void update(String branchName, String commitId) {
        refs.put(branchName, commitId);
    }

    public String get(String branchName) {
        return refs.get(branchName);
    }

    public boolean containsBranch(String branchName) {
        return refs.containsKey(branchName);
    }

    public int size() {
        return refs.size();
    }

    public boolean isEmpty() {
        return refs.isEmpty();
    }
}
