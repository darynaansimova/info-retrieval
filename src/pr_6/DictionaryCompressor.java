package pr_6;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class DictionaryCompressor {

    /**
     * Front Coding.
     * [prefix_length] [suffix_length] [suffix_bytes]
     */
    public static byte[] encode(List<String> sortedWords) {
        if (sortedWords == null || sortedWords.isEmpty()) return new byte[0];

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        String previousWord = "";

        for (String currentWord : sortedWords) {
            int prefixLen = getCommonPrefixLength(previousWord, currentWord);
            String suffix = currentWord.substring(prefixLen);
            byte[] suffixBytes = suffix.getBytes(StandardCharsets.UTF_8);

            out.write(prefixLen);
            out.write(suffixBytes.length);
            out.writeBytes(suffixBytes);

            previousWord = currentWord;
        }
        return out.toByteArray();
    }

    public static List<String> decode(byte[] data) {
        List<String> words = new ArrayList<>();
        if (data == null || data.length == 0) return words;

        String previousWord = "";
        int i = 0;

        while (i < data.length) {
            int prefixLen = data[i++] & 0xFF;
            int suffixLen = data[i++] & 0xFF;

            String prefix = previousWord.substring(0, prefixLen);
            String suffix = new String(data, i, suffixLen, StandardCharsets.UTF_8);
            String currentWord = prefix + suffix;

            words.add(currentWord);
            previousWord = currentWord;
            i += suffixLen;
        }
        return words;
    }

    private static int getCommonPrefixLength(String s1, String s2) {
        int minLen = Math.min(s1.length(), s2.length());
        for (int i = 0; i < minLen; i++) {
            if (s1.charAt(i) != s2.charAt(i)) {
                return i;
            }
        }
        return minLen;
    }
}