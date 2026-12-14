package utils;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.text.NumberFormat;
import java.util.Locale;

/**
 * Converts the binary dictionary file to multiple plain text files.
 * Splits output into files of max 0.5 GB each.
 */
public class BinaryToTextConverter {

    // 0.5 GB in bytes (512 MB)
    private static final long MAX_FILE_SIZE = 512L * 1024L * 1024L;
    // private static final long MAX_FILE_SIZE = 1024 * 1024 * 10; // Debug: 10MB test limit

    public static void main(String[] args) {

        // INPUT: The binary file
        Path inputPath = Paths.get("D:\\wikipedia_index_new\\full_dictionary.bin");

        // OUTPUT: The FOLDER where split files will be saved
        Path outputDir = Paths.get("D:\\index_txt");

        if (!Files.exists(inputPath)) {
            System.err.println("Error: Input file does not exist: " + inputPath);
            System.exit(1);
        }

        try {
            // Create output directory if it doesn't exist
            if (!Files.exists(outputDir)) {
                Files.createDirectories(outputDir);
            }
        } catch (IOException e) {
            System.err.println("Error creating output directory: " + e.getMessage());
            System.exit(1);
        }

        System.out.println("=== Binary Dictionary to Split Text Converter ===\n");
        System.out.println("Input binary : " + inputPath.toAbsolutePath());
        System.out.println("Output folder: " + outputDir.toAbsolutePath());
        System.out.println("Max file size: " + (MAX_FILE_SIZE / (1024 * 1024)) + " MB");
        System.out.println();

        long startTime = System.nanoTime();
        int termCount = 0;
        long totalPostings = 0;

        // Variables for file splitting
        int filePart = 1;
        long currentFileSize = 0;
        PrintWriter out = null;

        try (DataInputStream in = new DataInputStream(
                new BufferedInputStream(Files.newInputStream(inputPath)))) {

            // Initialize the first output file
            out = createNewWriter(outputDir, filePart);

            // Write header to the first file
            out.println("# Binary dictionary converted from: " + inputPath.getFileName());
            out.println("# Format: term: docID1 docID2 ...");
            // Estimate header size (minor approximation)
            currentFileSize += 100;

            while (true) {
                try {
                    // 1. Read Data
                    String term = in.readUTF();
                    int freq = in.readInt();
                    totalPostings += freq;
                    termCount++;

                    // 2. Build the string line
                    StringBuilder lineBuilder = new StringBuilder();
                    lineBuilder.append(term).append(":");
                    for (int i = 0; i < freq; i++) {
                        int docID = in.readInt();
                        lineBuilder.append(" ").append(docID);
                    }
                    String line = lineBuilder.toString();

                    // 3. Calculate byte size of this line (plus newline)
                    // We must use UTF-8 length to ensure file size accuracy
                    byte[] lineBytes = (line + System.lineSeparator()).getBytes(StandardCharsets.UTF_8);
                    long lineLength = lineBytes.length;

                    // 4. Check if we need to rotate to a new file
                    if (currentFileSize + lineLength > MAX_FILE_SIZE) {
                        out.close(); // Close current
                        filePart++;

                        // Open new file
                        out = createNewWriter(outputDir, filePart);
                        currentFileSize = 0;

                        System.out.println("   -> Created part " + filePart);
                    }

                    // 5. Write line
                    out.println(line);
                    currentFileSize += lineLength;

                    // Progress indicator
                    if (termCount % 100_000 == 0) {
                        System.out.printf("Processed %,d terms...\n", termCount);
                    }

                } catch (EOFException e) {
                    break; // End of input
                }
            }
        } catch (IOException e) {
            System.err.println("Error during conversion: " + e.getMessage());
            e.printStackTrace();
        } finally {
            // Ensure the last writer is closed
            if (out != null) {
                out.close();
            }
        }

        long endTime = System.nanoTime();
        double elapsedSec = (endTime - startTime) / 1_000_000_000.0;
        NumberFormat nf = NumberFormat.getInstance(Locale.US);

        System.out.println("\n=== Conversion Summary ===");
        System.out.printf("Total terms          : %s\n", nf.format(termCount));
        System.out.printf("Total postings       : %s\n", nf.format(totalPostings));
        System.out.printf("Total files created  : %d\n", filePart);
        System.out.printf("Time elapsed         : %.2f seconds\n", elapsedSec);
    }

    /**
     * Helper method to create a new BufferedWriter/PrintWriter for the next part.
     */
    private static PrintWriter createNewWriter(Path dir, int partNum) throws IOException {
        String fileName = String.format("dictionary_part%d.txt", partNum);
        Path filePath = dir.resolve(fileName);

        return new PrintWriter(
                new BufferedWriter(
                        new OutputStreamWriter(Files.newOutputStream(filePath), StandardCharsets.UTF_8)));
    }
}