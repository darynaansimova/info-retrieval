package utils;

import java.io.BufferedReader;
import java.io.File;

public class FB2Parser implements DocumentParser {
    @Override
    public BufferedReader getReader(File file) throws Exception {
        return new BufferedReader(new FB2StreamingReader(file));
    }
}
