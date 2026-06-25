package com.moviebox.app.utils

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PreferencesManagerTest {

    private lateinit var preferencesManager: PreferencesManager

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        // Clear prefs before each test
        context.getSharedPreferences("moviebox_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
        preferencesManager = PreferencesManager(context)
    }

    @Test
    fun `default theme is SYSTEM`() {
        assertEquals(ThemeMode.SYSTEM, preferencesManager.themeMode.value)
    }

    @Test
    fun `default frenchFilesOnly is true`() {
        assertTrue(preferencesManager.frenchFilesOnly.value)
    }

    @Test
    fun `default frenchContentOnly is true`() {
        assertTrue(preferencesManager.frenchContentOnly.value)
    }

    @Test
    fun `set theme to DARK updates flow`() {
        preferencesManager.setThemeMode(ThemeMode.DARK)
        assertEquals(ThemeMode.DARK, preferencesManager.themeMode.value)
    }

    @Test
    fun `set theme to LIGHT updates flow`() {
        preferencesManager.setThemeMode(ThemeMode.LIGHT)
        assertEquals(ThemeMode.LIGHT, preferencesManager.themeMode.value)
    }

    @Test
    fun `set theme back to SYSTEM updates flow`() {
        preferencesManager.setThemeMode(ThemeMode.DARK)
        preferencesManager.setThemeMode(ThemeMode.SYSTEM)
        assertEquals(ThemeMode.SYSTEM, preferencesManager.themeMode.value)
    }

    @Test
    fun `toggle frenchFilesOnly on and off`() {
        assertTrue(preferencesManager.frenchFilesOnly.value)

        preferencesManager.setFrenchFilesOnly(false)
        assertFalse(preferencesManager.frenchFilesOnly.value)

        preferencesManager.setFrenchFilesOnly(true)
        assertTrue(preferencesManager.frenchFilesOnly.value)
    }

    @Test
    fun `toggle frenchContentOnly on and off`() {
        assertTrue(preferencesManager.frenchContentOnly.value)

        preferencesManager.setFrenchContentOnly(false)
        assertFalse(preferencesManager.frenchContentOnly.value)

        preferencesManager.setFrenchContentOnly(true)
        assertTrue(preferencesManager.frenchContentOnly.value)
    }

    @Test
    fun `preferences persist across instances`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        preferencesManager.setThemeMode(ThemeMode.DARK)
        preferencesManager.setFrenchFilesOnly(false)
        preferencesManager.setFrenchContentOnly(false)

        // Create a new instance (simulates app restart)
        val newPrefs = PreferencesManager(context)

        assertEquals(ThemeMode.DARK, newPrefs.themeMode.value)
        assertFalse(newPrefs.frenchFilesOnly.value)
        assertFalse(newPrefs.frenchContentOnly.value)
    }

    @Test
    fun `ThemeMode fromName returns correct values`() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromName("SYSTEM"))
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromName("LIGHT"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromName("DARK"))
    }

    @Test
    fun `ThemeMode fromName falls back to SYSTEM for unknown`() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromName("invalid"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromName(""))
    }

    @Test
    fun `ThemeMode labels are correct`() {
        assertEquals("Système", ThemeMode.SYSTEM.label)
        assertEquals("Clair", ThemeMode.LIGHT.label)
        assertEquals("Sombre", ThemeMode.DARK.label)
    }
}
