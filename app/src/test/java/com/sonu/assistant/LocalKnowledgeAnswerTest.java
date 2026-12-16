package com.sonu.assistant;

import org.junit.Test;
import java.util.Arrays;
import java.util.List;
import static org.junit.Assert.*;

public class LocalKnowledgeAnswerTest {
    @Test public void extractsNamedFileAnswerWithoutFilenameNoise() {
        List<String> hits = Arrays.asList(
                "বই: 00-READ-ME-FIRST (00-READ-ME-FIRST.txt)\n" +
                "- আমার নাম কী? → রহিম\n" +
                "- আমার প্রিয় বিষয় কী? → বিজ্ঞান\n" +
                "- পানির রাসায়নিক সংকেত কী? → H2O");
        assertEquals("রহিম", LocalKnowledgeAnswer.answer(
                "00-READ-ME-FIRST.txt ফাইলে আমার নাম কী?", hits));
    }

    @Test public void extractsNaturalBengaliSentence() {
        List<String> hits = Arrays.asList(
                "বই: 01-sonu-test (01-sonu-test.txt)\nপরিচয়\nআমার নাম রহিম। আমি পশ্চিমবঙ্গের দুর্গাপুরে থাকি।");
        assertEquals("আমার নাম রহিম।",
                LocalKnowledgeAnswer.answer("আমার নাম কী?", hits));
    }

    @Test public void extractsMultipleDistinctFields() {
        List<String> hits = Arrays.asList(
                "বই: 00-READ-ME-FIRST (00-READ-ME-FIRST.txt)\n" +
                "- আমার নাম কী? → রহিম\n" +
                "- আমার প্রিয় বিষয় কী? → বিজ্ঞান");
        String answer = LocalKnowledgeAnswer.answer("আমার নাম কী এবং প্রিয় বিষয় কী?", hits);
        assertNotNull(answer);
        assertTrue(answer.contains("নাম: রহিম"));
        assertTrue(answer.contains("প্রিয় বিষয়: বিজ্ঞান"));
    }

    @Test public void refusesUnsupportedQuestion() {
        List<String> hits = Arrays.asList(
                "বই: test.txt\n- আমার নাম কী? → রহিম\n- আমার প্রিয় বিষয় কী? → বিজ্ঞান");
        assertNull(LocalKnowledgeAnswer.answer("আমার প্রিয় রং কী?", hits));
    }

    @Test public void refusesConflictingAnswers() {
        List<String> hits = Arrays.asList(
                "বই: a.txt\n- আমার নাম কী? → রহিম",
                "বই: b.txt\n- আমার নাম কী? → করিম");
        assertNull(LocalKnowledgeAnswer.answer("আমার নাম কী?", hits));
    }

    @Test public void refusesAmbiguousCapitalQuestion() {
        List<String> hits = Arrays.asList(
                "বই: facts.txt\n- ভারতের রাজধানী কী? → নয়াদিল্লি\n- পশ্চিমবঙ্গের রাজধানী কী? → কলকাতা");
        assertNull(LocalKnowledgeAnswer.answer("রাজধানী কী?", hits));
    }

    @Test public void extractsWaterFormula() {
        List<String> hits = Arrays.asList(
                "বই: 00-READ-ME-FIRST (00-READ-ME-FIRST.txt)\n- পানির রাসায়নিক সংকেত কী? → H2O");
        assertEquals("H2O", LocalKnowledgeAnswer.answer("পানির রাসায়নিক সংকেত কী?", hits));
    }

    @Test public void extractsWaterFormulaAcrossBengaliSynonyms() {
        List<String> hits = Arrays.asList(
                "বই: 00-READ-ME-FIRST (00-READ-ME-FIRST.txt)\\n- পানির রাসায়নিক সংকেত কী? → H2O");
        assertEquals("H2O", LocalKnowledgeAnswer.answer(
                "00-READ-ME-FIRST.txt ফাইলে জলের রাসায়নিক সংকেত কী?", hits));
    }

}
