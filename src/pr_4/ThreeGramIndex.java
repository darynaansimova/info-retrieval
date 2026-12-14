package pr_4;

import java.util.*;
import java.util.regex.Pattern;

public class ThreeGramIndex {

    private final Set<String> dictionary;
    private final Map<String, Set<String>> index = new HashMap<>();

    public ThreeGramIndex(Collection<String> dictionary) {
        this.dictionary = new HashSet<>(dictionary);
        for (String word : this.dictionary) {
            String modified = " " + word + " ";
            for (int i = 0; i < modified.length() - 2; i++) {
                String gram = modified.substring(i, i + 3);
                index.computeIfAbsent(gram, k -> new HashSet<>()).add(word);
            }
        }
    }

    public List<String> search(String query) {
        if (!query.contains("*")) {
            return dictionary.contains(query) ? Collections.singletonList(query) : Collections.emptyList();
        }

        Set<String> queryGrams = createThreeGrams(query);

        // if a query is short
        if (queryGrams.isEmpty()) {
            return performFullScan(query);
        }

        // sort grams by how few words they map to (smallest sets first)
        List<String> sortedGrams = new ArrayList<>(queryGrams);
        sortedGrams.sort(Comparator.comparingInt(g -> index.getOrDefault(g, Collections.emptySet()).size()));
        // start intersection with the smallest set
        Set<String> candidates = new HashSet<>(index.getOrDefault(sortedGrams.getFirst(), Collections.emptySet()));

        if (candidates.isEmpty()) return Collections.emptyList();

        for (int i = 1; i < sortedGrams.size(); i++) {
            Set<String> nextSet = index.getOrDefault(sortedGrams.get(i), Collections.emptySet());
            candidates.retainAll(nextSet);
            if (candidates.isEmpty()) return Collections.emptyList();
        }

        Pattern pattern = Pattern.compile("^" + query.replace("*", ".*") + "$");
        return candidates.stream()
                .filter(pattern.asPredicate())
                .sorted()
                .toList();
    }

    private Set<String> createThreeGrams(String query) {
        String[] parts = query.split("\\*", -1);
        Set<String> queryGrams = new HashSet<>();

        for (int i = 0; i < parts.length; i++) {
            String segment = parts[i];
            if (segment.isEmpty()) continue;

            String processed = (i == 0 && !query.startsWith("*") ? " " : "")
                    + segment
                    + (i == parts.length - 1 && !query.endsWith("*") ? " " : "");

            for (int j = 0; j < processed.length() - 2; j++) {
                queryGrams.add(processed.substring(j, j + 3));
            }
        }
        return queryGrams;
    }

    private List<String> performFullScan(String query) {
        Pattern pattern = Pattern.compile("^" + query.replace("*", ".*") + "$");
        return dictionary.stream()
                .filter(pattern.asPredicate())
                .sorted()
                .toList();
    }

    public Map<String, Set<String>> getIndex() {
        return index;
    }
}