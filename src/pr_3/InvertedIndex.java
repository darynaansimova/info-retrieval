package pr_3;

import utils.ParserFactory;
import utils.Saveable;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.*;
import java.util.regex.*;
import java.util.stream.Collectors;

public class InvertedIndex implements Saveable {

    private final Map<String, List<Posting>> invertedIndex = new TreeMap<>();
    private final List<File> files;

    private static final Pattern WORD_PATTERN = Pattern.compile(
            "\\+?(?:\\p{N}+\\s+)+|([\\p{Sc}#]?[\\p{L}\\p{N}]+(?:[://@/.,:'\\u2019-][\\p{L}\\p{N}]+)*/?)"
    );

    public InvertedIndex(List<File> files) {
        this.files = files != null ? files : new ArrayList<>();
        buildIndex();
        trimPostings();
    }

    private void trimPostings() {
        invertedIndex.values().forEach(postings -> postings.forEach(Posting::trim));
    }

    private int processLine(String line, int docId, int startPos) {
        Matcher m = WORD_PATTERN.matcher(line);
        int pos = startPos;
        while (m.find()) {
            String word = m.group().toLowerCase().trim();
            if (word.isEmpty()) continue;
            List<Posting> postings = invertedIndex.computeIfAbsent(word, k -> new ArrayList<>());

            Posting last = postings.isEmpty() ? null : postings.getLast();

            if (last == null || last.getDocId() != docId) {
                last = new Posting(docId);
                postings.add(last);
            }
            last.addPosition(pos++);
        }
        return pos; // return the absolute position
    }

    private void buildIndex() {
        for (int i = 0; i < files.size(); i++) {
            File file = files.get(i);
            try (BufferedReader reader = ParserFactory.getParser(file).getReader(file)) {
                String line;
                int currentPosition = 0;
                while ((line = reader.readLine()) != null) {
                    currentPosition = processLine(line, i, currentPosition);
                }
            } catch (Exception e) {
                System.err.println("Error processing " + file.getName() + ": " + e.getMessage());
            }
        }
    }

    @Override
    public void storeAsText(String path) throws IOException {
        List<String> output = invertedIndex.entrySet().stream()
                .map(entry -> String.format("%-20s | %s", entry.getKey(), entry.getValue()))
                .collect(Collectors.toList());

        Files.write(Paths.get(path), output);
    }

    @Override
    public void serialize(String path) throws IOException {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(path))) {
            oos.writeObject(invertedIndex);
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public void verifyAndCompare(String serPath, String txtPath) throws Exception {
        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(serPath))) {
            Map<String, List<Posting>> loaded = (Map<String, List<Posting>>) ois.readObject();
            boolean ok = invertedIndex.size() == loaded.size();
            System.out.println("Dictionary Integrity Check (Size Match): " + (ok ? "PASSED" : "FAILED"));
            System.out.println("Total Unique Words: " + invertedIndex.size());
        }
    }

    public void displayAll() {
        System.out.printf("%-15s | %s%n", "WORD", "POSTINGS");
        invertedIndex.forEach((word, postings) ->
                System.out.printf("%-15s | Postings: %s%n", word, postings)
        );
    }

    public Map<String, List<Posting>> getInvertedIndex() {
        return invertedIndex;
    }

    public int getFileCount() {
        return files.size();
    }
}