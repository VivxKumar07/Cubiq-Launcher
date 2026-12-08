package com.movtery.zalithlauncher.social

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CubiqFriendsModelTest {

    @Test
    fun `session round-trips through json`() {
        val session = CubiqSocialSession(
            userId = "uid-123",
            email = "steve@cubiq.app",
            username = "Steve",
            accessToken = "tok-abc",
            refreshToken = "ref-xyz"
        )
        val parsed = CubiqSocialSession.fromJson(session.toJson())
        assertNotNull(parsed)
        assertEquals("uid-123", parsed?.userId)
        assertEquals("Steve", parsed?.username)
        assertEquals("tok-abc", parsed?.accessToken)
    }

    @Test
    fun `blank json returns null session`() {
        assertNull(CubiqSocialSession.fromJson(""))
        assertNull(CubiqSocialSession.fromJson("invalid"))
    }
}
