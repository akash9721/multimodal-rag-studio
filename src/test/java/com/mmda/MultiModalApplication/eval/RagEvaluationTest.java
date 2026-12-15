package com.mmda.MultiModalApplication.eval;

import com.mmda.MultiModalApplication.config.RagProperties;
import com.mmda.MultiModalApplication.retrieval.Retriever;
import com.mmda.MultiModalApplication.service.ChatService;
import com.mmda.MultiModalApplication.service.DocumentService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * STEP 2 of the evaluation - the REAL test: it uses your embedding model, Pinecone and the chat model.
 *
 *   1. uploads return-policy.pdf into a temporary conversation
 *   2. for every question in EvalCases:  (a) runs retrieval only  -> retrieval HIT / MISS
 *                                        (b) runs the full chat   -> answer PASS / FAIL
 *   3. prints a summary and writes eval-results/report-<time>.md + a line in eval-results/history.csv
 *   4. deletes the temporary vectors
 *
 * It only runs when you add the VM option  -Drag.eval=true  (so a normal build never spends API calls).
 * Optional:  -Drag.chunk-size=250  -Drag.top-k=8  -Drag.eval.delayMs=3000
 */
@SpringBootTest
@EnabledIfSystemProperty(named = "rag.eval", matches = "true")
class RagEvaluationTest {

    private static final long DELAY_MS = Long.getLong("rag.eval.delayMs", 1500L);

    @Autowired DocumentService documentService;
    @Autowired Retriever retriever;
    @Autowired ChatService chatService;
    @Autowired ChatMemory chatMemory;
    @Autowired RagProperties props;

    @Value("${spring.ai.google.genai.chat.model:unknown}") String chatModel;
    @Value("${spring.ai.google.genai.embedding.text.model:unknown}") String embeddingModel;

    /** Outcome of one question. retrievalHit is null for questions that have no answer in the document. */
    private record Result(EvalCase c, Boolean retrievalHit, boolean answerOk, boolean falseRefusal,
                          List<String> sources, String answer, String error) {
    }

    @Test
    void evaluateReturnPolicy() throws Exception {
        String cid = "eval-" + System.currentTimeMillis();
        byte[] pdf = new ClassPathResource("eval/return-policy.pdf").getInputStream().readAllBytes();
        List<Result> results = new ArrayList<>();

        try {
            documentService.upload(cid, "return-policy.pdf", pdf);
            System.out.println("\nIndexed return-policy.pdf. Running " + EvalCases.ALL.size() + " questions ...\n");
            for (EvalCase c : EvalCases.ALL) {
                Result r = run(cid, c);
                results.add(r);
                System.out.println(line(r));
                Thread.sleep(DELAY_MS);   // be gentle with free-tier rate limits
            }
        } finally {
            try {
                documentService.clear(cid);   // remove the temporary vectors from Pinecone
            } finally {
                chatMemory.clear(cid);
            }
        }

        report(results);
        assertFalse(results.isEmpty());
    }

    // ------------------------------------------------------------------ one question

    private Result run(String cid, EvalCase c) {
        Boolean retrievalHit = null;
        List<String> sources = List.of();
        String error = null;

        // (a) retrieval only: did the search bring back the chunks that contain the facts?
        try {
            List<Document> chunks = withRetry("retrieval", () -> retriever.retrieve(cid, c.question()));
            sources = chunks.stream().map(this::sourceLabel).toList();
            if (!c.expectRefusal()) {
                String all = chunks.stream().map(Document::getText).collect(Collectors.joining(" "));
                retrievalHit = EvalText.containsAll(all, c.retrievalAll());
            }
        } catch (RuntimeException e) {
            error = "retrieval failed: " + rootMessage(e);
        }

        // (b) the full pipeline, exactly like the GUI: retrieve -> prompt -> model
        String answer = "";
        try {
            answer = withRetry("answer", () -> {
                chatMemory.clear(cid);   // every question starts without earlier chat history
                return chatService.chat(cid, c.question(), null, null, null);
            });
        } catch (RuntimeException e) {
            error = (error == null ? "" : error + " | ") + "answer failed: " + rootMessage(e);
        }

        boolean answerOk = error == null && isAnswerCorrect(c, answer);
        boolean falseRefusal = !c.expectRefusal() && EvalText.isRefusal(answer);
        return new Result(c, retrievalHit, answerOk, falseRefusal, sources, answer, error);
    }

    /** Free-tier APIs fail for a moment now and then (rate limit, "model overloaded"). Try up to 3 times. */
    private <T> T withRetry(String what, java.util.function.Supplier<T> call) {
        RuntimeException last = null;
        for (int attempt = 1; attempt <= 3; attempt++) {
            try {
                return call.get();
            } catch (RuntimeException e) {
                last = e;
                System.out.println("   " + what + " failed (attempt " + attempt + "/3): " + rootMessage(e));
                if (attempt < 3) {
                    try {
                        Thread.sleep(8000L * attempt);   // wait 8 s, then 16 s
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        }
        throw last;
    }

    /** The real reason is usually in the innermost cause (for example HTTP 429 Too Many Requests). */
    private static String rootMessage(Throwable t) {
        Throwable root = t;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String m = root.getMessage();
        return root.getClass().getSimpleName() + (m == null ? "" : ": " + m);
    }

    private boolean isAnswerCorrect(EvalCase c, String answer) {
        if (EvalText.containsAny(answer, c.forbidden())) {
            return false;                                        // the bot made something up
        }
        if (c.expectRefusal()) {
            return EvalText.isRefusal(answer) || EvalText.containsAny(answer, c.answerAny());
        }
        return EvalText.containsAll(answer, c.answerAll())
                && (c.answerAny().isEmpty() || EvalText.containsAny(answer, c.answerAny()));
    }

    private String sourceLabel(Document d) {
        Object file = d.getMetadata().get("source_file");
        Object index = d.getMetadata().get("chunk_index");
        return file + "#" + (index instanceof Number n ? String.valueOf(n.intValue()) : "?");
    }

    private String line(Result r) {
        String retrieval = r.retrievalHit() == null ? "n/a " : (r.retrievalHit() ? "HIT " : "MISS");
        return (r.answerOk() ? "PASS" : "FAIL") + "  retrieval=" + retrieval + "  " + r.c().id() + "  " + r.c().question()
                + (r.falseRefusal() ? "   [FALSE REFUSAL]" : "")
                + (r.error() != null ? "   [" + r.error() + "]" : "");
    }
    // ------------------------------------------------------------------ report

    private static String rate(long n, long d) {
        return d == 0 ? "n/a" : n + "/" + d + " = " + Math.round(100.0 * n / d) + "%";
    }

    private void report(List<Result> results) throws Exception {
        List<Result> answerable = results.stream().filter(r -> !r.c().expectRefusal()).toList();
        List<Result> unanswerable = results.stream().filter(r -> r.c().expectRefusal()).toList();
        List<Result> holdout = results.stream().filter(r -> r.c().holdout()).toList();
        List<Result> tuning = results.stream().filter(r -> !r.c().holdout()).toList();

        long hits = answerable.stream().filter(r -> Boolean.TRUE.equals(r.retrievalHit())).count();
        long correct = answerable.stream().filter(Result::answerOk).count();
        long falseRefusals = answerable.stream().filter(Result::falseRefusal).count();
        long refusedOk = unanswerable.stream().filter(Result::answerOk).count();
        long allCorrect = results.stream().filter(Result::answerOk).count();
        long errors = results.stream().filter(r -> r.error() != null).count();

        StringBuilder s = new StringBuilder();
        s.append("\n================ RAG EVALUATION: return-policy.pdf ================\n");
        s.append("chunk-size=").append(props.chunkSize()).append("  top-k=").append(props.topK())
                .append("  similarity-threshold=").append(props.similarityThreshold()).append('\n');
        s.append("chat model: ").append(chatModel).append("   embedding model: ").append(embeddingModel).append("\n\n");
        s.append("Retrieval hit rate (questions with an answer) : ").append(rate(hits, answerable.size())).append('\n');
        s.append("Answer correct     (questions with an answer) : ").append(rate(correct, answerable.size())).append('\n');
        s.append("False refusals     (said 'not found' wrongly) : ").append(rate(falseRefusals, answerable.size())).append('\n');
        s.append("Correct refusals   (not in the document)      : ").append(rate(refusedOk, unanswerable.size())).append('\n');
        s.append("OVERALL answer correctness                    : ").append(rate(allCorrect, results.size())).append('\n');
        s.append("Tuning set  correct: ").append(rate(tuning.stream().filter(Result::answerOk).count(), tuning.size()))
                .append("    Hold-out set correct: ")
                .append(rate(holdout.stream().filter(Result::answerOk).count(), holdout.size())).append('\n');
        if (errors > 0) {
            s.append("Questions that raised an error (API/rate limit?): ").append(errors).append('\n');
        }

        s.append("\nBy category (answer correct / retrieval hit):\n");
        Map<String, List<Result>> byCategory = new LinkedHashMap<>();
        results.forEach(r -> byCategory.computeIfAbsent(r.c().category(), k -> new ArrayList<>()).add(r));
        byCategory.forEach((cat, list) -> {
            long ok = list.stream().filter(Result::answerOk).count();
            long hit = list.stream().filter(r -> Boolean.TRUE.equals(r.retrievalHit())).count();
            long withRetrieval = list.stream().filter(r -> r.retrievalHit() != null).count();
            s.append(String.format("  %-12s answer %-14s retrieval %s%n", cat, rate(ok, list.size()), rate(hit, withRetrieval)));
        });

        System.out.println(s);

        // ---- file report with every answer, to study the failures
        String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
        StringBuilder md = new StringBuilder("# RAG evaluation ").append(stamp).append("\n\n```\n").append(s).append("```\n\n");
        for (Result r : results) {
            md.append("### ").append(r.c().id()).append(" - ").append(r.c().category()).append(" - ")
                    .append(r.answerOk() ? "PASS" : "FAIL").append("\n\n");
            md.append("**Question:** ").append(r.c().question()).append("\n\n");
            md.append("**Retrieval:** ").append(r.retrievalHit() == null ? "n/a" : (r.retrievalHit() ? "HIT" : "MISS"))
                    .append("   **Chunks returned:** ").append(r.sources()).append("\n\n");
            if (r.error() != null) {
                md.append("**Error:** ").append(r.error()).append("\n\n");
            }
            md.append("**Answer:**\n\n");
            for (String ln : r.answer().split("\n")) {
                md.append("> ").append(ln).append('\n');
            }
            md.append('\n');
        }
        Path dir = Path.of("eval-results");
        Files.createDirectories(dir);
        Path file = dir.resolve("report-" + stamp + ".md");
        Files.writeString(file, md.toString());

        // ---- one line per run, so you can compare experiments
        Path history = dir.resolve("history.csv");
        if (!Files.exists(history)) {
            Files.writeString(history, "time,chunkSize,topK,threshold,chatModel,embeddingModel,answerable,retrievalHits,"
                    + "answersCorrect,falseRefusals,unanswerable,correctRefusals,holdoutTotal,holdoutCorrect\n");
        }
        String row = String.join(",", stamp, String.valueOf(props.chunkSize()), String.valueOf(props.topK()),
                String.valueOf(props.similarityThreshold()), chatModel, embeddingModel,
                String.valueOf(answerable.size()), String.valueOf(hits), String.valueOf(correct),
                String.valueOf(falseRefusals), String.valueOf(unanswerable.size()), String.valueOf(refusedOk),
                String.valueOf(holdout.size()), String.valueOf(holdout.stream().filter(Result::answerOk).count())) + "\n";
        Files.writeString(history, row, StandardOpenOption.APPEND);

        System.out.println("Report written to " + file.toAbsolutePath());
        System.out.println("History line added to " + history.toAbsolutePath());
    }
}
