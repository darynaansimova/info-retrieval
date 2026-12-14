package pr_8;

import java.io.File;
import java.util.*;

public class Main {
    public static void main(String[] args) {
        String fb2DirectoryPath = "C:\\Users\\Admin\\Documents\\test_data_pr7";
        String indexFilePath = "pr7_index.txt";
        String vocabFilePath = "pr7_vocab.txt";

        File fb2Dir = new File(fb2DirectoryPath);

        try {
            File indexFile = new File(indexFilePath);
            File vocabFile = new File(vocabFilePath);
            Indexer.buildAndSaveIndex(fb2Dir, indexFilePath, vocabFilePath);

            List<ClusterPruning.Document> collection = Indexer.loadIndex(indexFilePath);
            Map<String, Indexer.VocabInfo> vocabulary = Indexer.loadVocabulary(vocabFilePath);

            if (collection.isEmpty() || vocabulary.isEmpty()) {
                System.out.println("Collection or vocabulary is empty. Exiting.");
                return;
            }

            Map<ClusterPruning.Document, List<ClusterPruning.Document>> clusters =
                    ClusterPruning.clusterDocuments(collection);

            System.out.println("Clustered " + collection.size() + " documents into " + clusters.size() + " groups.");
            System.out.println("Index file size " + indexFile.length());
            System.out.println("Vocabulary file size " + vocabFile.length());

            Scanner scanner = new Scanner(System.in);
            while (true) {
                System.out.println("\n------------------------------------------------");
                System.out.print("Enter search query (or type 'exit' to quit): ");
                String query = scanner.nextLine();

                if (query.trim().equalsIgnoreCase("exit")) break;

                double[] qVector = buildQueryVector(query, vocabulary);

                if (isVectorEmpty(qVector)) {
                    System.out.println("No matching terms found in the vocabulary.");
                    continue;
                }

                // find the closest leader
                ClusterPruning.Document bestLeader = null;
                double maxLeaderSim = -1.0;

                for (ClusterPruning.Document leader : clusters.keySet()) {
                    double sim = ClusterPruning.cosineSimilarity(qVector, leader.vector);
                    if (sim > maxLeaderSim) {
                        maxLeaderSim = sim;
                        bestLeader = leader;
                    }
                }

                if (bestLeader == null || maxLeaderSim <= 0.0) {
                    System.out.println("No relevant documents found.");
                    continue;
                }

                // search only within the closest leader's cluster
                System.out.println(">> Fast search targeting Cluster Leader " + bestLeader.id + "...");
                List<ClusterPruning.Document> candidates = new ArrayList<>();
                candidates.add(bestLeader);
                candidates.addAll(clusters.get(bestLeader));

                Map<ClusterPruning.Document, Double> scores = new HashMap<>();
                for (ClusterPruning.Document doc : candidates) {
                    double sim = ClusterPruning.cosineSimilarity(qVector, doc.vector);
                    if (sim > 0) {
                        scores.put(doc, sim);
                    }
                }

                // sort and print results
                if (scores.isEmpty()) {
                    System.out.println("No strong matches found in the target cluster.");
                } else {
                    scores.entrySet().stream()
                            .sorted(Map.Entry.<ClusterPruning.Document, Double>comparingByValue().reversed())
                            .forEach(entry -> System.out.printf("Match: Doc %d (Score: %.4f)\n",
                                    entry.getKey().id, entry.getValue()));
                }
            }
            scanner.close();

        } catch (Exception e) {
            System.err.println("An error occurred during execution:");
            e.printStackTrace();
        }
    }

    // method to convert a text query into a TF-IDF vector
    private static double[] buildQueryVector(String query, Map<String, Indexer.VocabInfo> vocabMap) {
        double[] qVector = new double[vocabMap.size()];
        List<String> tokens = Indexer.tokenize(query);

        if (tokens.isEmpty()) return qVector;

        Map<String, Integer> termFreqs = new HashMap<>();
        int maxTf = 0;
        for (String token : tokens) {
            int count = termFreqs.getOrDefault(token, 0) + 1;
            termFreqs.put(token, count);
            maxTf = Math.max(maxTf, count);
        }

        for (Map.Entry<String, Integer> entry : termFreqs.entrySet()) {
            Indexer.VocabInfo info = vocabMap.get(entry.getKey());
            if (info != null) {
                double tf = (double) entry.getValue() / maxTf;
                qVector[info.index] = tf * info.idf;
            }
        }
        return qVector;
    }

    // method to check if the query matched anything at all
    private static boolean isVectorEmpty(double[] vector) {
        for (double v : vector) {
            if (v > 0) return false;
        }
        return true;
    }
}