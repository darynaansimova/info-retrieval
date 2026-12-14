package pr_7;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.*;
import java.util.stream.Collectors;

class Posting {
    public final String docId;
    public final EnumSet<Zone> zones;

    public Posting(String docId) {
        this.docId = docId;
        this.zones = EnumSet.noneOf(Zone.class);
    }

    @Override
    public String toString() {
        return docId + " " + zones.toString();
    }
}

public class ZonedInvertedIndex {
    private final Map<String, List<Posting>> index = new TreeMap<>();

    public void addDocument(ZonedDocument doc) {
        String docId = doc.getDocId();

        for (Zone zone : Zone.values()) {
            String text = doc.getZoneText(zone);
            if (text.isEmpty()) continue;

            String[] tokens = text.toLowerCase().split("\\W+");

            for (String token : tokens) {
                if (token.isEmpty()) continue;

                index.putIfAbsent(token, new ArrayList<>());
                List<Posting> postings = index.get(token);

                // Find if we already have a posting for this docId
                Posting currentPosting = null;
                if (!postings.isEmpty() && postings.getLast().docId.equals(docId)) {
                    currentPosting = postings.getLast();
                } else {
                    currentPosting = new Posting(docId);
                    postings.add(currentPosting);
                }

                currentPosting.zones.add(zone);
            }
        }
    }
    public List<Posting> getPostings(String term) {
        return index.get(term);
    }

    public void storeAsText(String path) throws IOException {
        List<String> output = index.entrySet().stream()
                .map(e -> {
                    String term = e.getKey();
                    String postingsList = e.getValue().stream()
                            .map(Posting::toString)
                            .collect(Collectors.joining(", "));

                    return String.format("%-20s | %s", term, postingsList);
                })
                .collect(Collectors.toList());

        Files.write(Paths.get(path), output);
    }

    public Map<String, List<Posting>> getIndex() {
        return index;
    }
}