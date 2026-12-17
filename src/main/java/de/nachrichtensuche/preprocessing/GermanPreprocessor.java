package de.nachrichtensuche.preprocessing;

import org.tartarus.snowball.ext.germanStemmer;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

public class GermanPreprocessor {

    private final Set<String> stopwords;
    private final boolean stemming;

    public GermanPreprocessor(boolean stemming) {
        this.stemming = stemming;
        this.stopwords = loadStopwords();
    }

    public List<String> process(String text) {
        String normalized = Normalizer.normalize(text, Normalizer.Form.NFC)
                .toLowerCase(Locale.GERMAN)
                .replaceAll("[^\\p{L}\\p{N}\\s]", " ");

        germanStemmer stemmer = new germanStemmer();
        List<String> tokens = new ArrayList<>();
        for (String token : normalized.split("\\s+")) {
            if (token.isEmpty() || stopwords.contains(token)) {
                continue;
            }
            if (stemming) {
                stemmer.setCurrent(token);
                stemmer.stem();
                token = stemmer.getCurrent();
            }
            tokens.add(token);
        }
        return tokens;
    }

    private static Set<String> loadStopwords() {
        try (InputStream in = GermanPreprocessor.class.getResourceAsStream("/stopwords-de.txt")) {
            if (in == null) {
                throw new IllegalStateException("stopwords-de.txt nicht im Classpath");
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            return reader.lines()
                    .map(line -> Normalizer.normalize(line.strip(), Normalizer.Form.NFC).toLowerCase(Locale.GERMAN))
                    .filter(line -> !line.isEmpty())
                    .collect(Collectors.toSet());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
