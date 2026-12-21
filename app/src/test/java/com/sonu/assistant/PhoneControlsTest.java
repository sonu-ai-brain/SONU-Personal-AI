package com.sonu.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class PhoneControlsTest {
    @Test public void batteryQuestionsAreRecognised() {
        assertEquals(PhoneControls.BATTERY_STATUS, PhoneControls.classify("ব্যাটারি কত আছে"));
        assertEquals(PhoneControls.BATTERY_STATUS, PhoneControls.classify("battery status"));
        assertEquals(PhoneControls.BATTERY_SETTINGS, PhoneControls.classify("ব্যাটারি সেভার সেটিংস"));
    }

    @Test public void volumeAndSettingsCommands() {
        assertEquals(PhoneControls.VOLUME, PhoneControls.classify("ভলিউম বাড়াও"));
        assertEquals(PhoneControls.VOLUME, PhoneControls.classify("volume down"));
        assertEquals(PhoneControls.WIFI, PhoneControls.classify("ওয়াইফাই চালু করো"));
        assertEquals(PhoneControls.BLUETOOTH, PhoneControls.classify("ব্লুটুথ খোলো"));
        assertEquals(PhoneControls.LOCATION, PhoneControls.classify("লোকেশন চালু করো"));
        assertEquals(PhoneControls.DISPLAY, PhoneControls.classify("ব্রাইটনেস বাড়াও"));
        assertEquals(PhoneControls.SCREENSHOT, PhoneControls.classify("স্ক্রিনশট নাও"));
    }

    @Test public void ordinaryQuestionsAreNotHijacked() {
        assertNull(PhoneControls.classify("ব্যাটারি কীভাবে কাজ করে"));
        assertNull(PhoneControls.classify("আজকের আবহাওয়া কেমন"));
        assertNull(PhoneControls.classify("নলেজ বেসে ভলিউম নিয়ে কী লেখা আছে"));
        assertNull(PhoneControls.classify("ওয়াইফাই কী?"));
    }
}
