package pr_6;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class Main {

    public static void main(String[] args) {
        String indexPath = "C:\\Users\\Admin\\Desktop\\uni_stuff\\year_2\\InformationalRetrieval\\index.ser";
        String dictPath = "C:\\Users\\Admin\\Desktop\\uni_stuff\\year_2\\InformationalRetrieval\\res.ser";

        String baseDir = "C:\\Users\\Admin\\Desktop\\uni_stuff\\year_2\\InformationalRetrieval\\";

        try {
            System.out.println("Завантаження даних з файлів...");
            List<String> dictionary = loadDictionary(dictPath);
            Map<String, ? extends Collection<Integer>> index = loadIndex(indexPath);
            System.out.println("Дані успішно завантажено!\n");

            saveRawOriginalDictionary(dictionary, baseDir + "dict_original.bin");
            saveRawOriginalIndex(index, baseDir + "index_original.bin");
            System.out.println("Оригінальні дані збережено у .bin для порівняння розмірів.\n");

            System.out.println("--------------------------------------------------\n");

            byte[] compressedDict = testDictionaryCompression(dictionary);
            saveRawBytes(compressedDict, baseDir + "dict_compressed.bin");
            saveSerializedObject(compressedDict, baseDir + "dict_compressed.ser");
            System.out.println("Стиснутий словник збережено у файли .bin та .ser\n");

            System.out.println("--------------------------------------------------\n");

            Map<String, byte[]> compressedIndex = testIndexCompression(index);
            saveSerializedObject(compressedIndex, baseDir + "index_compressed.ser");
            saveRawIndexBytes(compressedIndex, baseDir + "index_compressed.bin");
            System.out.println("Стиснутий індекс збережено у файли .bin та .ser\n");

        } catch (Exception e) {
            System.err.println("Помилка під час виконання: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private static byte[] testDictionaryCompression(List<String> dictionary) {
        System.out.println("=== МЕТРИКИ СЛОВНИКА (FRONT CODING) ===");

        long originalSizeBytes = 0;
        for (String word : dictionary) {
            originalSizeBytes += word.getBytes(StandardCharsets.UTF_8).length;
        }

        long startEncode = System.currentTimeMillis();
        byte[] compressedDict = DictionaryCompressor.encode(dictionary);
        long endEncode = System.currentTimeMillis();

        long startDecode = System.currentTimeMillis();
        List<String> decompressedDict = DictionaryCompressor.decode(compressedDict);
        long endDecode = System.currentTimeMillis();

        boolean isIdentical = dictionary.equals(decompressedDict);

        System.out.println("Кількість слів: " + dictionary.size());
        System.out.println("Успішність розтискання (ідентичність): " + (isIdentical ? "ТАК" : "НІ"));
        System.out.println("Час стискання: " + (endEncode - startEncode) + " мс");
        System.out.println("Час розтискання: " + (endDecode - startDecode) + " мс");
        System.out.println("Початковий розмір слів: " + originalSizeBytes + " байт");
        System.out.println("Стиснутий розмір (Front Coding): " + compressedDict.length + " байт");
        double ratio = (1.0 - ((double) compressedDict.length / originalSizeBytes)) * 100;
        System.out.printf("Економія пам'яті: %.2f%%\n", ratio);

        return compressedDict;
    }

    private static Map<String, byte[]> testIndexCompression(Map<String, ? extends Collection<Integer>> index) {
        System.out.println("=== МЕТРИКИ ІНВЕРТОВАНОГО ІНДЕКСУ (VARIABLE BYTE CODE) ===");

        Map<String, byte[]> compressedIndex = new HashMap<>();
        Map<String, List<Integer>> decompressedIndex = new HashMap<>();

        long originalSizeBytes = 0;
        long compressedSizeBytes = 0;

        long startEncode = System.currentTimeMillis();
        for (Map.Entry<String, ? extends Collection<Integer>> entry : index.entrySet()) {
            List<Integer> postings = new ArrayList<>(entry.getValue());
            Collections.sort(postings);

            originalSizeBytes += (postings.size() * 4L);

            byte[] compressedPostings = InvertedIndexCompressor.encode(postings);
            compressedSizeBytes += compressedPostings.length;
            compressedIndex.put(entry.getKey(), compressedPostings);
        }
        long endEncode = System.currentTimeMillis();

        long startDecode = System.currentTimeMillis();
        for (Map.Entry<String, byte[]> entry : compressedIndex.entrySet()) {
            List<Integer> decompressedPostings = InvertedIndexCompressor.decode(entry.getValue());
            decompressedIndex.put(entry.getKey(), decompressedPostings);
        }
        long endDecode = System.currentTimeMillis();

        boolean isIdentical = true;
        for (Map.Entry<String, ? extends Collection<Integer>> entry : index.entrySet()) {
            List<Integer> originalList = new ArrayList<>(entry.getValue());
            Collections.sort(originalList);
            List<Integer> decompressedList = decompressedIndex.get(entry.getKey());

            if (!originalList.equals(decompressedList)) {
                isIdentical = false;
                break;
            }
        }

        System.out.println("Кількість термінів в індексі: " + index.size());
        System.out.println("Успішність розтискання (ідентичність): " + (isIdentical ? "ТАК" : "НІ"));
        System.out.println("Час стискання: " + (endEncode - startEncode) + " мс");
        System.out.println("Час розтискання: " + (endDecode - startDecode) + " мс");
        System.out.println("Початковий розмір списків: " + originalSizeBytes + " байт");
        System.out.println("Стиснутий розмір списків: " + compressedSizeBytes + " байт");

        if (originalSizeBytes > 0) {
            double ratio = (1.0 - ((double) compressedSizeBytes / originalSizeBytes)) * 100;
            System.out.printf("Економія пам'яті: %.2f%%\n", ratio);
        }

        return compressedIndex;
    }

    @SuppressWarnings("unchecked")
    private static List<String> loadDictionary(String path) throws IOException, ClassNotFoundException {
        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(path))) {
            return (ArrayList<String>) ois.readObject();
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, ? extends Collection<Integer>> loadIndex(String path) throws IOException, ClassNotFoundException {
        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(path))) {
            return (Map<String, ? extends Collection<Integer>>) ois.readObject();
        }
    }

    // Збереження оригінального словника у сирий бінарний формат (просто текст у байтах)
    private static void saveRawOriginalDictionary(List<String> dictionary, String path) throws IOException {
        try (FileOutputStream fos = new FileOutputStream(path)) {
            for (String word : dictionary) {
                fos.write(word.getBytes(StandardCharsets.UTF_8));
            }
        }
    }

    // Збереження оригінального індексу (кожен docID записується як 4 байти)
    private static void saveRawOriginalIndex(Map<String, ? extends Collection<Integer>> index, String path) throws IOException {
        try (DataOutputStream dos = new DataOutputStream(new FileOutputStream(path))) {
            for (Collection<Integer> postings : index.values()) {
                for (Integer docId : postings) {
                    dos.writeInt(docId); // Запис 32-бітного (4 байти) числа
                }
            }
        }
    }

    // Збереження сирих байтів (для стиснутих даних)
    private static void saveRawBytes(byte[] data, String path) throws IOException {
        try (FileOutputStream fos = new FileOutputStream(path)) {
            fos.write(data);
        }
    }

    // Злиття всіх масивів байтів стиснутого індексу в один файл
    private static void saveRawIndexBytes(Map<String, byte[]> index, String path) throws IOException {
        try (FileOutputStream fos = new FileOutputStream(path)) {
            for (byte[] postings : index.values()) {
                fos.write(postings);
            }
        }
    }

    // Збереження серіалізованих об'єктів Java
    private static void saveSerializedObject(Object obj, String path) throws IOException {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(path))) {
            oos.writeObject(obj);
        }
    }
}