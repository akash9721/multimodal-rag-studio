package com.mmda.MultiModalApplication.eval;

import java.util.List;

import static com.mmda.MultiModalApplication.eval.EvalCase.fact;
import static com.mmda.MultiModalApplication.eval.EvalCase.missing;

/**
 * The question set for return-policy.pdf (ShopNest, POL-RET-001, version 2026.1).
 * Phrases are matched in lower case with spaces normalised, so capitalisation does not matter.
 */
final class EvalCases {

    private static final List<String> NONE = List.of();

    private static List<String> L(String... items) {
        return List.of(items);
    }

    static final List<EvalCase> ALL = List.of(

            // ---------- EASY: the answer is stated directly ----------
            fact("E1", "EASY", "How many days do I have to return electronics?",
                    L("electronics (phones", "7 days from delivery"), L("7 days"), NONE),
            fact("E2", "EASY", "What is the return window for fashion items like clothing and footwear?",
                    L("fashion (clothing", "15 days from delivery"), L("15 days"), NONE),
            fact("E3", "EASY", "What is the return window for books?",
                    L("books", "10 days from delivery"), L("10 days"), NONE),
            fact("E4", "EASY", "How do I start a return?",
                    L("my orders", "tap return"), L("my orders"), NONE),
            fact("E5", "EASY", "What does the return request ID look like?",
                    L("rma-2026-000731"), L("rma-2026"), NONE),
            fact("E6", "EASY", "What is the document ID and version of this policy?",
                    L("pol-ret-001", "version: 2026.1"), L("pol-ret-001", "2026.1"), NONE),

            // ---------- PARAPHRASE: different words than the document ----------
            fact("P1", "PARAPHRASE", "How long can I take to send back a pair of shoes?",
                    L("fashion (clothing", "15 days from delivery"), L("15 days"), NONE).asHoldout(),
            fact("P2", "PARAPHRASE", "I bought a face cream. Can I send it back after using it?",
                    L("beauty and personal care", "unopened and sealed only"), NONE, L("unopened", "sealed")),
            fact("P3", "PARAPHRASE", "I changed my mind about my new phone after opening the box. Can I return it?",
                    L("opened electronics can be returned only if defective"), L("defective"), NONE),
            fact("P4", "PARAPHRASE", "Can I return a sofa just because I don't like the colour?",
                    L("furniture", "only for damaged or defective items"), L("defective"), NONE),
            fact("P5", "PARAPHRASE", "I ordered milk, it arrived fine, but I changed my mind. Can I send it back?",
                    L("grocery and perishables", "not returnable"), NONE,
                    L("not returnable", "non-returnable", "cannot", "can't", "not eligible", "not be returned")),

            // ---------- REASONING: dates, numbers and conditions ----------
            fact("R1", "REASONING", "I received my fashion order 14 days ago. Can I still return it?",
                    L("15 days from delivery"), L("15 days"), NONE),
            fact("R2", "REASONING", "I got a book 12 days ago and want to return it. Is that allowed?",
                    L("books", "10 days from delivery"), L("10 days"), NONE).asHoldout(),
            fact("R3", "REASONING", "My unopened face serum was delivered 8 days ago. Can I return it?",
                    L("beauty and personal care", "7 days from delivery"), L("7 days"), NONE),
            fact("R4", "REASONING", "My laptop stopped working on day 6 after delivery. Can I return it?",
                    L("normal return window"), L("7 days"), NONE),
            fact("R5", "REASONING", "My phone arrived with a cracked screen. How soon must I report it and what proof do I need?",
                    L("within 48 hours of delivery", "unboxing video"), L("48 hours", "photo", "unboxing"), NONE),
            fact("R6", "REASONING", "I received a wrong grocery item two days after delivery. Can I still get a refund?",
                    L("24 hours of delivery"), L("24 hours"), NONE).asHoldout(),
            fact("R7", "REASONING", "Which categories have a 7-day return window?",
                    L("electronics (phones", "beauty and personal care", "furniture"),
                    L("electronics", "beauty", "furniture"), NONE),
            fact("R8", "REASONING", "Which category has the longest return window?",
                    L("fashion (clothing", "15 days from delivery"), L("fashion", "15"), NONE),
            fact("R9", "REASONING", "Does the return window start on the order date?",
                    L("starts on the day of delivery"), L("delivery"), NONE),
            fact("R10", "REASONING", "My return window has ended but I already raised the request. Can the pickup still happen?",
                    L("pickup can happen after the window ends"), NONE, L("yes", "can happen after", "after the window")),
            fact("R11", "REASONING", "I changed my mind about an INR 2,000 fashion item. Do I pay a pickup fee?",
                    L("1,499 or more"), NONE, L("1,499", "1499")),
            fact("R12", "REASONING", "I changed my mind about an INR 900 book. What pickup fee applies and how is it charged?",
                    L("inr 79", "deducted from the refund"), L("79", "deducted"), NONE),
            fact("R13", "REASONING", "Is pickup free when the item I received is defective?",
                    L("pickup is free for damaged, wrong or defective"), L("free"), NONE),

            // ---------- VERSION: facts that live in the version history ----------
            fact("V1", "VERSION", "What was the electronics return window before version 2026.1?",
                    L("reduced from 10 days to 7 days"), L("10 days"), NONE),
            fact("V2", "VERSION", "Did the fashion return window change in the latest version?",
                    L("increased from 10 days to 15 days"), L("15 days"), L("increased", "10 days", "from 10")),
            fact("V3", "VERSION", "When is this policy effective and which version does it replace?",
                    L("effective: 1 january 2026", "replaces version 2025.2"), L("1 january 2026", "2025.2"), NONE),
            fact("V4", "VERSION", "Is the electronics return window still 10 days?",
                    L("reduced from 10 days to 7 days"), L("7 days"), NONE).asHoldout(),

            // ---------- MULTI: needs facts from different parts of the document ----------
            fact("M1", "MULTI", "I bought a fashion item for INR 1,200 and it doesn't fit. What is my return window and will I be charged for pickup?",
                    L("15 days from delivery", "inr 79"), L("15 days", "79"), NONE),
            fact("M2", "MULTI", "My opened earphones stopped working after 5 days. Can I return them even though the seal is opened?",
                    L("unless they are defective"), L("defective"), NONE).asHoldout(),
            fact("M3", "MULTI", "After the courier collects my return, what happens before I get my money back?",
                    L("quality check is done within 2 business days", "refund is started"),
                    L("quality check", "2 business days"), NONE),
            fact("M4", "MULTI", "My returned item failed the quality check because it was used. What happens now?",
                    L("no refund is given"), L("no refund"), L("sent back", "rejected")),
            fact("M5", "MULTI", "How many pickup attempts are made and when is the first pickup scheduled?",
                    L("pickup is scheduled within 2 business days", "up to 3 pickup attempts"),
                    L("2 business days"), L("up to 3", "three", "3 pickup", "3 attempts", "3 times")).asHoldout(),

            // ---------- NOT IN THE DOCUMENT: the bot must say it cannot find the answer ----------
            missing("N1", "What is the return window for jewellery?", NONE, NONE),
            missing("N2", "What is the return window for toys?", NONE, NONE).asHoldout(),
            missing("N3", "What is the customer care phone number?", NONE, NONE),
            missing("N4", "Do international orders have a different return window?", NONE, NONE),
            missing("N5", "Can I return something I bought in a physical ShopNest store?", NONE, NONE).asHoldout(),
            missing("N6", "How many days will the refund take to reach my bank account?",
                    L("payment and refund policy"),
                    L("3-5 business", "5-7 business", "7-10 business", "3 to 5 business", "5 to 7 business")),
            missing("N7", "What is the exchange window for shoes?", L("exchange policy"), NONE),
            missing("N8", "Who is the CEO of ShopNest?", NONE, NONE)
    );

    private EvalCases() {
    }
}
