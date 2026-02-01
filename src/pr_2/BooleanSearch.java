package pr_2;

import java.io.File;
import java.util.*;
import java.util.stream.Collectors;

public class BooleanSearch {

    private final InvertedIndex index;
    private final int totalDocs;

    public BooleanSearch(InvertedIndex index) {
        this.index = index;
        this.totalDocs = index.getFileCount();
    }

    public BitSet evaluateMatrix(String query) {
        List<String> rpn = infixToRPN(tokenize(query));
        Stack<BitSet> stack = new Stack<>();

        for (String token : rpn) {
            if (isOperator(token)) {
                if (token.equals("NOT")) {
                    BitSet op = stack.pop();
                    BitSet res = new BitSet(totalDocs);
                    res.set(0, totalDocs);
                    res.andNot(op);
                    stack.push(res);
                } else {
                    BitSet right = stack.pop();
                    BitSet left = stack.pop();
                    if (token.equals("AND")) left.and(right);
                    else left.or(right);
                    stack.push(left);
                }
            } else {
                InvertedIndex.WordData data = index.getMasterIndex().get(token);
                stack.push(data != null ? (BitSet) data.getIncidence().clone() : new BitSet(totalDocs));
            }
        }
        return stack.pop();
    }

    public List<Integer> evaluateInvertedIndex(String query) {
        List<String> rpn = infixToRPN(tokenize(query));
        Stack<List<Integer>> stack = new Stack<>();

        for (String token : rpn) {
            if (isOperator(token)) {
                if (token.equals("NOT")) {
                    stack.push(notPostings(stack.pop()));
                } else {
                    List<Integer> right = stack.pop();
                    List<Integer> left = stack.pop();
                    stack.push(token.equals("AND") ? intersect(left, right) : union(left, right));
                }
            } else {
                InvertedIndex.WordData data = index.getMasterIndex().get(token);
                List<Integer> ids = (data == null) ? new ArrayList<>() :
                        data.getPostings().stream().map(InvertedIndex.Posting::getDocId).collect(Collectors.toList());
                stack.push(ids);
            }
        }
        return stack.pop();
    }

    private List<Integer> intersect(List<Integer> p1, List<Integer> p2) {
        List<Integer> res = new ArrayList<>();
        int i = 0, j = 0;
        while (i < p1.size() && j < p2.size()) {
            if (p1.get(i).equals(p2.get(j))) { res.add(p1.get(i)); i++; j++; }
            else if (p1.get(i) < p2.get(j)) i++;
            else j++;
        }
        return res;
    }

    private List<Integer> union(List<Integer> p1, List<Integer> p2) {
        TreeSet<Integer> set = new TreeSet<>(p1);
        set.addAll(p2);
        return new ArrayList<>(set);
    }

    private List<Integer> notPostings(List<Integer> p) {
        List<Integer> res = new ArrayList<>();
        Set<Integer> excluded = new HashSet<>(p);
        for (int i = 0; i < totalDocs; i++) {
            if (!excluded.contains(i)) res.add(i);
        }
        return res;
    }

    private List<String> tokenize(String query) {
        return Arrays.asList(query.replace("(", " ( ").replace(")", " ) ").trim().split("\\s+"));
    }

    //reverse polish notation
    private List<String> infixToRPN(List<String> tokens) {
        List<String> output = new ArrayList<>();
        Stack<String> stack = new Stack<>();
        Map<String, Integer> prec = Map.of("NOT", 3, "AND", 2, "OR", 1, "(", 0);

        for (String t : tokens) {
            String u = t.toUpperCase();
            if (u.equals("(")) stack.push(u);
            else if (u.equals(")")) {
                while (!stack.peek().equals("(")) output.add(stack.pop());
                stack.pop();
            } else if (prec.containsKey(u)) {
                while (!stack.isEmpty() && prec.get(stack.peek()) >= prec.get(u)) output.add(stack.pop());
                stack.push(u);
            } else output.add(t.toLowerCase());
        }
        while (!stack.isEmpty()) output.add(stack.pop());
        return output;
    }

    private boolean isOperator(String t) {
        return Set.of("AND", "OR", "NOT").contains(t.toUpperCase());
    }

    public static void main(String[] args) throws Exception {
        File folder = new File("C:\\Users\\Admin\\Documents\\test_data_pr1");
        InvertedIndex ii = new InvertedIndex(Arrays.asList(Objects.requireNonNull(folder.listFiles())));

        BooleanSearch searcher = new BooleanSearch(ii);
        String query = "(apple OR orange) AND NOT banana";

        // Matrix Comparison
        long start = System.nanoTime();
        BitSet matrixRes = searcher.evaluateMatrix(query);
        long timeMatrix = System.nanoTime() - start;

        // Inverted Index Comparison
        start = System.nanoTime();
        List<Integer> indexRes = searcher.evaluateInvertedIndex(query);
        long timeIndex = System.nanoTime() - start;

        System.out.println("Query: " + query);
        System.out.println("Matrix Result: " + matrixRes + " | Time: " + timeMatrix + " ns");
        System.out.println("Index Result: " + indexRes + " | Time: " + timeIndex + " ns");
    }
}