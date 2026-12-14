package pr_3;

import utils.ParserFactory;
import utils.Saveable;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class BiwordIndex implements Saveable {

    private final Map<String, List<Posting>> biwordIndex = new TreeMap<>();
    private final List<File> files;

    private static final Pattern WORD_PATTERN = Pattern.compile(
            "\\+?(?:\\p{N}+\\s+)+|([\\p{Sc}#]?[\\p{L}\\p{N}]+(?:[://@/.,:'\\u2019-][\\p{L}\\p{N}]+)*/?)"
    );

    public BiwordIndex(List<File> files) {
        this.files = files != null ? files : new ArrayList<>();
        buildIndex();
        trimPostings();
    }

    private void trimPostings() {
        biwordIndex.values().forEach(postings -> postings.forEach(Posting::trim));
    }

    private void buildIndex() {
        for (int i = 0; i < files.size(); i++) {
            File file = files.get(i);
            try (BufferedReader reader = ParserFactory.getParser(file).getReader(file)) {
                String line;

                String prevWord = null;
                int currentPosition = 0;

                while ((line = reader.readLine()) != null) {
                    Matcher m = WORD_PATTERN.matcher(line);
                    while (m.find()) {
                        String currentWord = m.group().toLowerCase().trim();
                        if (currentWord.isEmpty()) continue;

                        if (prevWord != null) {
                            String biword = prevWord + " " + currentWord;
                            // the position of the biword is the position of its first word
                            addEntry(biword, i, currentPosition - 1);
                        }

                        prevWord = currentWord;
                        currentPosition++;
                    }
                }
            } catch (Exception e) {
                System.err.println("Error processing biwords in " + file.getName() + ": " + e.getMessage());
            }
        }
    }

    private void addEntry(String biword, int docId, int pos) {
        List<Posting> postings = biwordIndex.computeIfAbsent(biword, k -> new ArrayList<>());
        Posting last = postings.isEmpty() ? null : postings.getLast();

        if (last == null || last.getDocId() != docId) {
            last = new Posting(docId);
            postings.add(last);
        }
        last.addPosition(pos);
    }

    @Override
    public void storeAsText(String path) throws IOException {
        List<String> output = biwordIndex.entrySet().stream()
                .map(entry -> String.format("%-30s | %s", entry.getKey(), entry.getValue()))
                .collect(Collectors.toList());
        Files.write(Paths.get(path), output);
    }

    @Override
    public void serialize(String path) throws IOException {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(path))) {
            oos.writeObject(biwordIndex);
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public void verifyAndCompare(String serPath, String txtPath) throws Exception {
        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(serPath))) {
            Map<String, List<Posting>> loaded = (Map<String, List<Posting>>) ois.readObject();
            boolean ok = biwordIndex.size() == loaded.size();
            System.out.println("Dictionary Integrity Check (Size Match): " + (ok ? "PASSED" : "FAILED"));
            System.out.println("Total Unique Biwords: " + biwordIndex.size());
        }
    }

    public void displayAll() {
        System.out.printf("%-20s | %s%n", "BIWORD", "POSTINGS");
        System.out.println("---------------------------------------------------------");
        biwordIndex.forEach((word, postings) ->
                System.out.printf("%-20s | %s%n", word, postings)
        );
    }

    public Map<String, List<Posting>> getBiwordIndex() {
        return biwordIndex;
    }

    public static void main(String[] args) throws Exception {
        File folder = new File("C:\\Users\\Admin\\Documents\\test_data_pr7");
        File[] fileArray = folder.listFiles();

        if (fileArray == null) {
            System.err.println("Directory not found.");
            return;
        }

        BiwordIndex bi = new BiwordIndex(Arrays.asList(fileArray));

        bi.displayAll();
        bi.serialize("bi.ser");
        bi.storeAsText("bi.txt");
        bi.verifyAndCompare("bi.ser", "bi.txt");
    }
}