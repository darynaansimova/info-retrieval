package pr_6;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;

public class InvertedIndexCompressor {

    /**
     * Converts a sorted list of docIDs to gaps and encodes them using VBC.
     */
    public static byte[] encode(List<Integer> docIDs) {
        if (docIDs == null || docIDs.isEmpty()) return new byte[0];

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int previousId = 0;

        for (int docId : docIDs) {
            int gap = docId - previousId;
            encodeNumber(gap, out);
            previousId = docId;
        }
        return out.toByteArray();
    }

    /**
     * Decodes a VBC byte array back into a list of absolute docIDs.
     */
    public static List<Integer> decode(byte[] data) {
        List<Integer> docIDs = new ArrayList<>();
        if (data == null || data.length == 0) return docIDs;

        int previousId = 0;
        int n = 0;

        for (byte b : data) {
            int unsignedByte = b & 0xFF;
            if (unsignedByte < 128) { // Continuation bit is 0
                n = 128 * n + unsignedByte;
            } else { // Continuation bit is 1
                n = 128 * n + (unsignedByte - 128);
                int docId = previousId + n; // absolute docID
                docIDs.add(docId);
                previousId = docId;
                n = 0;
            }
        }
        return docIDs;
    }

    /**
     * Helper to encode a single gap into the Variable Byte format.
     */
    private static void encodeNumber(int n, ByteArrayOutputStream out) {
        List<Integer> bytes = new ArrayList<>();
        while (true) {
            bytes.addFirst(n % 128);
            if (n < 128) break;
            n /= 128;
        }
        // continuation bit to 1 on the very last byte
        int lastIndex = bytes.size() - 1;
        bytes.set(lastIndex, bytes.get(lastIndex) + 128);

        for (int b : bytes) {
            out.write(b);
        }
    }
}