package datastructures;

public class MyPriorityQueue<T extends Comparable<T>> {

    public enum Order {
        MIN,MAX
    }

    private Object[] elements;
    private int size;
    private Order order;

    public MyPriorityQueue(Order order) {
        this.elements = new Object[10];
        this.size = 0;
        this.order = order;
    }

    public void add(T data) {
        if (data == null) {
            throw new IllegalArgumentException("Null values are not allowed");
        }

        if (size == elements.length) {
            resize();
        }

        elements[size] = data;
        heapifyUp(size);
        size++;
    }

    public T peek() {
        if (isEmpty()) {
            return null;
        }

        return getElement(0);
    }

    public T removeFirst() {
        if (isEmpty()) {
            return null;
        }

        T result = getElement(0);

        elements[0] = elements[size - 1];
        elements[size - 1] = null;
        size--;

        if (size > 0) {
            heapifyDown(0);
        }

        return result;
    }

    private void heapifyUp(int index) {
        while (index > 0) {
            int parent = (index - 1) / 2;

            if (hasHigherPriority(getElement(index), getElement(parent))) {
                swap(index, parent);
                index = parent;
            } else {
                break;
            }
        }
    }

    private void heapifyDown(int index) {
        while (true) {
            int left = 2 * index + 1;
            int right = 2 * index + 2;
            int best = index;

            if (left < size &&
                    hasHigherPriority(getElement(left), getElement(best))) {
                best = left;
            }

            if (right < size &&
                    hasHigherPriority(getElement(right), getElement(best))) {
                best = right;
            }

            if (best == index) {
                break;
            }

            swap(index, best);
            index = best;
        }
    }

    private boolean hasHigherPriority(T first, T second) {
        if (order == Order.MIN) {
            return first.compareTo(second) < 0;
        }

        return first.compareTo(second) > 0;
    }

    private void swap(int first, int second) {
        Object temp = elements[first];
        elements[first] = elements[second];
        elements[second] = temp;
    }

    private void resize() {
        Object[] newArray = new Object[elements.length * 2];

        for (int i = 0; i < size; i++) {
            newArray[i] = elements[i];
        }

        elements = newArray;
    }

    private T getElement(int index) {
        return (T) elements[index];
    }

    public int size() {
        return size;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    public void clear() {
        for (int i = 0; i < size; i++) {
            elements[i] = null;
        }

        size = 0;
    }
}
