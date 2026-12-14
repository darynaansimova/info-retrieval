package pr_1;

import utils.ParserFactory;
import utils.Saveable;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

public class DictionaryManager implements Saveable {
    private final List<String> dictionary = new ArrayList<>();
    private long totalWords = 0;
    private long totalBytes = 0;

    private static final String NUMERIC_SEQ = "\\+?(?:\\p{N}+\\s+)+";
    private static final String CONNECTORS  = "[://@/.,:'\\u2019-]";
    private static final String WORD_CORE   = "[\\p{Sc}#]?[\\p{L}\\p{N}]+";

    private static final Pattern WORD_PATTERN = Pattern.compile(
            NUMERIC_SEQ + "|(" + WORD_CORE + "(?:" + CONNECTORS + "[\\p{L}\\p{N}]+)*/?)"
    );
    public void buildDictionary(File[] inputFiles) throws IOException {
        /*if (inputFiles == null || inputFiles.length < 10) {
            throw new IllegalArgumentException("Collection must contain at least 10 files.");
        }*/
        Set<String> tempSet = new HashSet<>();

        for (File file : inputFiles) {
            /*if (file.length() < 150 * 1024) {
                throw new IllegalArgumentException("Files must be 150 KB or more");
            }*/

            totalBytes += file.length();
            try (BufferedReader reader = ParserFactory.getParser(file).getReader(file)) {
                String line;
                while ((line = reader.readLine()) != null) {
                    processLine(line, tempSet);
                }
            } catch (Exception e) {
                System.err.println("Error processing " + file.getName() + ": " + e.getMessage());
            }
        }
        dictionary.addAll(tempSet);
        dictionary.sort(String::compareTo);
    }

    private void processLine(String line, Set<String> tempSet) {
        if (line == null) return;
        Matcher m = WORD_PATTERN.matcher(line);
        while (m.find()) {
            String word = m.group().toLowerCase().trim();

            tempSet.add(word);
            totalWords++;
        }
    }

    @Override
    public void storeAsText(String path) throws IOException {
        Files.write(Paths.get(path), dictionary);
    }

    @Override
    public void serialize(String path) throws IOException {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(path))) {
            oos.writeObject(dictionary);
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public void verifyAndCompare(String serPath, String txtPath) throws Exception {
        File serFile = new File(serPath);
        File txtFile = new File(txtPath);

        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(serFile))) {
            List<String> loaded = (List<String>) ois.readObject();
            boolean ok = dictionary.equals(loaded);

            System.out.println("\n--- Final Report ---");
            System.out.printf("Collection: %.2f MB | Total Words: %d | Unique: %d%n",
                    totalBytes / (1024.0 * 1024.0), totalWords, dictionary.size());
            System.out.printf("Text File Size: %d bytes%n", txtFile.length());
            System.out.printf("Serialized Size: %d bytes%n", serFile.length());
            System.out.println("Integrity Check: " + (ok ? "PASSED" : "FAILED"));
        }
    }

    public static void main(String[] args) throws Exception {
        DictionaryManager dm = new DictionaryManager();
        File folder = new File("C:\\Users\\Admin\\Documents\\test_data_pr7");

        dm.buildDictionary(Objects.requireNonNull(folder.listFiles()));
        dm.storeAsText("res.txt");
        dm.serialize("res.ser");
        dm.verifyAndCompare("res.ser", "res.txt");
    }

    public List<String> getDictionary() {
        return dictionary;
    }
}


