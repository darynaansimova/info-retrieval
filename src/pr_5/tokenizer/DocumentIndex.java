package pr_5.tokenizer;

public class DocumentIndex {
    private final String[] terms;
    private final String docID;

    public DocumentIndex(String docID, String[] terms) {
        this.docID = docID;
        this.terms = terms;
    }

    public String[] getTerms() { return terms; }
    public String getDocID() { return docID; }
}