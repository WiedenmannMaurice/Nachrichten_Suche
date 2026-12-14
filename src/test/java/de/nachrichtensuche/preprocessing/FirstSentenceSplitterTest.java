package de.nachrichtensuche.preprocessing;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FirstSentenceSplitterTest {

    private final FirstSentenceSplitter splitter = new FirstSentenceSplitter();

    @Test
    void splitsAtFirstSentenceEnd() {
        TextSplit s = splitter.split("App sei nicht so angenommen worden wie geplant. Wegen zu geringer Nutzung schaltet ...");
        assertEquals("App sei nicht so angenommen worden wie geplant", s.firstSentence());
        assertEquals("Wegen zu geringer Nutzung schaltet ...", s.body());
        assertFalse(s.fallback());
    }

    @Test
    void dateIsNotASentenceEnd() {
        TextSplit s = splitter.split("Am 10. September beginnt die Saison. Text.");
        assertEquals("Am 10. September beginnt die Saison", s.firstSentence());
    }

    @Test
    void yearAtEndIsASentenceEnd() {
        TextSplit s = splitter.split("Der Gewinn stieg 2016. Text.");
        assertEquals("Der Gewinn stieg 2016", s.firstSentence());
    }

    @Test
    void abbreviationsAreNotASentenceEnd() {
        TextSplit s = splitter.split("Regeln z. B. für Dr. Müller. Text.");
        assertEquals("Regeln z. B. für Dr. Müller", s.firstSentence());
    }

    @Test
    void dotInsideWordIsIgnored() {
        TextSplit s = splitter.split("derStandard.at startet Angebot. Text.");
        assertEquals("derStandard.at startet Angebot", s.firstSentence());
        assertEquals("Text.", s.body());
    }

    @Test
    void questionMarkStaysInSentence() {
        TextSplit s = splitter.split("Wer gewinnt? Analyse.");
        assertEquals("Wer gewinnt?", s.firstSentence());
        assertEquals("Analyse.", s.body());
    }

    @Test
    void fallsBackToFirstTwelveWords() {
        TextSplit s = splitter.split("eins zwei drei vier fünf sechs sieben acht neun zehn elf zwölf dreizehn vierzehn");
        assertEquals("eins zwei drei vier fünf sechs sieben acht neun zehn elf zwölf", s.firstSentence());
        assertEquals("dreizehn vierzehn", s.body());
        assertTrue(s.fallback());
    }

    @Test
    void emptyTextGivesEmptyResult() {
        TextSplit s = splitter.split("");
        assertEquals("", s.firstSentence());
        assertEquals("", s.body());
    }
}
