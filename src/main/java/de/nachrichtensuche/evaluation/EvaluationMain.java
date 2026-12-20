package de.nachrichtensuche.evaluation;

import de.nachrichtensuche.Article;
import de.nachrichtensuche.app.SearchEngines;
import de.nachrichtensuche.retrieval.SearchResult;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class EvaluationMain {

    private static final Path QUERIES = Path.of("eval/queries.csv");
    private static final Path JUDGMENTS = Path.of("eval/judgments.csv");
    private static final int K = 10;
    private static final String[] APPROACHES = {"bm25", "e5"};

    private record Query(String id, String text, String ressort) {
    }

    public static void main(String[] args) throws Exception {
        if (!Files.exists(QUERIES)) {
            System.out.println(QUERIES + " fehlt. Format (mit Kopfzeile):");
            System.out.println("id;query;ressort");
            System.out.println("q01;Flüchtlinge an der Grenze;Inland");
            return;
        }
        List<Query> queries = readQueries();
        SearchEngines engines = SearchEngines.build();
        List<Article> articles = engines.articles();

        Map<String, Map<String, List<SearchResult>>> results = new HashMap<>();
        for (String approach : APPROACHES) {
            results.put(approach, new HashMap<>());
        }
        for (Query q : queries) {
            results.get("bm25").put(q.id(), engines.bm25().search(q.text(), K));
            results.get("e5").put(q.id(), engines.e5().search(q.text(), K));
            printTopK(q, results, articles);
        }

        Map<String, Double> manual = null;
        if (Files.exists(JUDGMENTS)) {
            manual = readJudgments();
        } else {
            writeJudgments(queries, results, articles);
            System.out.println();
            System.out.println(JUDGMENTS + " geschrieben. Spalte 'relevant' mit 1/0 füllen und erneut starten.");
        }

        printTable(queries, results, articles, manual);
    }

    private static void printTopK(Query q, Map<String, Map<String, List<SearchResult>>> results, List<Article> articles) {
        System.out.println();
        System.out.println("=== " + q.id() + ": " + q.text() + " (erwartet: " + q.ressort() + ")");
        for (String approach : APPROACHES) {
            System.out.println("  " + approach);
            List<SearchResult> top = results.get(approach).get(q.id());
            for (int i = 0; i < top.size(); i++) {
                Article a = articles.get(top.get(i).docId());
                System.out.printf("    %2d. %6.3f %-13s %s%n", i + 1, top.get(i).score(), a.label(), a.firstSentence());
            }
        }
    }

    private static double ressortPrecision(Query q, List<SearchResult> top, List<Article> articles) {
        long hits = top.stream().filter(r -> articles.get(r.docId()).label().equals(q.ressort())).count();
        return (double) hits / K;
    }

    private static List<Query> readQueries() throws IOException {
        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setDelimiter(';').setHeader().setSkipHeaderRecord(true).build();
        List<Query> queries = new ArrayList<>();
        try (Reader reader = Files.newBufferedReader(QUERIES, StandardCharsets.UTF_8);
             CSVParser parser = format.parse(reader)) {
            for (CSVRecord r : parser) {
                queries.add(new Query(r.get("id").strip(), r.get("query").strip(), r.get("ressort").strip()));
            }
        }
        return queries;
    }

    private static void writeJudgments(List<Query> queries, Map<String, Map<String, List<SearchResult>>> results,
                                       List<Article> articles) throws IOException {
        CSVFormat format = CSVFormat.DEFAULT.builder().setDelimiter(';')
                .setHeader("query_id", "approach", "rank", "doc_id", "ressort", "sentence", "relevant").build();
        Files.createDirectories(JUDGMENTS.toAbsolutePath().getParent());
        try (Writer writer = Files.newBufferedWriter(JUDGMENTS, StandardCharsets.UTF_8);
             CSVPrinter printer = new CSVPrinter(writer, format)) {
            for (Query q : queries) {
                for (String approach : APPROACHES) {
                    List<SearchResult> top = results.get(approach).get(q.id());
                    for (int i = 0; i < top.size(); i++) {
                        Article a = articles.get(top.get(i).docId());
                        printer.printRecord(q.id(), approach, i + 1, a.id(), a.label(), a.firstSentence(), "");
                    }
                }
            }
        }
    }

    private static Map<String, Double> readJudgments() throws IOException {
        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setDelimiter(';').setHeader().setSkipHeaderRecord(true).build();
        Map<String, Integer> relevant = new HashMap<>();
        int unjudged = 0;
        try (Reader reader = Files.newBufferedReader(JUDGMENTS, StandardCharsets.UTF_8);
             CSVParser parser = format.parse(reader)) {
            for (CSVRecord r : parser) {
                String key = r.get("query_id") + ";" + r.get("approach");
                String value = r.get("relevant").strip();
                relevant.merge(key, value.equals("1") ? 1 : 0, Integer::sum);
                if (value.isEmpty()) {
                    unjudged++;
                }
            }
        }
        if (unjudged > 0) {
            System.out.println();
            System.out.println("Hinweis: " + unjudged + " Treffer in " + JUDGMENTS + " sind noch unbewertet (zählen als 0).");
        }
        Map<String, Double> precision = new HashMap<>();
        relevant.forEach((key, hits) -> precision.put(key, (double) hits / K));
        return precision;
    }

    private static void printTable(List<Query> queries, Map<String, Map<String, List<SearchResult>>> results,
                                   List<Article> articles, Map<String, Double> manual) {
        String row = "%-40s %12s %12s %12s %12s%n";
        System.out.println();
        System.out.printf(row, "Anfrage", "Ressort BM25", "Ressort E5", "Manuell BM25", "Manuell E5");

        double[] sums = new double[4];
        for (Query q : queries) {
            double[] values = {
                    ressortPrecision(q, results.get("bm25").get(q.id()), articles),
                    ressortPrecision(q, results.get("e5").get(q.id()), articles),
                    manual == null ? Double.NaN : manual.getOrDefault(q.id() + ";bm25", Double.NaN),
                    manual == null ? Double.NaN : manual.getOrDefault(q.id() + ";e5", Double.NaN)};
            for (int i = 0; i < 4; i++) {
                sums[i] += values[i];
            }
            String label = q.id() + " " + q.text();
            System.out.printf(row, label.length() > 40 ? label.substring(0, 37) + "..." : label,
                    fmt(values[0]), fmt(values[1]), fmt(values[2]), fmt(values[3]));
        }
        int n = queries.size();
        System.out.printf(row, "Mittelwert", fmt(sums[0] / n), fmt(sums[1] / n), fmt(sums[2] / n), fmt(sums[3] / n));
    }

    private static String fmt(double value) {
        return Double.isNaN(value) ? "-" : String.format("%.2f", value);
    }
}
