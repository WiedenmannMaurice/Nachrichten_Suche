package de.nachrichtensuche.app;

import de.nachrichtensuche.Article;
import de.nachrichtensuche.Config;
import de.nachrichtensuche.DatasetLoader;
import de.nachrichtensuche.preprocessing.FirstSentenceSplitter;
import de.nachrichtensuche.preprocessing.GermanPreprocessor;
import de.nachrichtensuche.retrieval.bm25.Bm25;
import de.nachrichtensuche.retrieval.embedding.E5Search;

import java.util.List;

public record SearchEngines(List<Article> articles, Bm25 bm25, E5Search e5) {

    public static SearchEngines build() throws Exception {
        List<Article> articles = DatasetLoader.load(Config.DATA, new FirstSentenceSplitter());
        List<String> sentences = articles.stream().map(Article::firstSentence).toList();

        GermanPreprocessor preprocessor = new GermanPreprocessor(Config.STEMMING);
        List<List<String>> tokens = sentences.stream().map(preprocessor::process).toList();
        Bm25 bm25 = new Bm25(tokens, preprocessor, Config.K1, Config.B);

        E5Search e5 = new E5Search(sentences);
        return new SearchEngines(articles, bm25, e5);
    }
}
