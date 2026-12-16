package com.sonu.assistant;

import org.junit.Test;
import static org.junit.Assert.*;

public class LocalGeneralKnowledgeAnswerTest {
    @Test public void answersSunriseDirectionInBengali() {
        assertEquals("সূর্য সাধারণত পূর্ব দিক থেকে ওঠে।",
                LocalGeneralKnowledgeAnswer.answer("সূর্য কোন দিক থেকে ওঠে?"));
    }

    @Test public void answersAlternateSunriseWording() {
        assertEquals("সূর্য সাধারণত পূর্ব দিক থেকে ওঠে।",
                LocalGeneralKnowledgeAnswer.answer("সূর্যোদয় কোন দিকে হয়?"));
    }

    @Test public void answersSunsetDirectionInBengali() {
        assertEquals("সূর্য সাধারণত পশ্চিম দিকে অস্ত যায়।",
                LocalGeneralKnowledgeAnswer.answer("সূর্য কোন দিকে অস্ত যায়?"));
    }

    @Test public void answersAlternateSunsetWording() {
        assertEquals("সূর্য সাধারণত পশ্চিম দিকে অস্ত যায়।",
                LocalGeneralKnowledgeAnswer.answer("সূর্যাস্ত কোন দিকে হয়?"));
    }

    @Test public void unknownQuestionFallsThroughToLocalModel() {
        assertNull(LocalGeneralKnowledgeAnswer.answer("বাংলাদেশের রাজধানী কী?"));
    }
}
