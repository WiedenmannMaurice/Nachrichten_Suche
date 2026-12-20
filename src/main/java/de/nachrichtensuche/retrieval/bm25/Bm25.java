package de.nachrichtensuche.retrieval.bm25;

import de.nachrichtensuche.preprocessing.GermanPreprocessor;
import de.nachrichtensuche.retrieval.SearchResult;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

public class Bm25 {

    private final Map<String, Map<Integer, Integer>> postings = new HashMap<>();
    private final int[] docLengths;
    private final double avgdl;

    private final GermanPreprocessor preprocessor;
    private final double k1;
    private final double b;

    public Bm25(List<List<String>> documents, GermanPreprocessor preprocessor, double k1, double b) {
        this.preprocessor = preprocessor;
        this.k1 = k1;
        this.b = b;
        this.docLengths = new int[documents.size()];

        long total = 0;
        for (int docId = 0; docId < documents.size(); docId++) {
            List<String> tokens = documents.get(docId);
            docLengths[docId] = tokens.size();
            total += tokens.size();
            for (String token : tokens) {
                postings.computeIfAbsent(token, t -> new HashMap<>()).merge(docId, 1, Integer::sum);
            }
        }
        this.avgdl = documents.isEmpty() ? 0 : (double) total / documents.size();
    }

    public double idf(String term) {
        int n = docLengths.length;
        int df = postings.getOrDefault(term, Map.of()).size();
        return Math.log(1 + (n - df + 0.5) / (df + 0.5));
    }

    public List<SearchResult> search(String query, int k) {
        double[] scores = new double[docLengths.length];

        for (String term : new LinkedHashSet<>(preprocessor.process(query))) {
            double idf = idf(term);
            for (Map.Entry<Integer, Integer> posting : postings.getOrDefault(term, Map.of()).entrySet()) {
                int docId = posting.getKey();
                int tf = posting.getValue();
                double norm = avgdl == 0 ? 1 : 1 - b + b * docLengths[docId] / avgdl;
                scores[docId] += idf * tf * (k1 + 1) / (tf + k1 * norm);
            }
        }

        List<SearchResult> results = new ArrayList<>();
        for (int docId = 0; docId < scores.length; docId++) {
            if (scores[docId] > 0) {
                results.add(new SearchResult(docId, scores[docId]));
            }
        }
        results.sort(Comparator.comparingDouble(SearchResult::score).reversed()
                .thenComparingInt(SearchResult::docId));
        return results.subList(0, Math.min(k, results.size()));
    }
}
