package datastructures;

import java.util.function.Consumer;

public class MyLinkedList<T> {

    private static class Node<T> {
        T data;
        Node<T> next;
        Node<T> previous;

        Node(T data) {
            this.data = data;
        }
    }

    private Node<T> head;
    private Node<T> tail;
    private int size;

    public void addLast(T data) {
        Node<T> newNode = new Node<>(data);

        if (head == null) {
            head = newNode;
            tail = newNode;
        } else {
            tail.next = newNode;
            newNode.previous = tail;
            tail = newNode;
        }

        size++;
    }

    public void addFirst(T data) {
        Node<T> newNode = new Node<>(data);

        if (head == null) {
            head = newNode;
            tail = newNode;
        } else {
            newNode.next = head;
            head.previous = newNode;
            head = newNode;
        }

        size++;
    }

    public T get(int index) {
        if (index < 0 || index >= size) {
            throw new IndexOutOfBoundsException("Invalid index: " + index);
        }

        Node<T> current;

        if (index < size / 2) {
            current = head;

            for (int i = 0; i < index; i++) {
                current = current.next;
            }
        } else {
            current = tail;

            for (int i = size - 1; i > index; i--) {
                current = current.previous;
            }
        }

        return current.data;
    }

    public T removeFirst() {
        if (isEmpty()) {
            return null;
        }

        T removedData = head.data;

        head = head.next;

        if (head == null) {
            tail = null;
        } else {
            head.previous = null;
        }

        size--;

        return removedData;
    }

    public T removeLast() {
        if (isEmpty()) {
            return null;
        }

        T removedData = tail.data;

        tail = tail.previous;

        if (tail == null) {
            head = null;
        } else {
            tail.next = null;
        }

        size--;

        return removedData;
    }

    public boolean remove(T data) {
        Node<T> current = head;

        while (current != null) {
            if (current.data == null ? data == null : current.data.equals(data)) {

                if (current == head) {
                    removeFirst();
                } else if (current == tail) {
                    removeLast();
                } else {
                    current.previous.next = current.next;
                    current.next.previous = current.previous;
                    size--;
                }

                return true;
            }

            current = current.next;
        }

        return false;
    }

    public boolean contains(T data) {
        Node<T> current = head;

        while (current != null) {
            if (current.data == null ? data == null : current.data.equals(data)) {
                return true;
            }

            current = current.next;
        }

        return false;
    }

    public void forEachReverse(Consumer<T> action) {
        Node<T> current = tail;

        while (current != null) {
            action.accept(current.data);
            current = current.previous;
        }
    }

    public T getLast() {
        if (isEmpty()) {
            return null;
        }

        return tail.data;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    public int size() {
        return size;
    }

    public void clear() {
        head = null;
        tail = null;
        size = 0;
    }
}
