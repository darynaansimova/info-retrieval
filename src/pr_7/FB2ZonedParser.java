package pr_7;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;

public class FB2ZonedParser {

    public ZonedDocument parse(File file, String docId) throws Exception {
        ZonedDocument document = new ZonedDocument(docId);

        XMLInputFactory factory = XMLInputFactory.newInstance();
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);

        try (InputStream inputStream = new FileInputStream(file)) {
            XMLStreamReader xmlReader = factory.createXMLStreamReader(inputStream);
            Zone currentZone = null;
            boolean isBinary = false;

            while (xmlReader.hasNext()) {
                int event = xmlReader.next();

                if (event == XMLStreamConstants.START_ELEMENT) {
                    String tagName = xmlReader.getLocalName().toLowerCase();

                    switch (tagName) {
                        case "book-title":
                            currentZone = Zone.TITLE;
                            break;
                        case "first-name":
                        case "last-name":
                        case "middle-name":
                            currentZone = Zone.AUTHOR;
                            break;
                        case "annotation":
                            currentZone = Zone.ANNOTATION;
                            break;
                        case "body":
                            currentZone = Zone.BODY;
                            break;
                        case "binary":
                            isBinary = true;
                            break;
                    }
                } else if (event == XMLStreamConstants.END_ELEMENT) {
                    String tagName = xmlReader.getLocalName().toLowerCase();
                    if (tagName.equals("binary")) {
                        isBinary = false;
                    }
                    // Reset zone if we exit a major section (simplified logic)
                    if (tagName.equals("book-title") || tagName.equals("author")
                            || tagName.equals("annotation") || tagName.equals("body")) {
                        currentZone = null;
                    }
                } else if (event == XMLStreamConstants.CHARACTERS && !isBinary) {
                    if (currentZone != null) {
                        document.appendText(currentZone, xmlReader.getText());
                    }
                }
            }
            xmlReader.close();
        }
        return document;
    }
}