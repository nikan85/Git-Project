package datastructures;

public class FileTree {

    private static class Node {

        private final String name;
        private boolean isDirectory;
        private final MyArrayList<Node> children;

        private Node(String name, boolean isDirectory) {
            this.name = name;
            this.isDirectory = isDirectory;
            this.children = new MyArrayList<>();
        }
    }

    private final Node root;

    public FileTree(String rootName) {
        root = new Node(rootName, true);
    }

    public void addDirectory(String path) {
        addPath(path, true);
    }

    public void addFile(String path) {
        addPath(path, false);
    }

    private void addPath(String path, boolean isDirectory) {

        if (path == null || path.trim().isEmpty()) return;

        String normalizedPath = path.replace("\\", "/");
        String[] parts = normalizedPath.split("/");

        Node current = root;

        for (int i = 0; i < parts.length; i++) {

            String part = parts[i];

            if (part.isEmpty() || part.equals(".")) continue;

            Node child = findChild(current, part);

            if (child == null) {
                boolean directory = i < parts.length - 1 || isDirectory;

                child = new Node(part, directory);
                current.children.add(child);

            } else if (i < parts.length - 1 || isDirectory) {
                child.isDirectory = true;
            }

            current = child;
        }
    }
    private Node findChild(Node parent, String name) {

        for (int i = 0; i < parent.children.size(); i++) {

            Node child = parent.children.get(i);

            if (child.name.equals(name)) {
                return child;
            }
        }

        return null;
    }

    public String toTreeString() {

        StringBuilder result = new StringBuilder();
        result.append(root.name).append("\n");

        for (int i = 0; i < root.children.size(); i++) {
            appendNode(root.children.get(i), "", i == root.children.size() - 1, result);
        }

        return result.toString();
    }

    private void appendNode(Node node, String prefix, boolean isLast, StringBuilder result) {

        result.append(prefix);
        result.append(isLast ? "└── " : "├── ");
        result.append(node.name).append("\n");

        if (!node.isDirectory) return;

        String childPrefix = prefix + (isLast ? "    " : "│   ");

        for (int i = 0; i < node.children.size(); i++) {
            appendNode(node.children.get(i), childPrefix, i == node.children.size() - 1, result);
        }
    }
}
