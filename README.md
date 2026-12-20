# Nachrichten_Suche

Maven-Projekt, Java 17. Suche über den ersten Satz der 10kGNAD-Artikel mit BM25 und E5.

Modell einmalig herunterladen:

```
mkdir models\multilingual-e5-small
curl.exe -L -o models\multilingual-e5-small\model.onnx https://huggingface.co/Xenova/multilingual-e5-small/resolve/main/onnx/model.onnx
curl.exe -L -o models\multilingual-e5-small\tokenizer.json https://huggingface.co/Xenova/multilingual-e5-small/resolve/main/tokenizer.json
```

```
mvn test
mvn compile exec:java
mvn compile exec:java -Dexec.mainClass=de.nachrichtensuche.evaluation.EvaluationMain
```

`exec:java` startet die Konsolensuche. Der erste Start berechnet die Embeddings und speichert sie in `cache/embeddings.bin`.
Die Evaluation erwartet `eval/queries.csv` mit den Spalten `id;query;ressort`.
