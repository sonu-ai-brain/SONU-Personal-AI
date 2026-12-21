package com.sonu.assistant;

import org.junit.Test;
import static org.junit.Assert.*;

public class AssistantRequestRoutingTest {
    @Test public void ordinaryKnowledgeBaseQuestionsUseCloudRoute() {
        assertFalse(AssistantRequestRouting.isLocalOnlyIntent("আমার Knowledge Base থেকে উত্তর দাও"));
        assertFalse(AssistantRequestRouting.isLocalOnlyIntent("00-READ-ME-FIRST.txt ফাইলের বিষয়বস্তু বলো"));
        assertFalse(AssistantRequestRouting.isLocalOnlyIntent("Read my saved files"));
    }

    @Test public void explicitLocalOrOfflineQuestionsStayOnDevice() {
        assertTrue(AssistantRequestRouting.isLocalOnlyIntent("Local Knowledge থেকে উত্তর দাও"));
        assertTrue(AssistantRequestRouting.isLocalOnlyIntent("অফলাইনে উত্তর দাও"));
        assertTrue(AssistantRequestRouting.isLocalOnlyIntent("Use my local database"));
        assertTrue(AssistantRequestRouting.isLocalOnlyIntent("নিজের জ্ঞান থেকে বলো"));
    }

    @Test public void localKnowledgeIntentRecognizesNamedFilesAndLocalSources() {
        assertTrue(AssistantRequestRouting.isLocalKnowledgeOnlyIntent("00-READ-ME-FIRST.txt ফাইলের উত্তর দাও"));
        assertTrue(AssistantRequestRouting.isLocalKnowledgeOnlyIntent("আমার সংরক্ষিত জ্ঞান থেকে বলো"));
        assertTrue(AssistantRequestRouting.isLocalKnowledgeOnlyIntent("আমার সংরক্ষিত ফাইল থেকে উত্তর দাও"));
        assertTrue(AssistantRequestRouting.isLocalKnowledgeOnlyIntent("আমার বই থেকে বলো"));
        assertFalse(AssistantRequestRouting.isLocalKnowledgeOnlyIntent("আজকের আবহাওয়া কেমন?"));
    }

    @Test public void nullAndGeneralQuestionsDoNotForceLocalMode() {
        assertFalse(AssistantRequestRouting.isLocalOnlyIntent(null));
        assertFalse(AssistantRequestRouting.isLocalKnowledgeOnlyIntent(null));
        assertFalse(AssistantRequestRouting.isLocalOnlyIntent("সূর্য কোন দিক থেকে ওঠে?"));
    }
}
