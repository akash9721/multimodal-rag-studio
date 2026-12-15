package com.mmda.MultiModalApplication.eval;

import java.util.List;
import java.util.Locale;

/** Text helpers for the evaluation: normalising and matching phrases. */
final class EvalText {

    /** If an answer contains one of these, the bot said "I could not find it". */
    private static final List<String> REFUSAL_MARKERS = List.of(
            "could not find", "couldn't find", "can't find", "cannot find", "unable to find", "not find",
            "not mention", "doesn't mention", "does not mention", "not specified", "doesn't specify",
            "does not specify", "not listed", "isn't listed", "is not listed", "doesn't list", "does not list",
            "no information", "not provided", "not covered", "isn't covered", "not included", "isn't included",
            "does not include", "doesn't include", "does not contain", "doesn't contain",
            "cannot answer", "can't answer", "unable to answer",
            "not in the document", "not in the uploaded", "not available in", "don't have", "do not have");

    private EvalText() {
    }

    /** Lower-case, one space between words, typographic dashes/quotes and markdown marks removed. */
    static String normalize(String s) {
        if (s == null) {
            return "";
        }
        return s.toLowerCase(Locale.ROOT)
                .replace('\u2010', '-').replace('\u2011', '-').replace('\u2013', '-').replace('\u2014', '-')
                .replace('\u2018', '\'').replace('\u2019', '\'')
                .replace("*", "").replace("`", "")
                .replaceAll("[\\s\\u00A0\\u2007\\u202F]+", " ")
                .trim();
    }

    /** True when EVERY phrase is inside the text (an empty list counts as true). */
    static boolean containsAll(String text, List<String> phrases) {
        String t = normalize(text);
        return phrases.stream().allMatch(p -> t.contains(normalize(p)));
    }

    /** True when AT LEAST ONE phrase is inside the text (an empty list counts as false). */
    static boolean containsAny(String text, List<String> phrases) {
        String t = normalize(text);
        return phrases.stream().anyMatch(p -> t.contains(normalize(p)));
    }

    static boolean isRefusal(String answer) {
        return containsAny(answer, REFUSAL_MARKERS);
    }
}
