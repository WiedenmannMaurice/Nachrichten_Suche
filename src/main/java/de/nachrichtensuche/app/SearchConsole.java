package de.nachrichtensuche.app;

import de.nachrichtensuche.Article;
import de.nachrichtensuche.Config;
import de.nachrichtensuche.retrieval.SearchResult;

import java.util.List;
import java.util.Scanner;

public class SearchConsole {

    private static final String ROW = "%-60s | %-60s%n";

    public static void main(String[] args) throws Exception {
        System.out.println("Lade Daten und Modelle ...");
        SearchEngines engines = SearchEngines.build();
        List<Article> articles = engines.articles();
        System.out.println(articles.size() + " Artikel geladen.");

        Scanner scanner = new Scanner(System.in);
        while (true) {
            System.out.println();
            System.out.print("Suche (leer oder exit beendet): ");
            if (!scanner.hasNextLine()) {
                break;
            }
            String query = scanner.nextLine().strip();
            if (query.isEmpty() || query.equalsIgnoreCase("exit")) {
                break;
            }

            List<SearchResult> bm25 = engines.bm25().search(query, Config.TOP_K);
            List<SearchResult> e5 = engines.e5().search(query, Config.TOP_K);

            System.out.println();
            System.out.printf(ROW, "BM25", "E5");
            System.out.printf(ROW, "-".repeat(60), "-".repeat(60));
            for (int i = 0; i < Config.TOP_K; i++) {
                Article left = i < bm25.size() ? articles.get(bm25.get(i).docId()) : null;
                Article right = i < e5.size() ? articles.get(e5.get(i).docId()) : null;
                System.out.printf(ROW, headLine(i, bm25, left), headLine(i, e5, right));
                System.out.printf(ROW, bodyLine(left), bodyLine(right));
            }
            if (bm25.isEmpty()) {
                System.out.println("BM25: kein Anfrageterm kommt im Index vor.");
            }
        }
    }

    private static String headLine(int i, List<SearchResult> results, Article article) {
        if (article == null) {
            return "";
        }
        return String.format("%2d. %5.2f %-13s %s",
                i + 1, results.get(i).score(), article.label(), cut(article.firstSentence(), 36));
    }

    private static String bodyLine(Article article) {
        return article == null ? "" : "    " + cut(article.body(), 56);
    }

    private static String cut(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max - 3) + "...";
    }
}
