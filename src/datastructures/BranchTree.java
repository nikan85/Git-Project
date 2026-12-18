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

        if (node == null) {
            return null;
        }

        return node.branch;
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
        if (root == null) {
            return null;
        }

        return root.branch;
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

    public void printTree(String activeBranchName) {
        printNode(root, "", true, activeBranchName);
    }

    private void printNode(Node current, String prefix, boolean isLast, String activeBranchName) {
        if (current == null) {
            return;
        }

        System.out.println(
                prefix +
                        (isLast ? "└── " : "├── ") +
                        current.branch.getName() +
                        (current.branch.getName().equals(activeBranchName) ? " *" : "")
        );

        String newPrefix = prefix + (isLast ? "    " : "│   ");

        for (int i = 0; i < current.children.size(); i++) {
            printNode(
                    current.children.get(i),
                    newPrefix,
                    i == current.children.size() - 1,
                    activeBranchName
            );
        }
    }

    public int size() {
        return size;
    }

    public boolean isEmpty() {
        return size == 0;
    }
}
