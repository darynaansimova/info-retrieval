package pr_4;

import java.util.*;
import java.util.regex.Pattern;

public class TermTreeSearch {
    private final TreeSet<String> tree;
    private final TreeSet<String> reverseTree;

    public TermTreeSearch(Collection<String> dictionary) {
        this.tree = new TreeSet<>(dictionary);
        this.reverseTree = new TreeSet<>();
        for (String word : dictionary) {
            reverseTree.add(new StringBuilder(word).reverse().toString());
        }
    }

    public List<String> search(String query) {
        // no *
        if (!query.contains("*")) {
            return tree.contains(query) ? List.of(query) : List.of();
        }

        int firstStar = query.indexOf('*');
        int lastStar = query.lastIndexOf('*');

        // Only one asterisk, and it's at the very end.
        if (firstStar == lastStar && lastStar == query.length() - 1) {
            String prefix = query.substring(0, query.length() - 1);
            return new ArrayList<>(tree.subSet(prefix, prefix + Character.MAX_VALUE));
        }

        // Only one asterisk, and it's at the very beginning.
        if (firstStar == lastStar && firstStar == 0) {
            String suffixRev = new StringBuilder(query.substring(1)).reverse().toString();
            Set<String> matches = reverseTree.subSet(suffixRev, suffixRev + Character.MAX_VALUE);
            return matches.stream()
                    .map(s -> new StringBuilder(s).reverse().toString())
                    .toList();
        }

        // complex queries
        String prefix = query.substring(0, firstStar);
        String suffix = query.substring(lastStar + 1);

        Set<String> prefixCandidates = null;
        Set<String> suffixCandidatesRev = null;

        if (!prefix.isEmpty()) {
            prefixCandidates = tree.subSet(prefix, prefix + Character.MAX_VALUE);
        }
        if (!suffix.isEmpty()) {
            String suffixRev = new StringBuilder(suffix).reverse().toString();
            suffixCandidatesRev = reverseTree.subSet(suffixRev, suffixRev + Character.MAX_VALUE);
        }

        // Find the smallest boundary set
        Collection<String> candidates;
        if (prefixCandidates != null && suffixCandidatesRev != null) {
            if (prefixCandidates.size() <= suffixCandidatesRev.size()) {
                candidates = prefixCandidates;
            } else {
                candidates = suffixCandidatesRev.stream()
                        .map(s -> new StringBuilder(s).reverse().toString())
                        .toList();
            }
        } else if (prefixCandidates != null) {
            candidates = prefixCandidates;
        } else if (suffixCandidatesRev != null) {
            candidates = suffixCandidatesRev.stream()
                    .map(s -> new StringBuilder(s).reverse().toString())
                    .toList();
        } else {
            // Extreme edge case: query is just "*" or "**"
            candidates = tree;
        }

        String regex = "^" + query.replace("*", ".*") + "$";
        Pattern pattern = Pattern.compile(regex);

        return candidates.stream()
                .filter(pattern.asPredicate())
                .toList();
    }
}