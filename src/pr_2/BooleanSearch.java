package pr_2;

import java.io.File;
import java.util.*;

public class BooleanSearch {

    private final Map<String, BitSet> incidenceMatrix;
    private final Map<String, ArrayList<Integer>> invertedIndex;
    private final int totalDocs;

    public BooleanSearch(Map<String, BitSet> incidenceMatrix, Map<String, ArrayList<Integer>> invertedIndex, int totalDocs) {
        this.incidenceMatrix = incidenceMatrix;
        this.invertedIndex = invertedIndex;
        this.totalDocs = totalDocs;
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

                    if (token.equals("AND")) {
                        left.and(right);
                    } else {
                        left.or(right);
                    }
                    stack.push(left);
                }
            } else {
                BitSet data = incidenceMatrix.get(token);
                stack.push(data != null ? (BitSet) data.clone() : new BitSet(totalDocs));
            }
        }
        return stack.isEmpty() ? new BitSet() : stack.pop();
    }

    public Set<Integer> evaluateInvertedIndex(String query) {
        List<String> rpn = infixToRPN(tokenize(query));
        Stack<Set<Integer>> stack = new Stack<>();

        for (String token : rpn) {
            if (isOperator(token)) {
                if (token.equals("NOT")) {
                    Set<Integer> op = stack.pop();
                    Set<Integer> res = new HashSet<>();
                    for (int i = 0; i < totalDocs; i++) res.add(i);
                    res.removeAll(op);
                    stack.push(res);
                } else {
                    Set<Integer> right = stack.pop();
                    Set<Integer> left = stack.pop();

                    if (token.equals("AND")) {
                        left.retainAll(right);
                    } else {
                        left.addAll(right);
                    }
                    stack.push(left);
                }
            } else {
                ArrayList<Integer> data = invertedIndex.get(token);
                stack.push(data != null ? new HashSet<>(data) : new HashSet<>());
            }
        }
        return stack.isEmpty() ? new HashSet<>() : stack.pop();
    }

    private List<String> tokenize(String query) {
        return Arrays.asList(query.replace("(", " ( ").replace(")", " ) ").trim().split("\\s+"));
    }

    // Converts standard query (Infix) to Reverse Polish Notation (RPN) using the Shunting-yard algorithm
    private List<String> infixToRPN(List<String> tokens) {
        List<String> output = new ArrayList<>();
        Stack<String> stack = new Stack<>();
        Map<String, Integer> prec = Map.of("NOT", 3, "AND", 2, "OR", 1, "(", 0);

        for (String t : tokens) {
            String u = t.toUpperCase();
            if (u.equals("(")) {
                stack.push(u);
            } else if (u.equals(")")) {
                while (!stack.isEmpty() && !stack.peek().equals("(")) output.add(stack.pop());
                if (!stack.isEmpty()) stack.pop();
            } else if (prec.containsKey(u)) {
                while (!stack.isEmpty() && prec.getOrDefault(stack.peek(), -1) >= prec.get(u)) {
                    output.add(stack.pop());
                }
                stack.push(u);
            } else {
                output.add(t.toLowerCase());
            }
        }
        while (!stack.isEmpty()) output.add(stack.pop());
        return output;
    }

    private boolean isOperator(String t) {
        return Set.of("AND", "OR", "NOT").contains(t.toUpperCase());
    }

    public static void main(String[] args) throws Exception {
        File folder = new File("C:\\Users\\Admin\\Documents\\test_data_pr1");
        File[] fileArray = folder.listFiles();
        if (fileArray == null) {
            System.err.println("Directory not found!");
            return;
        }
        List<File> files = Arrays.asList(fileArray);

        System.out.println("Building dictionaries... Please wait.");
        IncidenceMatrix matrixBuilder = new IncidenceMatrix(files);
        InvertedIndex indexBuilder = new InvertedIndex(files);
        int totalDocs = files.size();

        BooleanSearch searcher = new BooleanSearch(matrixBuilder.getMatrix(), indexBuilder.getIndex(), totalDocs);
        Scanner scanner = new Scanner(System.in);

        System.out.println("\n--- BOOLEAN SEARCH INTERACTIVE TESTER ---");
        System.out.println("Available Operators: AND, OR, NOT, ( )");
        System.out.println("Examples:");
        System.out.println("  apple OR orange");
        System.out.println("  ( apple OR orange ) AND NOT potato");
        System.out.println("Type 'exit' to quit.\n");

        while (true) {
            System.out.print("Enter Query > ");
            String query = scanner.nextLine().trim();

            if (query.equalsIgnoreCase("exit")) {
                System.out.println("Exiting search...");
                break;
            }
            if (query.isEmpty()) continue;

            try {
                long startMatrix = System.nanoTime();
                BitSet matrixRes = searcher.evaluateMatrix(query);
                long timeMatrix = System.nanoTime() - startMatrix;

                long startIndex = System.nanoTime();
                Set<Integer> indexRes = searcher.evaluateInvertedIndex(query);
                long timeIndex = System.nanoTime() - startIndex;

                System.out.println("\n[Results]");
                System.out.println("Matrix Output : " + matrixRes + " (Found in " + timeMatrix / 1000 + " \u00B5s)");
                System.out.println("Index Output  : " + indexRes + " (Found in " + timeIndex / 1000 + " \u00B5s)\n");
            } catch (Exception e) {
                System.out.println("Invalid query syntax. Please try again.\n");
            }
        }
        scanner.close();
    }
}