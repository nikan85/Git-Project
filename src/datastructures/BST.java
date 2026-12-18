package datastructures;

import java.util.function.BiConsumer;

public class BST<K extends Comparable<K>, V> {

    private static class Node<K, V> {
        K key;
        V value;
        Node<K, V> left;
        Node<K, V> right;

        Node(K key, V value) {
            this.key = key;
            this.value = value;
        }
    }

    private Node<K, V> root;
    private int size;

    public BST() {
        root = null;
        size = 0;
    }

    public void put(K key, V value) {
        if (key == null) {
            throw new IllegalArgumentException("Null keys are not allowed");
        }

        root = insert(root, key, value);
    }
    private Node<K, V> insert(Node<K, V> current, K key, V value) {
        if (current == null) {
            size++;
            return new Node<>(key, value);
        }

        int result = key.compareTo(current.key);

        if (result < 0) {
            current.left = insert(current.left, key, value);
        } else if (result > 0) {
            current.right = insert(current.right, key, value);
        } else {
            current.value = value;
        }

        return current;
    }

    public V get(K key) {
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
        if (key == null) {
            return;
        }

        root = delete(root, key);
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

            size--;

            if (current.left == null) {
                return current.right;
            }

            if (current.right == null) {
                return current.left;
            }

            Node<K, V> successor = findMin(current.right);

            current.key = successor.key;
            current.value = successor.value;

            current.right = deleteSuccessor(current.right);
        }

        return current;
    }
    private Node<K, V> findMin(Node<K, V> current) {
        while (current.left != null) {
            current = current.left;
        }

        return current;
    }
    private Node<K, V> deleteSuccessor(Node<K, V> current) {
        if (current.left == null) {
            return current.right;
        }

        current.left = deleteSuccessor(current.left);
        return current;
    }

    public void inOrder() {
        inOrder(root);
    }
    private void inOrder(Node<K, V> current) {
        if (current == null) {
            return;
        }

        inOrder(current.left);
        System.out.println(current.key);
        inOrder(current.right);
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
