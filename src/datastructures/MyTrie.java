
package datastructures;

public class MyTrie {

    private static class Node {
        char character;
        MyArrayList<Node> children;
        MyArrayList<String> values;
        boolean isEndOfWord;

        Node(char character) {
            this.character = character;
            this.children = new MyArrayList<>();
            this.values = new MyArrayList<>();
            this.isEndOfWord = false;
        }
    }

    private Node root;

    public MyTrie() {
        root = new Node('\0');
    }

    public void insert(String word, String value) {

        if (word == null || word.trim().isEmpty() || value == null) return;

        word = word.toLowerCase();

        Node current = root;

        for (int i = 0; i < word.length(); i++) {

            char c = word.charAt(i);
            Node child = findChild(current, c);

            if (child == null) {
                child = new Node(c);
                current.children.add(child);
            }

            current = child;
        }

        current.isEndOfWord = true;

        if (!current.values.contains(value)) {
            current.values.add(value);
        }
    }

    private Node findChild(Node parent, char character) {

        for (int i = 0; i < parent.children.size(); i++) {

            Node child = parent.children.get(i);

            if (child.character == character) {
                return child;
            }
        }

        return null;
    }

    public MyArrayList<String> searchPrefix(String prefix) {

        MyArrayList<String> result = new MyArrayList<>();

        if (prefix == null || prefix.trim().isEmpty()) return result;

        prefix = prefix.toLowerCase();

        Node current = root;

        for (int i = 0; i < prefix.length(); i++) {

            current = findChild(current, prefix.charAt(i));

            if (current == null) {
                return result;
            }
        }

        collectValues(current, result);

        return result;
    }

    private void collectValues(Node current, MyArrayList<String> result) {

        if (current.isEndOfWord) {

            for (int i = 0; i < current.values.size(); i++) {

                String value = current.values.get(i);

                if (!result.contains(value)) {
                    result.add(value);
                }
            }
        }

        for (int i = 0; i < current.children.size(); i++) {
            collectValues(current.children.get(i), result);
        }
    }

    public boolean containsWord(String word) {

        if (word == null || word.isEmpty()) return false;

        Node current = root;
        word = word.toLowerCase();

        for (int i = 0; i < word.length(); i++) {
            current = findChild(current, word.charAt(i));

            if (current == null) return false;
        }

        return current.isEndOfWord;
    }

    public void clear() {
        root = new Node('\0');
    }
}
