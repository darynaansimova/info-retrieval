package pr_2;

import utils.ParserFactory;
import utils.Saveable;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.*;
import java.util.regex.*;
import java.util.stream.Collectors;

public class InvertedIndex implements Saveable {

    private final Map<String, ArrayList<Integer>> index = new TreeMap<>();
    private final List<File> files;
    private static final Pattern WORD_PATTERN = Pattern.compile(
            "\\+?(?:\\p{N}+\\s+)+|([\\p{Sc}#]?[\\p{L}\\p{N}]+(?:[://@/.,:'\\u2019-][\\p{L}\\p{N}]+)*/?)"
    );

    public InvertedIndex(List<File> files) {
        this.files = files != null ? files : new ArrayList<>();
        buildStructure();
    }

    private void buildStructure() {
        for (int i = 0; i < files.size(); i++) {
            File file = files.get(i);
            try (BufferedReader reader = ParserFactory.getParser(file).getReader(file)) {
                String line;
                while ((line = reader.readLine()) != null) {
                    processLine(line, i);
                }
            } catch (Exception e) {
                System.err.println("Index Error processing " + file.getName() + ": " + e.getMessage());
            }
        }
    }

    private void processLine(String line, int docId) {
        Matcher m = WORD_PATTERN.matcher(line);
        while (m.find()) {
            String word = m.group().toLowerCase().trim();
            if (!word.isEmpty()) {
                List<Integer> postings = index.computeIfAbsent(word, k -> new ArrayList<>());
                // only add if the list is empty OR the last element isn't the current docId
                if (postings.isEmpty() || postings.getLast() != docId) {
                    postings.add(docId);
                }
            }
        }
    }

    @Override
    public void storeAsText(String path) throws IOException {
        List<String> output = index.entrySet().stream()
                .map(e -> String.format("%-20s | %s", e.getKey(), e.getValue()))
                .collect(Collectors.toList());
        Files.write(Paths.get(path), output);
    }

    @Override
    public void serialize(String path) throws IOException {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(path))) {
            oos.writeObject(index);
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public void verifyAndCompare(String serPath, String txtPath) throws Exception {
        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(serPath))) {
            Map<String, Set<Integer>> loadedIndex = (Map<String, Set<Integer>>) ois.readObject();
            boolean ok = index.size() == loadedIndex.size();
            System.out.println("Index Integrity Check: " + (ok ? "PASSED" : "FAILED"));
        }
    }

    public void displayAll() {
        System.out.printf("%-20s | %s%n", "WORD", "POSTINGS (DOC IDs)");
        System.out.println("----------------------------------------");
        index.forEach((word, docs) -> System.out.printf("%-20s | %s%n", word, docs));
    }

    public Map<String, ArrayList<Integer>> getIndex() {
        return index;
    }
}