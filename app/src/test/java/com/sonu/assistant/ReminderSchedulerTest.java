package com.sonu.assistant;

import org.junit.Test;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collections;
import static org.junit.Assert.*;

public class ReminderSchedulerTest {
    @Test public void parsesSupportedReminderDateFormats() throws Exception {
        Method parse = ReminderScheduler.class.getDeclaredMethod("parseDue", String.class);
        parse.setAccessible(true);
        long local = (Long) parse.invoke(null, "2026-12-18 08:30:00");
        long iso = (Long) parse.invoke(null, "2026-12-18T08:30:00+05:30");
        long utc = (Long) parse.invoke(null, "2026-12-18T03:00:00Z");
        assertTrue(local > 0);
        assertEquals(utc, iso);
        assertEquals(-1L, (long) parse.invoke(null, ""));
        assertEquals(-1L, (long) parse.invoke(null, "not-a-date"));
        assertEquals(-1L, (long) parse.invoke(null, "2026-12-18T08:30:00Zgarbage"));
        assertEquals(-1L, (long) parse.invoke(null, "2026-12-18 08:30:00 extra"));
    }

    @Test public void versionedAlarmKeyChangesWhenDueTimeChanges() {
        String first = ReminderScheduler.alarmKeyFor("task-1", 1797553200000L);
        String second = ReminderScheduler.alarmKeyFor("task-1", 1797556800000L);
        assertNotEquals(first, second);
        assertEquals("task-1", second.substring(0, second.indexOf('|')));
    }
}
