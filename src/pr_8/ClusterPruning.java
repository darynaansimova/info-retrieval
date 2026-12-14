package pr_8;

import java.util.*;

public class ClusterPruning {

    static class Document {
        int id;
        double[] vector;

        public Document(int id, double[] vector) {
            this.id = id;
            this.vector = vector;
        }
    }

    public static double cosineSimilarity(double[] v1, double[] v2) {
        double dotProduct = 0.0, normA = 0.0, normB = 0.0;
        for (int i = 0; i < v1.length; i++) {
            dotProduct += v1[i] * v2[i];
            normA += Math.pow(v1[i], 2);
            normB += Math.pow(v2[i], 2);
        }
        if (normA == 0 || normB == 0) return 0.0;
        return dotProduct / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    public static Map<Document, List<Document>> clusterDocuments(List<Document> collection) {
        int n = collection.size();
        int numLeaders = (int) Math.sqrt(n);

        List<Document> leaders = new ArrayList<>();
        List<Document> followers = new ArrayList<>();

        Collections.shuffle(collection, new Random(42)); // seed для стабільності тестів
        for (int i = 0; i < collection.size(); i++) {
            if (i < numLeaders) {
                leaders.add(collection.get(i));
            } else {
                followers.add(collection.get(i));
            }
        }

        Map<Document, List<Document>> clusters = new HashMap<>();
        for (Document leader : leaders) {
            clusters.put(leader, new ArrayList<>());
        }

        for (Document follower : followers) {
            Document bestLeader = null;
            double maxSimilarity = -1.0;

            for (Document leader : leaders) {
                double sim = cosineSimilarity(follower.vector, leader.vector);
                if (sim > maxSimilarity) {
                    maxSimilarity = sim;
                    bestLeader = leader;
                }
            }
            if (bestLeader != null) {
                clusters.get(bestLeader).add(follower);
            }
        }

        return clusters;
    }
}