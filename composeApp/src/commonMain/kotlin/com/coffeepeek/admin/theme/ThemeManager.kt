package com.coffeepeek.admin.theme

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import com.coffeepeek.room.model.Setting
import com.coffeepeek.room.repository.SettingRepository

enum class ThemeMode { SYSTEM, LIGHT, DARK }

object ThemeManager {
    private const val THEME_MODE_KEY = "theme_mode"

    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val initialMode = readCachedPlatformThemeMode()
    private val _themeMode = MutableStateFlow(initialMode ?: ThemeMode.SYSTEM)
    private val loaded = MutableStateFlow(initialMode != null)
    val ready = loaded.asStateFlow()
    /** One writer keeps the newest choice; quick taps can neither overtake each other nor pile up. */
    private val saves = Channel<ThemeMode>(Channel.CONFLATED)
    private var isInitialized = false

    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    fun initialize(repository: SettingRepository) {
        if (isInitialized) return
        isInitialized = true
        observeTheme(repository)
        scope.launch { saveChoices(repository) }
    }
    private fun observeTheme(repository: SettingRepository) {
        scope.launch {
            repository.readFlow(THEME_MODE_KEY).catch {
                if (it is CancellationException) throw it
                emit(null)
            }.collect { setting ->
                val mode = ThemeMode.entries.firstOrNull { it.name == setting?.value } ?: ThemeMode.SYSTEM
                _themeMode.value = mode
                applyPlatformNightMode(mode)
                loaded.value = true
            }
        }
    }

    fun setTheme(mode: ThemeMode) {
        _themeMode.value = mode
        applyPlatformNightMode(mode)
        if (isInitialized) saves.trySend(mode)
    }

    private suspend fun saveChoices(repository: SettingRepository) {
        for (mode in saves) try {
            repository.save(Setting(THEME_MODE_KEY, mode.name))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // The choice still applies until the app restarts.
        }
    }
}
