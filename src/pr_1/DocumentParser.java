package pr_1;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import java.io.*;

public interface DocumentParser {
    BufferedReader getReader(File file) throws Exception;
}

class FB2Parser implements DocumentParser {
    @Override
    public BufferedReader getReader(File file) throws Exception {
        return new BufferedReader(new FB2StreamingReader(file));
    }
}

class FB2StreamingReader extends Reader {
    private final XMLStreamReader xmlReader;
    private final InputStream inputStream;
    private StringReader currentSegment = new StringReader("");
    private boolean isBinary = false;

    public FB2StreamingReader(File file) throws Exception {
        this.inputStream = new FileInputStream(file);
        XMLInputFactory factory = XMLInputFactory.newInstance();
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        this.xmlReader = factory.createXMLStreamReader(inputStream);
    }

    @Override
    public int read(char[] cbuf, int off, int len) throws IOException {
        try {
            int totalRead = 0;
            while (totalRead < len) {
                int result = currentSegment.read(cbuf, off + totalRead, len - totalRead);
                if (result != -1) {
                    totalRead += result;
                } else {
                    if (!advanceToNextText()) return totalRead == 0 ? -1 : totalRead;
                }
            }
            return totalRead;
        } catch (XMLStreamException e) {
            throw new IOException(e);
        }
    }

    private boolean advanceToNextText() throws XMLStreamException {
        while (xmlReader.hasNext()) {
            int event = xmlReader.next();
            if (event == XMLStreamConstants.START_ELEMENT) {
                if (xmlReader.getLocalName().equalsIgnoreCase("binary")) isBinary = true;
            } else if (event == XMLStreamConstants.END_ELEMENT) {
                if (xmlReader.getLocalName().equalsIgnoreCase("binary")) isBinary = false;
            } else if (event == XMLStreamConstants.CHARACTERS && !isBinary) {
                currentSegment = new StringReader(xmlReader.getText() + " ");
                return true;
            }
        }
        return false;
    }

    @Override
    public void close() throws IOException {
        try {
            xmlReader.close();
            inputStream.close();
        } catch (XMLStreamException e) {
            throw new IOException(e);
        }
    }
}