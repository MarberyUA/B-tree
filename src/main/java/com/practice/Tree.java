package com.practice;

public interface Tree<T> {
    void add(T value);

    void remove(T value);

    boolean contains(T value);
}
