package pr_7;

import java.io.File;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;

public class MainTester {
    public static void main(String[] args) {
        try {
            FB2ZonedParser parser = new FB2ZonedParser();
            ZonedInvertedIndex index = new ZonedInvertedIndex();
            File saveTo = new File("zoned_index.txt");

            File dir = new File("C:\\Users\\Admin\\Documents\\test_data_pr7");
            if (dir.exists() && dir.isDirectory()) {
                File[] files = dir.listFiles((d, name) -> name.endsWith(".fb2"));
                if (files != null) {
                    for (File file : files) {
                        // using the filename as the DocID
                        ZonedDocument doc = parser.parse(file, file.getName());
                        index.addDocument(doc);
                        System.out.println("Indexed: " + file.getName());
                    }
                    index.storeAsText(String.valueOf(saveTo));
                }
            } else {
                System.out.println("Please specify a valid directory containing FB2 files.");
                return;
            }

            System.out.println("Zoned index size: " + index.getIndex().size());
            System.out.println("Text Zoned index size: " + saveTo.length());

            Map<Zone, Double> weights = new EnumMap<>(Zone.class);
            weights.put(Zone.TITLE, 0.4);
            weights.put(Zone.AUTHOR, 0.3);
            weights.put(Zone.ANNOTATION, 0.2);
            weights.put(Zone.BODY, 0.1);

            SearchEngine searchEngine = new SearchEngine(index, weights);

            Scanner scanner = new Scanner(System.in);

            while (true) {
                System.out.print("\nEnter query (or 'exit'): ");
                String query = scanner.nextLine().toLowerCase();
                if (query.equals("exit")) break;

                System.out.println("\nSearching for: '" + query + "'");
                List<Map.Entry<String, Double>> results = searchEngine.search(query);

                if (results.isEmpty()) {
                    System.out.println("No documents matched the query.");
                } else {
                    for (int i = 0; i < results.size(); i++) {
                        Map.Entry<String, Double> result = results.get(i);
                        System.out.printf("%d. Document: %s | Score: %.2f\n",
                                i + 1, result.getKey(), result.getValue());
                    }
                }
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}