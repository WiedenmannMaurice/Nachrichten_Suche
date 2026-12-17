package de.nachrichtensuche;

import de.nachrichtensuche.preprocessing.FirstSentenceSplitter;
import de.nachrichtensuche.preprocessing.GermanPreprocessor;
import de.nachrichtensuche.preprocessing.TextSplit;
import de.nachrichtensuche.preprocessing.TextSplitter;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class DatasetLoader {

    public static List<Article> load(Path csv, TextSplitter splitter) throws IOException {
        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setDelimiter(';')
                .setQuote('\'')
                .build();

        List<Article> articles = new ArrayList<>();
        try (Reader reader = Files.newBufferedReader(csv, StandardCharsets.UTF_8);
             CSVParser parser = format.parse(reader)) {

            for (CSVRecord record : parser) {
                String label = record.get(0);
                TextSplit split = splitter.split(record.get(1));
                articles.add(new Article(articles.size(), split.firstSentence(), split.body(), label));
            }
        }
        return articles;
    }

    public static void main(String[] args) throws IOException {
        TextSplitter splitter = new FirstSentenceSplitter();

        int[] fallbacks = {0};
        TextSplitter counting = text -> {
            TextSplit split = splitter.split(text);
            if (split.fallback()) {
                fallbacks[0]++;
            }
            return split;
        };

        List<Article> articles = load(Path.of("articles.csv"), counting);
        System.out.println("Anzahl: " + articles.size());

        Random random = new Random(42);
        for (int i = 0; i < 20; i++) {
            Article a = articles.get(random.nextInt(articles.size()));
            System.out.println(a.label() + " | " + a.firstSentence());
        }

        double avgWords = articles.stream()
                .mapToInt(a -> a.firstSentence().isBlank() ? 0 : a.firstSentence().split("\\s+").length)
                .average()
                .orElse(0);
        System.out.println();
        System.out.printf("Fallback: %d von %d (%.1f %%)%n",
                fallbacks[0], articles.size(), 100.0 * fallbacks[0] / articles.size());
        System.out.printf("Durchschnittliche Länge des ersten Satzes: %.1f Wörter%n", avgWords);

        GermanPreprocessor plain = new GermanPreprocessor(false);
        GermanPreprocessor stemmed = new GermanPreprocessor(true);
        System.out.println();
        for (int i = 0; i < 3; i++) {
            Article a = articles.get(random.nextInt(articles.size()));
            System.out.println(a.firstSentence());
            System.out.println("  ohne Stemming: " + plain.process(a.firstSentence()));
            System.out.println("  mit Stemming:  " + stemmed.process(a.firstSentence()));
        }
    }
}
