package utils;

import java.io.IOException;

public interface Saveable {
    void storeAsText(String path) throws IOException;

    void serialize(String path) throws IOException;

    void verifyAndCompare(String serPath, String txtPath) throws Exception;
}
