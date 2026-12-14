package pr_5;

import pr_5.indexing.SPIMI;
import pr_5.tokenizer.Tokenizer;

import java.io.*;
import java.nio.file.*;
import java.nio.file.*;
import java.text.NumberFormat;
import java.util.Locale;

public class Main {

    public static void main(String[] args) {

        String wikiFile = args.length >= 1
                ? args[0]
                : "D:\\enwiki-20260101-pages-articles-multistream.xml.bz2";
        String outputDir = args.length >= 2
                ? args[1]
                : "D:\\wikipedia_index_new";

        System.out.println("=== Wikipedia Indexing Performance Test ===\n");
        System.out.println("Input file : " + wikiFile);
        System.out.println("Output dir : " + outputDir);
        System.out.println();

        // ------------------------------------------------------------------
        // Initialize SPIMI
        // ------------------------------------------------------------------
        // blockSize = 200,000 documents per block
        // memoryLimit = 4 GB
        SPIMI spimi = new SPIMI(outputDir, 200_000, 4L * 1024L * 1024L * 1024L);

        // ------------------------------------------------------------------
        // Tokenization & SPIMI inversion
        // ------------------------------------------------------------------
        long phase1Start = System.nanoTime();
        Runtime runtime = Runtime.getRuntime();
        long memBefore = runtime.totalMemory() - runtime.freeMemory();

        int blocksCreated = 0;

        try (Tokenizer wikiTokenizer = new Tokenizer(wikiFile)) {
            spimi.setDocumentIndexStream(wikiTokenizer);

            System.out.println("[Phase 1] Starting SPIMI inversion...");
            spimi.SPIMIInvert();

            // blockNumber is package-private, accessible because Main is in same package
            blocksCreated = spimi.getBlockNumber();

        } catch (Exception e) {
            System.err.println("Fatal error during inversion: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }

        long phase1End = System.nanoTime();
        long memAfter = runtime.totalMemory() - runtime.freeMemory();

        double phase1Sec = (phase1End - phase1Start) / 1_000_000_000.0;
        long memUsedPhase1 = (memAfter - memBefore) / (1024 * 1024); // MB

        System.out.printf("[Phase 1] Completed in %.2f seconds\n", phase1Sec);
        System.out.printf("           Blocks created   : %d\n", blocksCreated);
        System.out.printf("           Memory delta     : %d MB\n\n", memUsedPhase1);

        // ------------------------------------------------------------------
        // Merging blocks
        // ------------------------------------------------------------------
        long phase2Start = System.nanoTime();
        memBefore = runtime.totalMemory() - runtime.freeMemory();

        System.out.println("[Phase 2] Starting multi‑pass merge...");
        spimi.mergeAllBlocks();

        long phase2End = System.nanoTime();
        memAfter = runtime.totalMemory() - runtime.freeMemory();

        double phase2Sec = (phase2End - phase2Start) / 1_000_000_000.0;
        long memUsedPhase2 = (memAfter - memBefore) / (1024 * 1024);

        System.out.printf("[Phase 2] Completed in %.2f seconds\n", phase2Sec);
        System.out.printf("           Memory delta     : %d MB\n\n", memUsedPhase2);

        // ------------------------------------------------------------------
        // Index statistics
        // ------------------------------------------------------------------
        Path finalDict = Paths.get(outputDir, "full_dictionary.bin");
        if (Files.exists(finalDict)) {
            try {
                long fileSizeBytes = Files.size(finalDict);
                double fileSizeMB = fileSizeBytes / (1024.0 * 1024.0);

                // Count terms and total postings by scanning the binary file
                int termCount = 0;
                long totalPostings = 0;

                try (DataInputStream in = new DataInputStream(
                        new BufferedInputStream(Files.newInputStream(finalDict)))) {
                    while (true) {
                        try {
                            in.readUTF();               // term (ignore)
                            int freq = in.readInt();     // frequency
                            termCount++;
                            totalPostings += freq;
                            in.skipBytes(freq * 4);
                        } catch (EOFException e) {
                            break;
                        }
                    }
                }

                NumberFormat nf = NumberFormat.getInstance(Locale.US);
                System.out.println("=== Final Index Statistics ===");
                System.out.printf("Dictionary file      : %s\n", finalDict);
                System.out.printf("File size            : %.2f MB\n", fileSizeMB);
                System.out.printf("Unique terms         : %s\n", nf.format(termCount));
                System.out.printf("Total postings       : %s\n", nf.format(totalPostings));
                System.out.printf("Average postings/term: %.2f\n",
                        termCount > 0 ? (double) totalPostings / termCount : 0);
            } catch (IOException e) {
                System.err.println("Error reading final dictionary: " + e.getMessage());
            }
        } else {
            System.err.println("Final dictionary not found at: " + finalDict);
        }

        // ------------------------------------------------------------------
        // Overall timing
        // ------------------------------------------------------------------
        long totalNano = (phase2End - phase1Start); // includes both phases
        double totalSec = totalNano / 1_000_000_000.0;
        System.out.printf("\nTotal indexing time   : %.2f seconds\n", totalSec);
        System.out.println("==========================================");
    }
}