package pr_4;

import java.io.File;
import java.io.FileInputStream;
import java.io.ObjectInputStream;
import java.util.*;
import java.util.stream.Collectors;

public class SearchTesting {
    private static TermTreeSearch treeSearch;
    private static PermutermIndex permutermIndex;
    private static ThreeGramIndex threeGramIndex;

    public static void main(String[] args) throws Exception {

        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream("res.ser"))) {
            List<String> dictionary = (List<String>) ois.readObject();

            treeSearch = new TermTreeSearch(dictionary);
            permutermIndex = new PermutermIndex(dictionary);
            threeGramIndex = new ThreeGramIndex(dictionary);

            System.out.println("\n--- Final Report ---");

            // 4. Output the formatted report
            System.out.println("Three-gram Index Size: " + threeGramIndex.getIndex().size());
            System.out.println("Permuterm Index Size: " + permutermIndex.getIndex().size());

            Scanner scanner = new Scanner(System.in);
            System.out.println("--- Wildcard Search ---");
            System.out.println("Try queries like: ap*, *le, he*o, ch*l*ing");

            while (true) {
                System.out.print("\nEnter query (or 'exit'): ");
                String query = scanner.nextLine().toLowerCase();
                if (query.equals("exit")) break;

                benchmark("B-Tree (TreeSet)", () -> treeSearch.search(query));
                benchmark("Permuterm Index", () -> permutermIndex.search(query));
                benchmark("3-Gram Index", () -> threeGramIndex.search(query));
            }
        }
    }

    private static void benchmark(String name, SearchTask task) {
        long start = System.nanoTime();
        List<String> results = task.execute().stream().sorted().collect(Collectors.toList());
        long end = System.nanoTime();

        System.out.printf("[%s]%n  Results: %s%n  Time: %.3f ms%n",
                name, results, (end - start) / 1_000_000.0);
    }

    @FunctionalInterface
    interface SearchTask {
        List<String> execute();
    }
}