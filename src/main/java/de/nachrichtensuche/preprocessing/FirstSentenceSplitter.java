package de.nachrichtensuche.preprocessing;

import java.util.Locale;
import java.util.Set;
public class FirstSentenceSplitter implements TextSplitter {

    private static final int MAX_SENTENCE_CHARS = 200;
    private static final int FALLBACK_WORDS = 12;

    private static final Set<String> ABBREVIATIONS = Set.of(
            "dr", "prof", "mag", "ing", "dipl", "bzw", "ca", "etc", "vgl", "nr", "usw",
            "ua", "zb", "dh", "sog", "inkl", "evtl", "ggf", "bspw", "st", "abs", "mio", "mrd");

    @Override
    public TextSplit split(String rawText) {
        String text = rawText == null ? "" : rawText.strip();
        int end = findSentenceEnd(text);

        if (end == -1 || end > MAX_SENTENCE_CHARS) {
            return firstWords(text);
        }

        String sentence = text.substring(0, end);
        if (sentence.endsWith(".")) {
            sentence = sentence.substring(0, end - 1);
        }
        return new TextSplit(sentence.strip(), text.substring(end).strip(), false);
    }

    private int findSentenceEnd(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\n' || c == '\r') {
                return i;
            }
            boolean endChar = c == '.' || c == '?' || c == '!';
            boolean spaceAfter = i + 1 == text.length() || Character.isWhitespace(text.charAt(i + 1));
            if (endChar && spaceAfter && !(c == '.' && isException(wordBefore(text, i)))) {
                return i + 1;
            }
        }
        return -1;
    }

    private String wordBefore(String text, int dotIndex) {
        int start = text.lastIndexOf(' ', dotIndex - 1) + 1;
        return text.substring(start, dotIndex)
                .replaceAll("[^\\p{L}\\p{N}]", "")
                .toLowerCase(Locale.GERMAN);
    }

    private boolean isException(String word) {
        return word.matches("\\d{1,2}") || word.length() == 1 || ABBREVIATIONS.contains(word);
    }

    private TextSplit firstWords(String text) {
        String[] parts = text.split("\\s+", FALLBACK_WORDS + 1);
        if (parts.length <= FALLBACK_WORDS) {
            return new TextSplit(text, "", true);
        }
        String rest = parts[FALLBACK_WORDS];
        return new TextSplit(text.substring(0, text.length() - rest.length()).strip(), rest, true);
    }
}
