package de.nachrichtensuche;

import java.nio.file.Path;

public final class Config {

    public static final Path DATA = Path.of("articles.csv");
    public static final Path MODEL_DIR = Path.of("models/multilingual-e5-small");
    public static final Path EMBEDDING_CACHE = Path.of("cache/embeddings.bin");

    public static final double K1 = 1.2;
    public static final double B = 0.75;
    public static final boolean STEMMING = true;

    public static final int TOP_K = 10;

    private Config() {
    }
}
