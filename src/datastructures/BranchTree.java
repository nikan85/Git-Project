
package datastructures;

import core.Branch;

import java.util.function.Consumer;

public class BranchTree {

    private static class Node {
        Branch branch;
        Node parent;
        MyArrayList<Node> children;

        Node(Branch branch) {
            this.branch = branch;
            this.parent = null;
            this.children = new MyArrayList<>();
        }
    }

    private Node root;
    private int size;

    public BranchTree() {
        root = null;
        size = 0;
    }

    public void addRoot(Branch branch) {
        if (root != null) {
            throw new IllegalStateException("Root already exists");
        }

        root = new Node(branch);
        size++;
    }

    public void addBranch(String parentName, Branch branch) {
        if (contains(branch.getName())) {
            throw new IllegalArgumentException("Branch already exists");
        }

        Node parent = findNode(root, parentName);

        if (parent == null) {
            throw new IllegalArgumentException("Parent branch not found");
        }

        Node newNode = new Node(branch);
        newNode.parent = parent;

        parent.children.add(newNode);
        size++;
    }

    public Branch getParentBranch(String branchName) {
        Node node = findNode(root, branchName);

        if (node == null || node.parent == null) {
            return null;
        }

        return node.parent.branch;
    }

    public Branch getBranch(String branchName) {
        Node node = findNode(root, branchName);
        return node == null ? null : node.branch;
    }

    private Node findNode(Node current, String branchName) {
        if (current == null) {
            return null;
        }

        if (current.branch.getName().equals(branchName)) {
            return current;
        }

        for (int i = 0; i < current.children.size(); i++) {
            Node result = findNode(current.children.get(i), branchName);

            if (result != null) {
                return result;
            }
        }

        return null;
    }

    public boolean contains(String branchName) {
        return findNode(root, branchName) != null;
    }

    public Branch getRootBranch() {
        return root == null ? null : root.branch;
    }

    public void forEachBranch(Consumer<Branch> action) {
        traverse(root, action);
    }

    private void traverse(Node current, Consumer<Branch> action) {
        if (current == null) {
            return;
        }

        action.accept(current.branch);

        for (int i = 0; i < current.children.size(); i++) {
            traverse(current.children.get(i), action);
        }
    }

    public String toTreeString(String activeBranchName) {
        if (root == null) return "No branches found.";

        StringBuilder result = new StringBuilder();

        result.append(formatBranch(root.branch, activeBranchName));
        result.append("\n");

        appendChildren(root, "", result, activeBranchName);

        return result.toString();
    }

    private void appendChildren(Node parent, String prefix, StringBuilder result, String activeBranchName) {
        for (int i = 0; i < parent.children.size(); i++) {

            Node child = parent.children.get(i);
            boolean isLast = i == parent.children.size() - 1;

            result.append(prefix);
            result.append(isLast ? "└── " : "├── ");
            result.append(formatBranch(child.branch, activeBranchName));
            result.append("\n");

            String childPrefix = prefix + (isLast ? "    " : "│   ");

            appendChildren(child, childPrefix, result, activeBranchName);
        }
    }

    private String formatBranch(Branch branch, String activeBranchName) {
        StringBuilder result = new StringBuilder();

        result.append(branch.getName());

        if (branch.getForkCommitId() != null) {
            String forkId = branch.getForkCommitId();

            String shortId = forkId.length() > 7 ? forkId.substring(0, 7) : forkId;
            result.append(" (fork: ").append(shortId).append(")");
        }

        if (branch.getName().equals(activeBranchName)) {
            result.append(" *");
        }

        return result.toString();
    }

    public void printTree(String activeBranchName) {
        System.out.print(toTreeString(activeBranchName));
    }

    public int size() {
        return size;
    }

    public boolean isEmpty() {
        return size == 0;
    }
}
