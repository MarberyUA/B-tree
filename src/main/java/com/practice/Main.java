package com.practice;

public class Main {
    public static void main(String[] args) {
        BTree tree = new BTree(2);
        for (int value : new int[]{31, 20, 15, 100, 13, 501, 200, 1}) {
            tree.add(value);
        }
        System.out.println(tree);

        tree.remove(20);
        System.out.println("after remove(20):");
        System.out.println(tree);

        BTree big = new BTree(2);
        for (int value = 1; value <= 25; value++) {
            big.add(value);
        }
        System.out.println("1..25:");
        System.out.println(big);
    }
}
