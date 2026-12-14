package pr_4;

import java.util.*;
import java.util.regex.Pattern;

public class PermutermIndex {

    private final TreeMap<String, String> index = new TreeMap<>();

    public PermutermIndex(Collection<String> dictionary) {
        for (String word : dictionary) {
            String term = word + " ";
            for (int i = 0; i < term.length(); i++) {
                String permutation = term.substring(i) + term.substring(0, i);
                index.put(permutation, word);
            }
        }
    }

    public List<String> search(String query) {

        if (!query.contains("*"))
            return index.keySet().contains(query + " ") ? Collections.singletonList(query) : Collections.emptyList();
        String augmented = query + " ";

        int lastStar = augmented.lastIndexOf('*');
        String rotated = augmented.substring(lastStar + 1) + augmented.substring(0, lastStar);

        String prefix = rotated.split("\\*")[0];
        Collection<String> candidates = index.subMap(prefix, prefix + Character.MAX_VALUE).values();

        String regex = "^" + query.replace("*", ".*") + "$";
        Pattern pattern = Pattern.compile(regex);
        return candidates.stream().filter(pattern.asPredicate()).toList();
    }

    public TreeMap<String, String> getIndex() {
        return index;
    }
}