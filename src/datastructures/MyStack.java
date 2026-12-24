package datastructures;

import java.util.function.Consumer;

public class MyStack<T> {

    private MyLinkedList<T> elements;

    public MyStack() {
        elements = new MyLinkedList<>();
    }

    public void push(T value) {
        elements.addLast(value);
    }

    public T pop() {
        if (isEmpty()) {
            return null;
        }

        return elements.removeLast();
    }

    public T peek() {
        return elements.getLast();
    }

    public boolean isEmpty() {
        return elements.isEmpty();
    }

    public int size() {
        return elements.size();
    }

    public void clear() {
        elements.clear();
    }

    public void forEach(Consumer<T> action) {
        for (int i = 0; i < elements.size(); i++) {
            action.accept(elements.get(i));
        }
    }
}