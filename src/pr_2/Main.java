package pr_2;

import java.io.File;
import java.util.Arrays;
import java.util.List;

public class Main {
    public static void main(String[] args) throws Exception {
        File folder = new File("C:\\Users\\Admin\\Documents\\test_data_pr7");
        File[] fileArray = folder.listFiles();

        if (fileArray == null || fileArray.length == 0) {
            System.err.println("Directory not found or is empty.");
            return;
        }

        List<File> files = Arrays.asList(fileArray);

        System.out.println("--- BUILDING INCIDENCE MATRIX ---");
        IncidenceMatrix matrix = new IncidenceMatrix(files);
        matrix.displayAll();
        matrix.serialize("matrix.ser");
        matrix.storeAsText("matrix.txt");
        matrix.verifyAndCompare("matrix.ser", "matrix.txt");

        System.out.println("\n--- BUILDING INVERTED INDEX ---");

        InvertedIndex index = new InvertedIndex(files);
        index.displayAll();
        index.serialize("index.ser");
        index.storeAsText("index.txt");
        index.verifyAndCompare("index.ser", "index.txt");

        System.out.println("\n--- Final Report ---");

        // 1. Calculate the total size of the original collection in MB
        long collectionSizeBytes = 0;
        for (File f : files) {
            if (f.isFile()) {
                collectionSizeBytes += f.length();
            }
        }
        double collectionSizeMB = collectionSizeBytes / (1024.0 * 1024.0);


        // 3. Get the sizes of the generated files (using the index files as the benchmark)
        File textFile = new File("index.txt");
        File serializedFile = new File("index.ser");

        // 4. Output the formatted report
        System.out.printf("Collection: %.2f MB",
                collectionSizeMB);
        System.out.println("Text File Size: " + textFile.length() + " bytes");
        System.out.println("Serialized Size: " + serializedFile.length() + " bytes");
    }
}