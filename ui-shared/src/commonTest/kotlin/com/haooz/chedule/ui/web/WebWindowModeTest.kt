package com.haooz.chedule.ui.web

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WebWindowModeTest {
    @Test
    fun courseNavigationFollowsChaoxingAcrossSubdomains() {
        val mode = WebWindowMode.CHAOXING
        val entry = "https://nuc.fanya.chaoxing.com/portal"
        for (target in listOf(entry, "https://i.chaoxing.com/", "https://mooc2-ans.chaoxing.com/mooc2/work/list")) {
            assertTrue(mode.allowsAsyncOpen(target, entry))
        }
        for (target in listOf(null, "http://i.chaoxing.com/", "https://chaoxing.com.invalid/",
            "https://chaoxing.com@invalid.example/", "https://notchaoxing.com/", "https://i.chaoxing.com:8080/")) {
            assertFalse(mode.allowsAsyncOpen(target, entry))
        }
    }

    @Test
    fun campusAndImportDoNotInheritChaoxingSettings() {
        val entry = "https://xmh.nuc.edu.cn/"
        assertTrue(WebWindowMode.SCHOOL_PORTAL.allowsAsyncOpen(entry + "home", entry))
        assertFalse(WebWindowMode.SCHOOL_PORTAL.allowsAsyncOpen("https://i.chaoxing.com/", entry))
        assertFalse(WebWindowMode.CHAOXING.allowsAsyncOpen(entry, entry))
        assertFalse(WebWindowMode.DEFAULT.allowsAsyncOpen(entry, entry))
    }
}
