package pr_5.indexing;

import pr_5.tokenizer.DocumentIndex;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public class SPIMI {

    private final int blockSize;
    private final long memoryLimitBytes;
    private int blockNumber = 0;
    private final String outputDirectory;
    private Iterator<DocumentIndex> documentIndexStream;
    private Map<String, ArrayList<Integer>> dictionary;

    public SPIMI(String outputDirectory, int blockSize, long memoryLimitBytes) {
        this.outputDirectory = outputDirectory;
        this.blockSize = blockSize;
        this.memoryLimitBytes = memoryLimitBytes;
        try { Files.createDirectories(Paths.get(outputDirectory)); } catch (IOException e) { e.printStackTrace(); }
    }

    public void setDocumentIndexStream(Iterator<DocumentIndex> documentIndexStream) {
        this.documentIndexStream = documentIndexStream;
    }

    public void SPIMIInvert() {
        int docCount = 0;
        blockNumber = 0;
        dictionary = new HashMap<>();
        long currentDictionaryBytes = 0;

        try {
            while (documentIndexStream.hasNext()) {
                DocumentIndex docIndex = documentIndexStream.next();
                if (docIndex == null) continue;

                int docID;
                try {
                    docID = Integer.parseInt(docIndex.getDocID());
                } catch (NumberFormatException e) { continue; }

                String[] terms = docIndex.getTerms();
                if (terms == null || terms.length == 0) continue;

                for (String term : terms) {
                    if (!dictionary.containsKey(term)) {
                        currentDictionaryBytes += (term.length() * 2L) + 60; // Rough overhead estimate
                    }
                    dictionary.computeIfAbsent(term, k -> new ArrayList<>()).add(docID);
                }

                docCount++;

                if (currentDictionaryBytes > memoryLimitBytes || docCount >= blockSize) {
                    System.out.println("Flushing block " + (blockNumber + 1) + " (" + docCount + " docs)");
                    writeBlockToDisk();
                    dictionary = new HashMap<>();
                    docCount = 0;
                    currentDictionaryBytes = 0;
                }
            }
        } finally {
            if (!dictionary.isEmpty()) {
                System.out.println("Final flush of remaining " + dictionary.size() + " terms...");
                writeBlockToDisk();
            }
        }
    }

    private void writeBlockToDisk() {
        blockNumber++;
        File file = Paths.get(outputDirectory, "block" + blockNumber + ".bin").toFile();
        List<String> sortedTerms = new ArrayList<>(dictionary.keySet());
        Collections.sort(sortedTerms);

        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(file)))) {
            for (String term : sortedTerms) {
                ArrayList<Integer> postings = dictionary.get(term);
                out.writeUTF(term);
                out.writeInt(postings.size());
                for (Integer id : postings) out.writeInt(id);
            }
        } catch (IOException e) { e.printStackTrace(); }
    }

    public void mergeAllBlocks() {
        if (blockNumber == 0) {
            System.out.println("No blocks to merge.");
            return;
        }
        if (blockNumber == 1) {
            try {
                Path src = Paths.get(outputDirectory, "block1.bin");
                Path dest = Paths.get(outputDirectory, "full_dictionary.bin");
                Files.move(src, dest, StandardCopyOption.REPLACE_EXISTING);
                System.out.println("Single block renamed to full_dictionary.bin");
            } catch(IOException e) { e.printStackTrace(); }
            return;
        }
        System.out.println("Starting merge for " + blockNumber + " blocks...");

        int mergeFanIn = 50;
        List<Path> currentBlocks = new ArrayList<>();

        for (int i = 1; i <= blockNumber; i++) {
            currentBlocks.add(Paths.get(outputDirectory, "block" + i + ".bin"));
        }

        int pass = 1;
        while (currentBlocks.size() > 1) {
            System.out.println("Merge pass " + pass + ": " + currentBlocks.size() + " files");
            List<Path> nextBlocks = new ArrayList<>();
            int fileIndex = 0;

            while (fileIndex < currentBlocks.size()) {
                int end = Math.min(fileIndex + mergeFanIn, currentBlocks.size());
                List<Path> group = currentBlocks.subList(fileIndex, end);
                Path outFile = Paths.get(outputDirectory, "merge_pass" + pass + "_" + (nextBlocks.size() + 1) + ".bin");

                mergeBlockGroup(group, outFile);
                nextBlocks.add(outFile);
                fileIndex = end;
            }

            for (Path p : currentBlocks) {
                try { Files.deleteIfExists(p); } catch (IOException ignored) {}
            }

            currentBlocks = nextBlocks;
            pass++;
        }

        try {
            Files.move(currentBlocks.get(0), Paths.get(outputDirectory, "full_dictionary.bin"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new RuntimeException("Failed to rename final dictionary: " + e.getMessage());
        }
    }

    private void mergeBlockGroup(List<Path> blockFiles, Path outputFile) {
        PriorityQueue<BlockReader> queue = new PriorityQueue<>();
        List<BlockReader> readers = new ArrayList<>();

        try {
            for (Path p : blockFiles) {
                try {
                    BlockReader br = new BlockReader(p.toFile());
                    queue.add(br);
                    readers.add(br);
                } catch (EOFException e) {
                    // Empty file, skip
                }
            }

            // Don't create empty merge files if queue is empty
            if (queue.isEmpty()) return;

            try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(outputFile.toFile()), 65536))) {
                while (!queue.isEmpty()) {
                    BlockReader top = queue.peek();
                    String term = top.currentTerm;

                    TreeSet<Integer> mergedPostings = new TreeSet<>();

                    while (!queue.isEmpty() && queue.peek().currentTerm.equals(term)) {
                        BlockReader br = queue.poll();
                        for(int docId : br.currentPostings) mergedPostings.add(docId);
                        if (br.next()) queue.add(br);
                    }

                    out.writeUTF(term);
                    out.writeInt(mergedPostings.size());
                    for (int docId : mergedPostings) out.writeInt(docId);
                }
            }
        } catch (IOException e) {
            throw new RuntimeException("Merge group failed: " + e.getMessage());
        } finally {
            for (BlockReader br : readers) br.close();
        }
    }

    public int getBlockNumber() {
        return blockNumber;
    }

    private static class BlockReader implements Comparable<BlockReader>, AutoCloseable {
        private final DataInputStream in;
        String currentTerm;
        int[] currentPostings;

        public BlockReader(File file) throws IOException {
            this.in = new DataInputStream(new BufferedInputStream(new FileInputStream(file), 65536));
            if (!next()) throw new EOFException("Empty file");
        }

        public boolean next() {
            try {
                currentTerm = in.readUTF();
                int freq = in.readInt();
                currentPostings = new int[freq];
                for (int i = 0; i < freq; i++) currentPostings[i] = in.readInt();
                return true;
            } catch (EOFException e) {
                return false;
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }

        @Override
        public int compareTo(BlockReader other) {
            return this.currentTerm.compareTo(other.currentTerm);
        }

        @Override
        public void close() {
            try { in.close(); } catch (IOException ignored) {}
        }
    }
}