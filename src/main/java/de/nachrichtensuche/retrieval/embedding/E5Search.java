package de.nachrichtensuche.retrieval.embedding;

import ai.djl.huggingface.tokenizers.Encoding;
import ai.djl.huggingface.tokenizers.HuggingFaceTokenizer;
import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import de.nachrichtensuche.Config;
import de.nachrichtensuche.retrieval.SearchResult;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class E5Search {

    private final OrtEnvironment env;
    private final OrtSession session;
    private final HuggingFaceTokenizer tokenizer;
    private final float[][] docVectors;

    public E5Search(List<String> sentences) throws IOException, OrtException {
        Path modelDir = Config.MODEL_DIR;
        Path cacheFile = Config.EMBEDDING_CACHE;

        env = OrtEnvironment.getEnvironment();
        session = env.createSession(modelDir.resolve("model.onnx").toString(), new OrtSession.SessionOptions());
        tokenizer = HuggingFaceTokenizer.newInstance(modelDir.resolve("tokenizer.json"),
                Map.of("truncation", "true", "maxLength", "512"));

        if (Files.exists(cacheFile)) {
            docVectors = load(cacheFile);
            if (docVectors.length != sentences.size()) {
                throw new IllegalStateException("Cache passt nicht zu den Daten. " + cacheFile + " löschen und neu starten.");
            }
        } else {
            docVectors = embedAll(sentences);
            save(cacheFile, docVectors);
        }
    }

    public List<SearchResult> search(String query, int k) {
        float[] q = embed("query: " + query);
        List<SearchResult> results = new ArrayList<>(docVectors.length);
        for (int docId = 0; docId < docVectors.length; docId++) {
            results.add(new SearchResult(docId, dot(q, docVectors[docId])));
        }
        results.sort(Comparator.comparingDouble(SearchResult::score).reversed()
                .thenComparingInt(SearchResult::docId));
        return results.subList(0, Math.min(k, results.size()));
    }

    private float[][] embedAll(List<String> sentences) {
        System.out.println("Berechne " + sentences.size() + " Embeddings (einmalig, dauert einige Minuten) ...");
        float[][] vectors = new float[sentences.size()][];
        for (int i = 0; i < sentences.size(); i++) {
            vectors[i] = embed("passage: " + sentences.get(i));
            if ((i + 1) % 500 == 0) {
                System.out.println("  " + (i + 1) + " / " + sentences.size());
            }
        }
        return vectors;
    }

    public float[] embed(String text) {
        Encoding encoding = tokenizer.encode(text);
        long[] ids = encoding.getIds();
        long[] mask = encoding.getAttentionMask();

        Map<String, OnnxTensor> inputs = new HashMap<>();
        try {
            inputs.put("input_ids", OnnxTensor.createTensor(env, new long[][]{ids}));
            inputs.put("attention_mask", OnnxTensor.createTensor(env, new long[][]{mask}));
            if (session.getInputNames().contains("token_type_ids")) {
                inputs.put("token_type_ids", OnnxTensor.createTensor(env, new long[1][ids.length]));
            }
            try (OrtSession.Result result = session.run(inputs)) {
                float[][] tokenVectors = ((float[][][]) result.get(0).getValue())[0];
                return meanPoolAndNormalize(tokenVectors, mask);
            }
        } catch (OrtException e) {
            throw new IllegalStateException("ONNX-Inferenz fehlgeschlagen", e);
        } finally {
            inputs.values().forEach(OnnxTensor::close);
        }
    }

    private static float[] meanPoolAndNormalize(float[][] tokenVectors, long[] mask) {
        int dim = tokenVectors[0].length;
        float[] v = new float[dim];
        int count = 0;
        for (int t = 0; t < tokenVectors.length; t++) {
            if (mask[t] == 1) {
                count++;
                for (int d = 0; d < dim; d++) {
                    v[d] += tokenVectors[t][d];
                }
            }
        }
        double norm = 0;
        for (int d = 0; d < dim; d++) {
            v[d] /= count;
            norm += v[d] * v[d];
        }
        norm = Math.sqrt(norm);
        for (int d = 0; d < dim; d++) {
            v[d] /= norm;
        }
        return v;
    }

    private static double dot(float[] a, float[] b) {
        double sum = 0;
        for (int i = 0; i < a.length; i++) {
            sum += a[i] * b[i];
        }
        return sum;
    }

    private static void save(Path file, float[][] vectors) throws IOException {
        Files.createDirectories(file.toAbsolutePath().getParent());
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(file)))) {
            out.writeInt(vectors.length);
            out.writeInt(vectors[0].length);
            for (float[] v : vectors) {
                for (float x : v) {
                    out.writeFloat(x);
                }
            }
        }
    }

    private static float[][] load(Path file) throws IOException {
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
            int n = in.readInt();
            int dim = in.readInt();
            float[][] vectors = new float[n][dim];
            for (int i = 0; i < n; i++) {
                for (int d = 0; d < dim; d++) {
                    vectors[i][d] = in.readFloat();
                }
            }
            return vectors;
        }
    }
}
