package com.sonu.assistant;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Small set of high-confidence, deterministic Bengali fact answers.
 * Unknown questions deliberately fall through to the local model.
 */
final class LocalGeneralKnowledgeAnswer {
    private LocalGeneralKnowledgeAnswer() { }

    static String answer(String question) {
        if (question == null) return null;
        String q = Normalizer.normalize(question, Normalizer.Form.NFC)
                .toLowerCase(Locale.ROOT);
        boolean asksCapital = q.contains("রাজধানী") || q.contains("capital");
        if (asksCapital && (q.contains("পশ্চিমবঙ্গ") || q.contains("west bengal"))) {
            return "পশ্চিমবঙ্গের রাজধানী কলকাতা।";
        }
        if (asksCapital && q.contains("কলকাতা")) {
            return "কলকাতা ভারতের পশ্চিমবঙ্গ রাজ্যের রাজধানী।";
        }

        boolean aboutSun = q.contains("সূর্য");
        if (!aboutSun) return null;

        // Check sunset explicitly before sunrise so the two intents cannot collide.
        boolean aboutSetting = q.contains("অস্ত") || q.contains("সূর্যাস্ত")
                || q.contains("ডোবে") || q.contains("ডুবে");
        if (aboutSetting) {
            return "সূর্য সাধারণত পশ্চিম দিকে অস্ত যায়।";
        }

        boolean aboutRising = q.contains("ওঠে") || q.contains("উঠে")
                || q.contains("উঠছে") || q.contains("উঠবে")
                || q.contains("সূর্যোদয়") || q.contains("সূর্যোদয়")
                || q.contains("উদয়") || q.contains("উদয়");
        if (aboutRising) {
            return "সূর্য সাধারণত পূর্ব দিক থেকে ওঠে।";
        }
        return null;
    }
}
