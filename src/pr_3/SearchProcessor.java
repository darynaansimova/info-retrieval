package pr_3;

import java.io.File;
import java.util.*;
import java.util.stream.Collectors;

public class SearchProcessor {

    // takes an array of words and checks their sequence
    private static List<Integer> positionalPhraseSearch(String[] keys, Map<String, List<Posting>> index) {
        if (keys.length == 0) return Collections.emptyList();

        List<Posting> basePostings = index.get(keys[0]);
        if (basePostings == null) return Collections.emptyList();
        if (keys.length == 1) return basePostings.stream().map(Posting::getDocId).collect(Collectors.toList());

        List<Integer> result = new ArrayList<>();

        for (Posting p0 : basePostings) {
            int docId = p0.getDocId();
            boolean docMatches = false;

            for (int pos0 : p0.getPositions()) {
                boolean phraseMatches = true;

                for (int i = 1; i < keys.length; i++) {
                    List<Posting> pi = index.get(keys[i]);
                    if (pi == null) return Collections.emptyList();

                    Posting currentPost = pi.stream().filter(p -> p.getDocId() == docId).findFirst().orElse(null);

                    // is the next key is exactly at pos0 + i ?
                    if (currentPost == null || Arrays.binarySearch(currentPost.getPositions(), pos0 + i) < 0) {
                        phraseMatches = false;
                        break;
                    }
                }
                if (phraseMatches) {
                    docMatches = true;
                    break;
                }
            }
            if (docMatches) result.add(docId);
        }
        return result;
    }

    public static List<Integer> phraseSearchInverted(String phrase, Map<String, List<Posting>> index) {
        String[] terms = phrase.toLowerCase().trim().split("\\s+");
        return positionalPhraseSearch(terms, index);
    }

    public static List<Integer> phraseSearchBiword(String phrase, Map<String, List<Posting>> index) {
        String[] terms = phrase.toLowerCase().trim().split("\\s+");
        if (terms.length < 2) return Collections.emptyList();

        if (terms.length == 2) {
            return positionalPhraseSearch(new String[]{terms[0] + " " + terms[1]}, index);
        }
        // convert a long phrase into an array of overlapping biwords
        String[] biwords = new String[terms.length - 1];
        for (int i = 0; i < terms.length - 1; i++) {
            biwords[i] = terms[i] + " " + terms[i + 1];
        }

        return positionalPhraseSearch(biwords, index);
    }

    public static List<Integer> proximitySearch(String term1, String term2, int k, Map<String, List<Posting>> index) {
        List<Posting> p1 = index.get(term1.toLowerCase().trim());
        List<Posting> p2 = index.get(term2.toLowerCase().trim());

        if (p1 == null || p2 == null) return Collections.emptyList();
        return positionalIntersect(p1, p2, k);
    }

    private static List<Integer> positionalIntersect(List<Posting> p1, List<Posting> p2, int k) {
        List<Integer> answer = new ArrayList<>();
        int i = 0, j = 0;

        while (i < p1.size() && j < p2.size()) {
            Posting post1 = p1.get(i);
            Posting post2 = p2.get(j);

            if (post1.getDocId() == post2.getDocId()) {
                int[] pos1 = post1.getPositions();
                int[] pos2 = post2.getPositions();
                int m = 0, n = 0;
                boolean match = false;

                while (m < pos1.length && n < pos2.length) {
                    int diff = pos2[n] - pos1[m];
                    if (diff > 0 && diff <= k) {
                        match = true;
                        break;
                    } else if (pos1[m] >= pos2[n]) {
                        n++;
                    } else {
                        m++;
                    }
                }

                if (match) answer.add(post1.getDocId());
                i++;
                j++;
            } else if (post1.getDocId() < post2.getDocId()) {
                i++;
            } else {
                j++;
            }
        }
        return answer;
    }

    public static void main(String[] args) {
        File folder = new File("C:\\Users\\Admin\\Documents\\test_data_pr1");
        File[] filesArray = folder.listFiles();

        if (filesArray == null || filesArray.length == 0) {
            System.err.println("No files found in the directory!");
            return;
        }

        List<File> files = Arrays.asList(filesArray);

        System.out.println("Building indices... Please wait.");
        InvertedIndex invertedIndex = new InvertedIndex(files);
        BiwordIndex biwordIndex = new BiwordIndex(files);

        Scanner scanner = new Scanner(System.in);

        System.out.println("\n=========================================");
        System.out.println("  SEARCH PROCESSOR INTERACTIVE TESTER  ");
        System.out.println("=========================================");

        while (true) {
            System.out.println("\nSelect Search Mode:");
            System.out.println("[1] Exact Phrase Search");
            System.out.println("[2] Proximity Search (Single Words)");
            System.out.println("[3] Proximity Search (Biwords)");
            System.out.println("[4] Exit");
            System.out.print("Enter choice > ");

            String choice = scanner.nextLine().trim();

            if (choice.equals("4") || choice.equalsIgnoreCase("exit")) break;

            if (choice.equals("1")) {
                System.out.print("Enter exact phrase (e.g., 'there's no hurry') > ");
                String phraseQuery = scanner.nextLine().trim();
                if (phraseQuery.isEmpty()) continue;

                long startInv = System.nanoTime();
                List<Integer> phraseResInv = phraseSearchInverted(phraseQuery, invertedIndex.getInvertedIndex());
                long timeInv = (System.nanoTime() - startInv) / 1000;

                long startBi = System.nanoTime();
                List<Integer> phraseResBi = phraseSearchBiword(phraseQuery, biwordIndex.getBiwordIndex());
                long timeBi = (System.nanoTime() - startBi) / 1000;

                System.out.println("\n[Results for: '" + phraseQuery + "']");
                System.out.println("Inverted Index Output : " + phraseResInv + " (Found in " + timeInv + " µs)");
                System.out.println("Biword Index Output   : " + phraseResBi + " (Found in " + timeBi + " µs)");

                if (phraseResInv.equals(phraseResBi)) {
                    System.out.println("-> SUCCESS: Both positional indices returned perfectly aligned results!");
                }

            } else if (choice.equals("2") || choice.equals("3")) {
                boolean isBiword = choice.equals("3");
                System.out.print("Enter first " + (isBiword ? "biword (e.g., 'good morning')" : "word  (e.g., 'good')") + " > ");
                String word1 = scanner.nextLine().trim();

                System.out.print("Enter second " + (isBiword ? "biword (e.g., 'he said)" : "word (e.g., 'morning')") + " > ");
                String word2 = scanner.nextLine().trim();

                System.out.print("Enter maximum distance (e.g., 3) > ");
                int distance;
                try {
                    distance = Integer.parseInt(scanner.nextLine().trim());
                } catch (NumberFormatException e) {
                    System.out.println("Invalid distance.");
                    continue;
                }

                long startProx = System.nanoTime();
                List<Integer> proxRes = proximitySearch(word1, word2, distance,
                        isBiword ? biwordIndex.getBiwordIndex() : invertedIndex.getInvertedIndex());
                long timeProx = (System.nanoTime() - startProx) / 1000;

                System.out.println("\n[Results for: '" + word1 + "' near '" + word2 + "' (Max dist: " + distance + ")]");
                System.out.println("Proximity Output : " + proxRes + " (Found in " + timeProx + " µs)");
            }
        }
        scanner.close();
    }
}