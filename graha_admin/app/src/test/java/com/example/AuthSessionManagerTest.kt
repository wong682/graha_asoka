package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.auth.AppMode
import com.example.core.auth.AuthSessionManager
import com.example.core.auth.AuthenticatedUser
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuthSessionManagerTest {

    @Test
    fun mockSessionLifecycle_remembersOnlyEmail_updatesEmail_clearsOnSignOutAndForget() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = AuthSessionManager(context)

        // 1. Cold start always requires sign-in.
        val initial = manager.sessionFlow.first()
        assertFalse(initial.isSignedIn)
        assertNull(manager.inMemoryAccessToken)

        // 2. Save authenticated mock session with rememberEmail = true.
        val mockUser = AuthenticatedUser(
            email = "handsomeguy082@gmail.com",
            displayName = "Admin Graha Asoka (Dev)",
            appMode = AppMode.LOCAL_PREVIEW,
            accessToken = "should-never-be-kept-for-mock",
            isMockSession = true
        )
        manager.saveAuthenticatedSession(user = mockUser, rememberEmail = true)

        val signedIn = manager.sessionFlow.first()
        assertTrue(signedIn.isSignedIn)
        assertTrue(signedIn.isMockSession)
        assertEquals(AppMode.LOCAL_PREVIEW, signedIn.appMode)
        assertEquals("handsomeguy082@gmail.com", signedIn.adminEmail)
        assertEquals("handsomeguy082@gmail.com", signedIn.rememberedEmail)
        assertNull("Mock sessions must never store an API access token", manager.inMemoryAccessToken)

        // 3. Updating current email syncs both in-memory adminEmail and rememberedEmail.
        manager.updateCurrentEmail("admin.baru@grahaasoka.id")
        val afterEmailUpdate = manager.sessionFlow.first()
        assertTrue(afterEmailUpdate.isSignedIn)
        assertEquals("admin.baru@grahaasoka.id", afterEmailUpdate.adminEmail)
        assertEquals("admin.baru@grahaasoka.id", afterEmailUpdate.rememberedEmail)

        // 4. Sign out clears in-memory session while keeping non-secret rememberedEmail.
        manager.signOut()
        val afterSignOut = manager.sessionFlow.first()
        assertFalse(afterSignOut.isSignedIn)
        assertFalse(afterSignOut.isMockSession)
        assertEquals("", afterSignOut.adminEmail)
        assertNull(manager.inMemoryAccessToken)
        assertEquals("admin.baru@grahaasoka.id", afterSignOut.rememberedEmail)

        // 5. Signing in with rememberEmail = false clears remembered email.
        manager.saveAuthenticatedSession(user = mockUser, rememberEmail = false)
        assertEquals("", manager.sessionFlow.first().rememberedEmail)

        // 6. Explicitly forgetting account also clears rememberedEmail.
        manager.saveAuthenticatedSession(user = mockUser, rememberEmail = true)
        assertEquals("handsomeguy082@gmail.com", manager.sessionFlow.first().rememberedEmail)
        manager.forgetRememberedEmail()
        assertEquals("", manager.sessionFlow.first().rememberedEmail)
        manager.signOut()
    }
}
