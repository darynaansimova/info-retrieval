package pr_2;

import pr_1.ParserFactory;
import pr_1.Saveable;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.*;
import java.util.regex.*;
import java.util.stream.Collectors;

public class InvertedIndex implements Saveable {

    private final Map<String, WordData> masterIndex = new TreeMap<>();
    private final List<File> files;

    private static final Pattern WORD_PATTERN = Pattern.compile(
            "\\+?(?:\\p{N}+\\s+)+|([\\p{Sc}#]?[\\p{L}\\p{N}]+(?:[://@/.,:'\\u2019-][\\p{L}\\p{N}]+)*/?)"
    );

    public static class WordData implements Serializable {
        @Serial private static final long serialVersionUID = 2L;

        private final BitSet incidence = new BitSet();
        private final List<Posting> postings = new ArrayList<>();

        public BitSet getIncidence() { return incidence; }
        public List<Posting> getPostings() { return postings; }
    }

    public static class Posting implements Serializable {
        @Serial private static final long serialVersionUID = 2L;

        private final int docId;
        private int[] positions;
        private int size;

        Posting(int docId) {
            this.docId = docId;
            this.positions = new int[4];
            this.size = 0;
        }

        public void addPosition(int pos) {
            if (size == positions.length) {
                positions = Arrays.copyOf(positions, size + (size >> 1) + 1);
            }
            positions[size++] = pos;
        }

        public void trim() {
            if (size < positions.length) {
                positions = Arrays.copyOf(positions, size);
            }
        }

        @Override
        public String toString() {
            return "DocID " + docId + " " + Arrays.toString(positions);
        }

        public int getDocId() { return docId; }
    }

    public InvertedIndex(List<File> files) {
        this.files = files != null ? files : new ArrayList<>();
        buildStructures();
        trimPostings();
    }

    private void trimPostings() {
        masterIndex.values().forEach(data ->
                data.postings.forEach(Posting::trim)
        );
    }

    private int processLine(String line, int docId, int startPos) {
        Matcher m = WORD_PATTERN.matcher(line);
        int pos = startPos;
        while (m.find()) {
            String word = m.group().toLowerCase().trim();
            if (word.isEmpty()) continue;

            WordData data = masterIndex.computeIfAbsent(word, k -> new WordData());
            data.incidence.set(docId);

            List<Posting> postings = data.postings;
            Posting last = postings.isEmpty() ? null : postings.get(postings.size() - 1);

            if (last == null || last.docId != docId) {
                last = new Posting(docId);
                postings.add(last);
            }
            last.addPosition(pos++);
        }
        return pos;
    }

    private void buildStructures() {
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
        List<String> output = masterIndex.entrySet().stream()
                .map(entry -> String.format("%-20s | %s | %s",
                        entry.getKey(), entry.getValue().incidence, entry.getValue().postings))
                .collect(Collectors.toList());

        Files.write(Paths.get(path), output);
    }

    @Override
    public void serialize(String path) throws IOException {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(path))) {
            oos.writeObject(masterIndex);
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public void verifyAndCompare(String serPath, String txtPath) throws Exception {
        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(serPath))) {
            Map<String, WordData> loaded = (Map<String, WordData>) ois.readObject();

            boolean ok = masterIndex.size() == loaded.size();

            System.out.println("Dictionary Integrity Check (Size Match): " + (ok ? "PASSED" : "FAILED"));
            System.out.println("Total Unique Words: " + masterIndex.size());
        }
    }

    public void displayAll() {
        System.out.printf("%-15s | %s | %s%n",
                "WORD", "INCIDENCE", "POSTINGS");
        masterIndex.forEach((word, data) ->
                System.out.printf("%-15s | Incidence: %s | Postings: %s%n",
                        word, data.incidence, data.postings)
        );
    }

    public Map<String, WordData> getMasterIndex() {
        return masterIndex;
    }

    public int getFileCount() {
        return files.size();
    }

    public static void main(String[] args) throws Exception {
        File folder = new File("C:\\Users\\Admin\\Documents\\test_data_pr1");
        InvertedIndex ii = new InvertedIndex(Arrays.asList(Objects.requireNonNull(folder.listFiles())));

        ii.displayAll();
        ii.serialize("index.ser");
        ii.storeAsText("index.txt");

        ii.verifyAndCompare("index.ser", "index.txt");
    }
}