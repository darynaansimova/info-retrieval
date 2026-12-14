package pr_4;

import java.util.*;

public class ReverseTermTree{

    private final Set<String> reverseTree = new TreeSet<>();

    ReverseTermTree(Collection<String> dictionary){
        for (String word : dictionary) {
            reverseTree.add(new StringBuilder(word).reverse().toString());
        }
    }
}


