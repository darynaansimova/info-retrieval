package pr_8;

import utils.DocumentParser;
import utils.FB2Parser;

import java.io.*;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Indexer {

    private static final String NUMERIC_SEQ = "\\+?(?:\\p{N}+\\s+)+";
    private static final String CONNECTORS  = "[://@/.,:'\\u2019-]";
    private static final String WORD_CORE   = "[\\p{Sc}#]?[\\p{L}\\p{N}]+";

    private static final Pattern WORD_PATTERN = Pattern.compile(
            NUMERIC_SEQ + "|(" + WORD_CORE + "(?:" + CONNECTORS + "[\\p{L}\\p{N}]+)*/?)"
    );

    private static class DocRecord {
        int id;
        String filename;
        Map<String, Integer> termFrequencies = new HashMap<>();
        int maxTf = 0;
    }

    public static class VocabInfo {
        public int index;
        public double idf;

        public VocabInfo(int index, double idf) {
            this.index = index;
            this.idf = idf;
        }
    }

    public static List<String> tokenize(String text) {
        List<String> tokens = new ArrayList<>();
        Matcher matcher = WORD_PATTERN.matcher(text);
        while (matcher.find()) {
            String word = matcher.group().toLowerCase().trim();
            if (!word.isEmpty()) {
                tokens.add(word);
            }
        }
        return tokens;
    }

    public static void buildAndSaveIndex(File folder, String indexFilePath, String vocabFilePath) throws Exception {
        File[] files = folder.listFiles((dir, name) -> name.toLowerCase().endsWith(".fb2"));
        if (files == null || files.length == 0) {
            System.out.println("No FB2 files found in the directory.");
            return;
        }

        DocumentParser parser = new FB2Parser();
        List<DocRecord> docRecords = new ArrayList<>();
        Map<String, Integer> documentFrequencies = new HashMap<>();
        int docIdCounter = 1;

        System.out.println("Parsing documents and building vocabulary...");

        for (File file : files) {
            DocRecord record = new DocRecord();
            record.id = docIdCounter++;
            record.filename = file.getName();

            BufferedReader reader = parser.getReader(file);
            String line;
            Set<String> uniqueTermsInDoc = new TreeSet<>();

            while ((line = reader.readLine()) != null) {
                List<String> words = tokenize(line);
                for (String word : words) {
                    int count = record.termFrequencies.getOrDefault(word, 0) + 1;
                    record.termFrequencies.put(word, count);
                    record.maxTf = Math.max(record.maxTf, count);
                    uniqueTermsInDoc.add(word);
                }
            }
            reader.close();

            for (String term : uniqueTermsInDoc) {
                documentFrequencies.put(term, documentFrequencies.getOrDefault(term, 0) + 1);
            }
            docRecords.add(record);
        }

        List<String> vocabulary = new ArrayList<>(documentFrequencies.keySet());
        Collections.sort(vocabulary);
        int N = docRecords.size();

        System.out.println("Vocabulary size: " + vocabulary.size());
        System.out.println("Saving Vocabulary to " + vocabFilePath + "...");

        // --- SAVE VOCABULARY AND IDF ---
        try (PrintWriter vocabWriter = new PrintWriter(new FileWriter(vocabFilePath))) {
            for (int i = 0; i < vocabulary.size(); i++) {
                String term = vocabulary.get(i);
                // Add + 1.0 to smooth the IDF and prevent 0.0 weights
                double idf = Math.log((double) N / documentFrequencies.get(term)) + 1.0;
                vocabWriter.println(term + " " + idf);
            }
        }

        System.out.println("Calculating TF-IDF and saving Index to " + indexFilePath + "...");

        try (PrintWriter writer = new PrintWriter(new FileWriter(indexFilePath))) {
            writer.println(vocabulary.size());

            for (DocRecord record : docRecords) {
                double[] vector = new double[vocabulary.size()];

                for (int i = 0; i < vocabulary.size(); i++) {
                    String term = vocabulary.get(i);
                    int tf = record.termFrequencies.getOrDefault(term, 0);
                    if (tf > 0) {
                        double normalizedTf = (double) tf / record.maxTf;
                        double idf = Math.log((double) N / documentFrequencies.get(term)) + 1.0;
                        vector[i] = normalizedTf * idf;
                    } else {
                        vector[i] = 0.0;
                    }
                }

                writer.print(record.id + " " + record.filename);
                for (double val : vector) {
                    writer.print(" " + val);
                }
                writer.println();
            }
        }
        System.out.println("Index successfully saved.");
    }

    public static List<ClusterPruning.Document> loadIndex(String inputFilePath) throws IOException {
        List<ClusterPruning.Document> collection = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new FileReader(inputFilePath))) {
            String firstLine = reader.readLine();
            if (firstLine == null) return collection;

            int vocabSize = Integer.parseInt(firstLine.trim());

            String line;
            while ((line = reader.readLine()) != null) {
                String[] parts = line.trim().split("\\s+");
                int id = Integer.parseInt(parts[0]);
                double[] vector = new double[vocabSize];

                int vectorStartIdx = parts.length - vocabSize;
                for (int i = 0; i < vocabSize; i++) {
                    vector[i] = Double.parseDouble(parts[vectorStartIdx + i]);
                }
                collection.add(new ClusterPruning.Document(id, vector));
            }
        }
        return collection;
    }

    public static Map<String, VocabInfo> loadVocabulary(String vocabFilePath) throws IOException {
        Map<String, VocabInfo> vocabMap = new HashMap<>();
        try (BufferedReader reader = new BufferedReader(new FileReader(vocabFilePath))) {
            String line;
            int index = 0;
            while ((line = reader.readLine()) != null) {
                int lastSpaceIdx = line.lastIndexOf(' ');
                if (lastSpaceIdx != -1) {
                    String term = line.substring(0, lastSpaceIdx).trim();
                    String idfStr = line.substring(lastSpaceIdx + 1).trim();

                    if (!term.isEmpty() && !idfStr.isEmpty()) {
                        double idf = Double.parseDouble(idfStr);
                        vocabMap.put(term, new VocabInfo(index, idf));
                        index++;
                    }
                }
            }
        }
        return vocabMap;
    }
}