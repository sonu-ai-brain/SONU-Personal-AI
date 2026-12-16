package com.sonu.assistant;

import java.util.Locale;

/** Deterministic routing rules for keeping offline Knowledge Base requests local. */
public final class AssistantRequestRouting {
    private AssistantRequestRouting() { }

    public static boolean isLocalKnowledgeOnlyIntent(String question) {
        if (question == null) return false;
        String q = question.toLowerCase(Locale.ROOT);
        return q.matches("(?s).*(লোকাল\\s*(বেস|নলেজ|জ্ঞান)|local\\s*(knowledge|database|db)|knowledge\\s*base|জ্ঞানভান্ডার|জ্ঞানভাণ্ডার|আমার\\s*(শেখানো|পড়ানো|পড়ানো)|বই\\s*থেকে|ফাইল\\s*থেকে|সংরক্ষিত\\s*(জ্ঞান|তথ্য|ফাইল|নথি|বই)|আমার\\s*(সংরক্ষিত\\s*)?(ফাইল|নথি|বই)\\s*থেকে|\\b(?:my|saved)\\s+(?:saved\\s+)?(?:files|documents|books)\\b|\\b(?:read|search|open)\\s+my\\s+(?:saved\\s+)?(?:files|documents|books)\\b|শেখানো\\s*তথ্য).*")
                || q.matches("(?s).*[\\p{L}\\p{N}_-]+\\.(pdf|docx?|txt|md|html?|jpe?g|png).*");
    }

    /** Only explicit local/offline intent is forced to the on-device model. */
    public static boolean isLocalOnlyIntent(String question) {
        if (question == null) return false;
        String q = question.toLowerCase(Locale.ROOT);
        return q.matches("(?s).*(লোকাল\\s*(বেস|নলেজ|জ্ঞান)|local\\s*(knowledge|database|db)|অফলাইনে|offline|নিজের\\s*জ্ঞান|তোমার\\s*(নিজের\\s*)?(নলেজ|জ্ঞান)|তোমার\\s*জানা\\s*থেকে).*");
    }
}
