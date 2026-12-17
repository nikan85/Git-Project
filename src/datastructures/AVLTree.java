package datastructures;

import java.util.function.BiConsumer;

public class AVLTree<K extends Comparable<K>, V> {

    private static class Node<K, V> {
        K key;
        V value;
        Node<K, V> left;
        Node<K, V> right;
        int height;

        Node(K key, V value) {
            this.key = key;
            this.value = value;
            this.height = 1;
        }
    }

    private Node<K, V> root;
    private int size;

    public AVLTree() {
        root = null;
        size = 0;
    }

    public void put(K key, V value) {
        if (key == null) {
            throw new IllegalArgumentException("Null keys are not allowed");
        }

        if (!containsKey(key)) {
            size++;
        }

        root = insert(root, key, value);
    }
    private Node<K, V> insert(Node<K, V> current, K key, V value) {
        if (current == null) {
            return new Node<>(key, value);
        }

        int result = key.compareTo(current.key);

        if (result < 0) {
            current.left = insert(current.left, key, value);
        } else if (result > 0) {
            current.right = insert(current.right, key, value);
        } else {
            current.value = value;
            return current;
        }

        updateHeight(current);

        return balance(current);
    }

    public V get(K key) {
        if (key == null) {
            return null;
        }

        Node<K, V> current = root;

        while (current != null) {
            int result = key.compareTo(current.key);

            if (result == 0) {
                return current.value;
            } else if (result < 0) {
                current = current.left;
            } else {
                current = current.right;
            }
        }

        return null;
    }

    public boolean containsKey(K key) {
        return get(key) != null;
    }

    public void remove(K key) {
        if (key == null || !containsKey(key)) {
            return;
        }

        root = delete(root, key);
        size--;
    }
    private Node<K, V> delete(Node<K, V> current, K key) {
        if (current == null) {
            return null;
        }

        int result = key.compareTo(current.key);

        if (result < 0) {
            current.left = delete(current.left, key);
        } else if (result > 0) {
            current.right = delete(current.right, key);
        } else {

            if (current.left == null) {
                return current.right;
            }

            if (current.right == null) {
                return current.left;
            }

            Node<K, V> successor = findMin(current.right);

            current.key = successor.key;
            current.value = successor.value;

            current.right = deleteMin(current.right);
        }

        updateHeight(current);

        return balance(current);
    }
    private Node<K, V> findMin(Node<K, V> current) {
        while (current.left != null) {
            current = current.left;
        }

        return current;
    }
    private Node<K, V> deleteMin(Node<K, V> current) {
        if (current.left == null) {
            return current.right;
        }

        current.left = deleteMin(current.left);

        updateHeight(current);

        return balance(current);
    }

    private int getHeight(Node<K, V> node) {
        if (node == null) {
            return 0;
        }

        return node.height;
    }

    private void updateHeight(Node<K, V> node) {
        int leftHeight = getHeight(node.left);
        int rightHeight = getHeight(node.right);

        node.height = 1 + Math.max(leftHeight, rightHeight);
    }

    private int getBalanceFactor(Node<K, V> node) {
        if (node == null) {
            return 0;
        }

        return getHeight(node.left) - getHeight(node.right);
    }

    private Node<K, V> balance(Node<K, V> node) {
        int factor = getBalanceFactor(node);

        // Left heavy
        if (factor > 1) {

            if (getBalanceFactor(node.left) < 0) {
                node.left = rotateLeft(node.left);
            }

            return rotateRight(node);
        }

        // Right heavy
        if (factor < -1) {

            if (getBalanceFactor(node.right) > 0) {
                node.right = rotateRight(node.right);
            }

            return rotateLeft(node);
        }

        return node;
    }
    private Node<K, V> rotateRight(Node<K, V> node) {
        Node<K, V> newRoot = node.left;
        Node<K, V> temp = newRoot.right;

        newRoot.right = node;
        node.left = temp;

        updateHeight(node);
        updateHeight(newRoot);

        return newRoot;
    }
    private Node<K, V> rotateLeft(Node<K, V> node) {
        Node<K, V> newRoot = node.right;
        Node<K, V> temp = newRoot.left;

        newRoot.left = node;
        node.right = temp;

        updateHeight(node);
        updateHeight(newRoot);

        return newRoot;
    }

    public void forEachInOrder(BiConsumer<K, V> action) {
        inOrder(root, action);
    }

    private void inOrder(Node<K, V> current, BiConsumer<K, V> action) {
        if (current == null) {
            return;
        }

        inOrder(current.left, action);
        action.accept(current.key, current.value);
        inOrder(current.right, action);
    }

    public int size() {
        return size;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    public void clear() {
        root = null;
        size = 0;
    }
}
