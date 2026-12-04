package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.AppLanguage
import com.example.model.UserPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches Nakshatra Pocket Translator`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Nakshatra Pocket Translator", appName)
    }

    @Test
    fun `default preferences enable background mode and Telugu to English`() {
        val defaults = UserPreferences()
        assertEquals(AppLanguage.TELUGU, defaults.sourceLanguage)
        assertEquals(AppLanguage.ENGLISH, defaults.targetLanguage)
        assertTrue(defaults.backgroundModeEnabled)
        assertTrue(defaults.autoSpeakEnabled)
    }
}
