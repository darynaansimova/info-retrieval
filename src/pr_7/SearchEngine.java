package pr_7;

import java.util.*;
import java.util.stream.Collectors;

public class SearchEngine {
    private final ZonedInvertedIndex index;
    private final Map<Zone, Double> zoneWeights;

    public SearchEngine(ZonedInvertedIndex index, Map<Zone, Double> zoneWeights) {
        this.index = index;
        this.zoneWeights = zoneWeights;

        double sum = zoneWeights.values().stream().mapToDouble(Double::doubleValue).sum();
        if (Math.abs(sum - 1.0) > 0.0001) {
            throw new IllegalArgumentException("Zone weights must sum to exactly 1.0");
        }
    }

    public List<Map.Entry<String, Double>> search(String query) {
        String[] queryTerms = query.toLowerCase().split("\\W+");

        Map<String, Map<Zone, Integer>> matchCounts = new HashMap<>();

        for (String term : queryTerms) {
            if (term.isEmpty()) continue;

            List<Posting> postings = index.getPostings(term);
            if (postings == null) continue;

            for (Posting posting : postings) {
                matchCounts.putIfAbsent(posting.docId, new EnumMap<>(Zone.class));
                Map<Zone, Integer> docZoneCounts = matchCounts.get(posting.docId);

                for (Zone zone : posting.zones) {
                    docZoneCounts.put(zone, docZoneCounts.getOrDefault(zone, 0) + 1);
                }
            }
        }

        // Compute the final weighted zone score for each document
        Map<String, Double> finalScores = new HashMap<>();

        for (Map.Entry<String, Map<Zone, Integer>> entry : matchCounts.entrySet()) {
            String docId = entry.getKey();
            Map<Zone, Integer> zoneMatches = entry.getValue();
            double totalScore = 0.0;

            for (Zone zone : Zone.values()) {
                int matchesInZone = zoneMatches.getOrDefault(zone, 0);

                // s_i = 1 if ALL query terms occur in the zone, 0 otherwise
                double s_i = (matchesInZone == queryTerms.length) ? 1.0 : 0.0;
                double g_i = zoneWeights.getOrDefault(zone, 0.0);

                totalScore += g_i * s_i;
            }

            if (totalScore > 0.0) {
                finalScores.put(docId, totalScore);
            }
        }

        // decreasing order
        return finalScores.entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .collect(Collectors.toList());
    }
}