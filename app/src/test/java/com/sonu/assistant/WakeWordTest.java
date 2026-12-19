package com.sonu.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class WakeWordTest {
    @Test public void wakeAtStart() {
        assertEquals("আজকের আবহাওয়া কেমন", WakeWord.strip("সোনু আজকের আবহাওয়া কেমন"));
        assertEquals("", WakeWord.strip("সোনু"));
        assertEquals("what time is it", WakeWord.strip("Sonu, what time is it"));
    }

    @Test public void wakeAfterFillerOrAtEnd() {
        assertEquals("টর্চ জ্বালাও", WakeWord.strip("আচ্ছা সোনু টর্চ জ্বালাও"));
        assertEquals("টর্চ জ্বালাও", WakeWord.strip("টর্চ জ্বালাও সোনু"));
        assertEquals("ব্যাটারি কত", WakeWord.strip("hey sonu ব্যাটারি কত"));
    }

    @Test public void ordinarySentencesAreNotWake() {
        String a = "আমার বন্ধু সোনু ভালো ছেলে";
        assertEquals(a, WakeWord.strip(a));
        String b = "সোনুকে ফোন করো";
        assertEquals(b, WakeWord.strip(b));
        assertFalse(WakeWord.hasWake("আজকের খবর কী"));
        assertTrue(WakeWord.hasWake("সোনু শুনছ"));
    }
}
