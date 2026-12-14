package utils;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;

public class ParserFactory {
    public static DocumentParser getParser(File file) {
        String name = file.getName().toLowerCase();
        if (name.endsWith(".xml") || name.endsWith(".fb2")) return new FB2Parser();
        return f -> new BufferedReader(new FileReader(f));
    }
}
