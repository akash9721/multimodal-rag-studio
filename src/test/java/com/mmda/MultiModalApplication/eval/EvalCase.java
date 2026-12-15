package com.mmda.MultiModalApplication.eval;

import java.util.List;

/**
 * One test question.
 *
 * @param retrievalAll phrases that must ALL appear in the retrieved chunks (retrieval check)
 * @param answerAll    phrases that must ALL appear in the final answer
 * @param answerAny    at least ONE must appear in the answer (ignored when empty)
 * @param forbidden    phrases that must NOT appear in the answer (catches made-up facts)
 * @param expectRefusal true when the document does NOT contain the answer (the bot must say so)
 * @param holdout      true = kept aside; do not tune settings on these, check them only at the end
 */
record EvalCase(String id, String category, String question,
                List<String> retrievalAll, List<String> answerAll, List<String> answerAny,
                List<String> forbidden, boolean expectRefusal, boolean holdout) {

    /** A question whose answer IS in the document. */
    static EvalCase fact(String id, String category, String question,
                         List<String> retrievalAll, List<String> answerAll, List<String> answerAny) {
        return new EvalCase(id, category, question, retrievalAll, answerAll, answerAny, List.of(), false, false);
    }

    /** A question whose answer is NOT in the document. "acceptable" are extra phrases that also count as correct. */
    static EvalCase missing(String id, String question, List<String> acceptable, List<String> forbidden) {
        return new EvalCase(id, "NOT_IN_DOC", question, List.of(), List.of(), acceptable, forbidden, true, false);
    }

    EvalCase asHoldout() {
        return new EvalCase(id, category, question, retrievalAll, answerAll, answerAny, forbidden, expectRefusal, true);
    }
}
