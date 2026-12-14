package pr_2;

import utils.ParserFactory;
import utils.Saveable;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.*;
import java.util.regex.*;
import java.util.stream.Collectors;

public class IncidenceMatrix implements Saveable {

    private final Map<String, BitSet> matrix = new TreeMap<>();
    private final List<File> files;
    private static final Pattern WORD_PATTERN = Pattern.compile(
            "\\+?(?:\\p{N}+\\s+)+|([\\p{Sc}#]?[\\p{L}\\p{N}]+(?:[://@/.,:'\\u2019-][\\p{L}\\p{N}]+)*/?)"
    );

    public IncidenceMatrix(List<File> files) {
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
                System.err.println("Matrix Error processing " + file.getName() + ": " + e.getMessage());
            }
        }
    }

    private void processLine(String line, int docId) {
        Matcher m = WORD_PATTERN.matcher(line);
        while (m.find()) {
            String word = m.group().toLowerCase().trim();
            if (!word.isEmpty()) {
                matrix.computeIfAbsent(word, k -> new BitSet()).set(docId);
            }
        }
    }

    @Override
    public void storeAsText(String path) throws IOException {
        List<String> output = matrix.entrySet().stream()
                .map(e -> String.format("%-20s | %s", e.getKey(), e.getValue()))
                .collect(Collectors.toList());
        Files.write(Paths.get(path), output);
    }

    @Override
    public void serialize(String path) throws IOException {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(path))) {
            oos.writeObject(matrix);
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public void verifyAndCompare(String serPath, String txtPath) throws Exception {
        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(serPath))) {
            Map<String, BitSet> loadedMatrix = (Map<String, BitSet>) ois.readObject();
            boolean ok = matrix.size() == loadedMatrix.size();
            System.out.println("Matrix Integrity Check: " + (ok ? "PASSED" : "FAILED"));
        }
    }

    public void displayAll() {
        System.out.printf("%-20s | %s%n", "WORD", "INCIDENCE BITSET");
        System.out.println("----------------------------------------");
        matrix.forEach((word, bits) -> System.out.printf("%-20s | %s%n", word, bits));
    }

    public Map<String, BitSet> getMatrix() {
        return matrix;
    }
}