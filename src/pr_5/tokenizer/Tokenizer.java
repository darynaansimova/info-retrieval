package pr_5.tokenizer;

import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream;
import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.analysis.TokenStream;
import org.apache.lucene.analysis.en.EnglishAnalyzer;
import org.apache.lucene.analysis.tokenattributes.CharTermAttribute;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamReader;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

public class Tokenizer implements Iterator<DocumentIndex>, AutoCloseable {

    private static final int QUEUE_CAPACITY = 1000;
    private static final int THREAD_POOL_SIZE = Runtime.getRuntime().availableProcessors();
    private static final DocumentIndex POISON_PILL = new DocumentIndex("POISON_PILL", new String[0]);

    private final BlockingQueue<DocumentIndex> outputQueue;
    private final ExecutorService workerPool;
    private final Thread xmlReaderThread;

    private DocumentIndex nextElement = null;
    private boolean isClosed = false;
    private static final AtomicInteger debugDocCount = new AtomicInteger(0);

    private InputStream fileStream;
    private InputStream bz2Stream;
    private XMLStreamReader reader;

    public Tokenizer(String filename) {
        this.outputQueue = new ArrayBlockingQueue<>(QUEUE_CAPACITY);
        this.workerPool = new ThreadPoolExecutor(
                THREAD_POOL_SIZE, THREAD_POOL_SIZE,
                0L, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(QUEUE_CAPACITY * 2),
                new ThreadPoolExecutor.CallerRunsPolicy()
        );

        try {
            initStreams(filename);
            this.xmlReaderThread = new Thread(this::readXmlLoop, "XML-Reader");
            this.xmlReaderThread.start();
            this.nextElement = pullNext();
        } catch (Exception e) {
            throw new RuntimeException("Failed to initialize Tokenizer", e);
        }
    }

    private void initStreams(String filename) throws Exception {
        XMLInputFactory factory = XMLInputFactory.newInstance();

        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);

        factory.setProperty("jdk.xml.entityExpansionLimit", "0");
        factory.setProperty("jdk.xml.totalEntitySizeLimit", "0");

        factory.setProperty(XMLInputFactory.IS_COALESCING, true);
        factory.setProperty(XMLInputFactory.IS_NAMESPACE_AWARE, true);
        this.fileStream = new BufferedInputStream(new FileInputStream(filename));
        this.bz2Stream = new BufferedInputStream(new BZip2CompressorInputStream(fileStream, true));
        this.reader = factory.createXMLStreamReader(bz2Stream, StandardCharsets.UTF_8.name());
    }

    private DocumentIndex pullNext() {
        try {
            DocumentIndex doc = outputQueue.take();
            if (doc == POISON_PILL) return null;
            return doc;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
    }

    @Override
    public boolean hasNext() {
        return nextElement != null;
    }

    @Override
    public DocumentIndex next() {
        if (nextElement == null) throw new NoSuchElementException();
        DocumentIndex current = nextElement;
        nextElement = pullNext();
        return current;
    }

    private void readXmlLoop() {
        try {
            String currentDocID = null;
            StringBuilder currentText = new StringBuilder();
            boolean insidePage = false;

            while (reader.hasNext()) {
                int event = reader.next();
                if (event == XMLStreamConstants.START_ELEMENT) {
                    String tagName = reader.getLocalName();
                    if ("page".equals(tagName)) {
                        insidePage = true;
                        currentDocID = null;
                        currentText.setLength(0);
                    } else if ("id".equals(tagName) && insidePage && currentDocID == null) {
                        currentDocID = reader.getElementText();
                    } else if ("text".equals(tagName) && insidePage) {
                        currentText.append(reader.getElementText());
                    }
                } else if (event == XMLStreamConstants.END_ELEMENT) {
                    if ("page".equals(reader.getLocalName())) {
                        insidePage = false;
                        if (currentDocID != null) {
                            String id = currentDocID;
                            String text = currentText.toString();
                            workerPool.submit(() -> processPage(id, text));
                        }
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            shutdownAndAwait();
        }
    }

    private static final ThreadLocal<Analyzer> analyzerLocal =
            ThreadLocal.withInitial(EnglishAnalyzer::new);

    private void processPage(String id, String rawWikiText) {
        try {
            String cleanText = FastWikiCleaner.clean(rawWikiText);
            List<String> tokens = new ArrayList<>(512);
            Analyzer analyzer = analyzerLocal.get();
            try (TokenStream stream = analyzer.tokenStream("content", cleanText)) {
                CharTermAttribute charTerm = stream.addAttribute(CharTermAttribute.class);
                stream.reset();
                while (stream.incrementToken()) {
                    String term = charTerm.toString();
                    if (term.length() < 50) {
                        tokens.add(term);
                    }
                }
                stream.end();
            }

            int count = debugDocCount.incrementAndGet();
            if (count <= 3) {
                System.out.println("DEBUG: Doc " + id + " -> Extracted " + tokens.size() + " tokens.");
            }

            outputQueue.put(new DocumentIndex(id, tokens.toArray(new String[0])));
        } catch (Exception e) {
            System.err.println("Error in DocID " + id + ": " + e.getMessage());
        }
    }

    private void shutdownAndAwait() {
        try {
            workerPool.shutdown();
            workerPool.awaitTermination(30, TimeUnit.MINUTES);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            try { outputQueue.put(POISON_PILL); } catch (InterruptedException ignored) {}
            closeResources();
        }
    }

    private void closeResources() {
        if (isClosed) return;
        isClosed = true;
        try { if (reader != null) reader.close(); } catch (Exception ignored) {}
        try { if (bz2Stream != null) bz2Stream.close(); } catch (Exception ignored) {}
        try { if (fileStream != null) fileStream.close(); } catch (Exception ignored) {}
    }

    @Override
    public void close() {
        xmlReaderThread.interrupt();
        workerPool.shutdownNow();
        closeResources();
    }

    // ------------------------------------------------------------------------
    // Wikipedia Cleaner
    // ------------------------------------------------------------------------
    private static class FastWikiCleaner {

        public static String clean(String input) {
            if (input == null || input.isEmpty()) return "";

            char[] data = input.toCharArray();
            int len = data.length;
            StringBuilder out = new StringBuilder(len);

            int i = 0;
            while (i < len) {
                char c = data[i];

                // skip <ref...> ... </ref>
                if (c == '<' && i + 3 < len && data[i + 1] == 'r' && data[i + 2] == 'e' && data[i + 3] == 'f') {
                    int end = findTagEnd(data, i, "ref");
                    if (end != -1) {
                        i = end;
                        continue;
                    }
                }

                // skip HTML comments <!-- ... -->
                if (c == '<' && i + 3 < len && data[i + 1] == '!' && data[i + 2] == '-' && data[i + 3] == '-') {
                    int end = indexOf(data, i + 4, "-->");
                    if (end != -1) {
                        i = end + 3;
                        continue;
                    }
                }

                // skip templates {{...}} and tables {| ... |}
                if (c == '{' && i + 1 < len) {
                    if (data[i + 1] == '{' || data[i + 1] == '|') {
                        int end = findNestedEnd(data, i, '{', '}');
                        if (end != -1) {
                            i = end;
                            continue;
                        }
                    }
                }

                // handle links [[...]] – keep the display text (after last '|')
                if (c == '[' && i + 1 < len && data[i + 1] == '[') {
                    int end = findNestedEnd(data, i, '[', ']');
                    if (end != -1) {
                        // inner content from i+2 to end-2
                        int innerStart = i + 2;
                        int innerEnd = end - 2;
                        if (innerEnd > innerStart) {
                            // find the last '|' inside
                            int lastPipe = -1;
                            for (int k = innerStart; k < innerEnd; k++) {
                                if (data[k] == '|') lastPipe = k;
                            }
                            int textStart = (lastPipe == -1) ? innerStart : lastPipe + 1;
                            for (int k = textStart; k < innerEnd; k++) {
                                out.append(data[k]);
                            }
                        }
                        i = end;
                        continue;
                    }
                }

                // skip heading markers '=' and formatting quotes '\'' – they are not content
                if (c == '=' || c == '\'') {
                    i++;
                    continue;
                }

                // append all other characters as they are
                out.append(c);
                i++;
            }
            return out.toString();
        }

        // Helper: check if substring matches at given index
        private static boolean match(char[] data, int idx, String pattern) {
            if (idx + pattern.length() > data.length) return false;
            for (int i = 0; i < pattern.length(); i++) {
                if (data[idx + i] != pattern.charAt(i)) return false;
            }
            return true;
        }

        // Helper: find first occurrence of pattern starting from 'start'
        private static int indexOf(char[] data, int start, String pattern) {
            for (int i = start; i <= data.length - pattern.length(); i++) {
                if (match(data, i, pattern)) return i;
            }
            return -1;
        }

        // Helper: find the end of a nested structure like {{ ... {{ ... }} ... }}
        // open/close are the characters used (e.g., '{' and '}')
        private static int findNestedEnd(char[] data, int start, char open, char close) {
            int depth = 0;
            int len = data.length;
            for (int i = start; i < len; i++) {
                if (data[i] == open) {
                    if (i + 1 < len && data[i + 1] == open) {
                        depth++;
                        i++; // skip second open
                    }
                } else if (data[i] == close) {
                    if (i + 1 < len && data[i + 1] == close) {
                        depth--;
                        i++; // skip second close
                        if (depth == 0) {
                            return i + 1; // return index after the last close
                        }
                    }
                }
            }
            return -1;
        }

        // Helper: skip an XML-like tag <ref ...> ... </ref>
        private static int findTagEnd(char[] data, int start, String tagName) {
            // find the end of the opening tag (first '>')
            int openEnd = indexOf(data, start, ">");
            if (openEnd == -1) return -1;

            // self-closing tag? <ref />
            if (openEnd > start && data[openEnd - 1] == '/') {
                return openEnd + 1;
            }

            // find the closing tag </tagName>
            String closeTag = "</" + tagName + ">";
            int closeStart = indexOf(data, openEnd, closeTag);
            if (closeStart == -1) return -1;

            return closeStart + closeTag.length();
        }
    }
}