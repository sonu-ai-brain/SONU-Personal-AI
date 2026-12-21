package com.sonu.assistant;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Conservative, extractive answers for strict Local Knowledge questions.
 * It returns only text that can be traced to a retrieved knowledge sentence
 * or an explicit question/answer row. Ambiguous or unsupported questions
 * return null so the caller can refuse instead of asking a small model to guess.
 */
final class LocalKnowledgeAnswer {
    private static final Pattern FILE_NAME = Pattern.compile(
            "(?i)[\\p{L}\\p{N}_-]+\\.(?:pdf|docx?|txt|md|html?)");
    private static final Pattern ARROW = Pattern.compile("(?:→|➜|->|=>|＝|=)");
    private static final Pattern SENTENCE_SPLIT = Pattern.compile("(?<=[।!?])\\s+|\\R+");

    private static final Set<String> STOP_WORDS;
    static {
        Set<String> words = new LinkedHashSet<>();
        Collections.addAll(words,
                "আমার", "আমাকে", "আমরা", "তোমার", "তুমি", "আপনার", "আপনি",
                "কী", "কি", "কেন", "কিভাবে", "কীভাবে", "হল", "হলো", "হয়", "হয়",
                "বল", "বলো", "বলুন", "জানাও", "জানান", "দাও", "দিন", "উত্তর",
                "প্রশ্ন", "করো", "করুন", "করে", "দিতে", "পারবে", "পারে", "এবং", "আর", "ও", "সাথে", "এর",
                "এই", "ওই", "সেই", "একটি", "একটা", "আমার", "থেকে", "মধ্যে",
                "ফাইল", "ফাইলে", "ফাইলের", "ফাইলটি", "নথি", "নথিতে", "নথির", "বই", "বইতে", "বইয়ের", "লোকাল",
                "বেস", "নলেজ", "জ্ঞান", "জ্ঞানভান্ডার", "জ্ঞানভাণ্ডার",
                "please", "what", "is", "are", "was", "were", "my", "your",
                "the", "a", "an", "from", "file", "document", "book", "tell",
                "me", "give", "show", "answer", "of", "in", "this", "that");
        STOP_WORDS = Collections.unmodifiableSet(words);
    }

    private LocalKnowledgeAnswer() { }

    static String answer(String question, List<String> hits) {
        if (question == null || hits == null || hits.isEmpty()) return null;

        Set<String> queryTokens = tokens(question, true);
        if (queryTokens.isEmpty()) return null;

        List<QaCandidate> qaCandidates = new ArrayList<>();
        LinkedHashMap<String, String> exactSentences = new LinkedHashMap<>();

        for (String hit : hits) {
            String content = contentOnly(hit);
            if (content.isEmpty()) continue;

            String[] lines = content.split("\\R");
            for (String rawLine : lines) {
                String line = rawLine.trim();
                if (line.isEmpty()) continue;
                Matcher matcher = ARROW.matcher(line);
                if (!matcher.find()) continue;

                String left = line.substring(0, matcher.start())
                        .replaceFirst("^[\\s\\-•*০-৯0-9.)]+", "").trim();
                String right = line.substring(matcher.end()).trim();
                if (left.isEmpty() || right.isEmpty()) continue;

                Set<String> leftTokens = tokens(left, false);
                Set<String> matched = intersection(queryTokens, leftTokens);
                if (!matched.isEmpty()) {
                    String label = left.replaceAll("^[\\s\\-•*০-৯0-9.)]+", "")
                            .replaceAll("[?؟:]+$", "").trim()
                            .replaceFirst("^আমার\\s+", "")
                            .replaceFirst("\\s+(কী|কি)$", "")
                            .trim();
                    String labelKey = normalize(label);
                    if (labelKey.isEmpty()) labelKey = normalize(left);
                    qaCandidates.add(new QaCandidate(labelKey, label, right, matched));
                }
            }

            // Remove complete Q/A rows before sentence extraction. Splitting first
            // can leave the question side ("আমার নাম কী?") behind as a false answer.
            String sentenceSource = content.replaceAll(
                    "(?m)^.*(?:→|➜|->|=>|＝|=).*$", " ");
            String[] sentences = SENTENCE_SPLIT.split(sentenceSource);
            for (String rawSentence : sentences) {
                String sentence = rawSentence.trim();
                if (sentence.isEmpty() || ARROW.matcher(sentence).find()
                        || sentence.endsWith("?") || sentence.endsWith("؟")) continue;
                Set<String> sentenceTokens = tokens(sentence, false);
                if (sentenceTokens.containsAll(queryTokens)) {
                    exactSentences.putIfAbsent(normalize(sentence), sentence);
                }
            }
        }

        String qaAnswer = chooseQaAnswer(queryTokens, qaCandidates);
        if (qaAnswer != null) return qaAnswer;

        if (exactSentences.size() == 1) return exactSentences.values().iterator().next();
        return null;
    }

    private static String chooseQaAnswer(Set<String> queryTokens, List<QaCandidate> candidates) {
        if (candidates.isEmpty()) return null;

        // Prefer rows that independently match the complete question. This avoids
        // confusing, for example, India's capital with West Bengal's capital.
        List<QaCandidate> fullMatches = new ArrayList<>();
        Set<String> fullMatchAnswers = new LinkedHashSet<>();
        for (QaCandidate candidate : candidates) {
            if (candidate.matched.containsAll(queryTokens)) {
                fullMatches.add(candidate);
                fullMatchAnswers.add(normalize(candidate.answer));
            }
        }
        // If independently matching rows disagree, never choose one arbitrarily.
        if (fullMatchAnswers.size() > 1) return null;

        // A single field label must never resolve to two different values,
        // even when retrieval returns chunks from multiple documents.
        Map<String, String> answersForEveryLabel = new LinkedHashMap<>();
        for (QaCandidate candidate : candidates) {
            String previous = answersForEveryLabel.putIfAbsent(candidate.labelKey, candidate.answer);
            if (previous != null && !normalize(previous).equals(normalize(candidate.answer))) return null;
        }

        Map<String, String> answersForEveryMatch = new LinkedHashMap<>();
        for (QaCandidate candidate : candidates) {
            String matchKey = joined(candidate.matched);
            String previous = answersForEveryMatch.putIfAbsent(matchKey, candidate.answer);
            if (previous != null && !normalize(previous).equals(normalize(candidate.answer))) return null;
        }

        List<QaCandidate> selected = new ArrayList<>();
        if (!fullMatches.isEmpty()) {
            Set<String> matchedLabels = new LinkedHashSet<>();
            for (QaCandidate candidate : fullMatches) matchedLabels.add(candidate.labelKey);
            if (matchedLabels.size() > 1) return null;
            selected.addAll(fullMatches);
        } else {
            Set<String> covered = new LinkedHashSet<>();
            for (QaCandidate candidate : candidates) {
                Set<String> adds = new LinkedHashSet<>(candidate.matched);
                adds.removeAll(covered);
                if (!adds.isEmpty()) {
                    selected.add(candidate);
                    covered.addAll(candidate.matched);
                }
            }
            if (!covered.containsAll(queryTokens)) return null;
        }

        Map<String, String> answersByLabel = new LinkedHashMap<>();
        Map<String, String> labelNames = new LinkedHashMap<>();
        Map<String, String> answersByMatch = new LinkedHashMap<>();
        for (QaCandidate candidate : selected) {
            String previous = answersByLabel.putIfAbsent(candidate.labelKey, candidate.answer);
            if (previous != null && !normalize(previous).equals(normalize(candidate.answer))) return null;

            String matchKey = joined(candidate.matched);
            String previousForMatch = answersByMatch.putIfAbsent(matchKey, candidate.answer);
            if (previousForMatch != null &&
                    !normalize(previousForMatch).equals(normalize(candidate.answer))) return null;

            labelNames.putIfAbsent(candidate.labelKey, candidate.label);
        }

        if (answersByLabel.isEmpty()) return null;
        if (answersByLabel.size() == 1) return answersByLabel.values().iterator().next();

        StringBuilder result = new StringBuilder();
        for (Map.Entry<String, String> entry : answersByLabel.entrySet()) {
            if (result.length() > 0) result.append("\n");
            String label = labelNames.get(entry.getKey());
            result.append(label == null || label.isEmpty() ? "উত্তর" : label)
                    .append(": ").append(entry.getValue());
        }
        return result.toString();
    }

    private static String contentOnly(String hit) {
        if (hit == null) return "";
        int newline = hit.indexOf('\n');
        return (newline >= 0 ? hit.substring(newline + 1) : hit).trim();
    }

    private static Set<String> tokens(String text, boolean removeStopWords) {
        String value = Normalizer.normalize(String.valueOf(text), Normalizer.Form.NFC)
                .toLowerCase(Locale.ROOT);
        value = FILE_NAME.matcher(value).replaceAll(" ");
        Set<String> result = new LinkedHashSet<>();
        for (String raw : value.split("[^\\p{L}\\p{M}\\p{N}]+")) {
            String token = canonicalToken(raw.trim());
            if (token.isEmpty()) continue;
            if (token.endsWith("টা") && token.length() > 3) token = token.substring(0, token.length() - 2);
            if (token.endsWith("টি") && token.length() > 3) token = token.substring(0, token.length() - 2);
            if (removeStopWords && STOP_WORDS.contains(token)) continue;
            result.add(token);
        }
        return result;
    }

    private static String canonicalToken(String token) {
        if ("প্রিয়".equals(token)) return "প্রিয়";
        if ("বিষয়".equals(token)) return "বিষয়";
        if ("রাসায়নিক".equals(token)) return "রাসায়নিক";
        // Bengali commonly uses both "জল" and "পানি" for water.
        // Normalize inflected forms so a question phrased with "জলের"
        // can match a stored row phrased with "পানির" (and vice versa).
        if ("জল".equals(token) || "জলের".equals(token) || "জলে".equals(token)
                || "পানি".equals(token) || "পানির".equals(token) || "পানিতে".equals(token)
                || "পানী".equals(token) || "পানীর".equals(token)) return "জল";
        return token;
    }

    private static Set<String> intersection(Set<String> left, Set<String> right) {
        Set<String> result = new LinkedHashSet<>(left);
        result.retainAll(right);
        return result;
    }

    private static String joined(Set<String> values) {
        List<String> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        StringBuilder result = new StringBuilder();
        for (String value : sorted) {
            if (result.length() > 0) result.append('|');
            result.append(value);
        }
        return result.toString();
    }

    private static String normalize(String value) {
        return Normalizer.normalize(String.valueOf(value), Normalizer.Form.NFC)
                .toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
    }

    private static final class QaCandidate {
        final String labelKey;
        final String label;
        final String answer;
        final Set<String> matched;

        QaCandidate(String labelKey, String label, String answer, Set<String> matched) {
            this.labelKey = labelKey;
            this.label = label;
            this.answer = answer;
            this.matched = new LinkedHashSet<>(matched);
        }
    }
}
