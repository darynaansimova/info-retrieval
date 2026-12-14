package pr_3;

import java.io.Serial;
import java.io.Serializable;
import java.util.Arrays;

public class Posting implements Serializable {
    @Serial private static final long serialVersionUID = 2L;

    private final int docId;
    private int[] positions;
    private int size;

    public Posting(int docId) {
        this.docId = docId;
        this.positions = new int[4];
        this.size = 0;
    }

    public void addPosition(int pos) {
        if (size == positions.length) {
            positions = Arrays.copyOf(positions, size + (size >> 1) + 1);
        }
        positions[size++] = pos;
    }

    public void trim() {
        if (size < positions.length) {
            positions = Arrays.copyOf(positions, size);
        }
    }

    public int getDocId() { return docId; }
    public int[] getPositions() { return positions; }

    @Override
    public String toString() {
        return "DocID " + docId + " " + Arrays.toString(Arrays.copyOf(positions, size));
    }
}