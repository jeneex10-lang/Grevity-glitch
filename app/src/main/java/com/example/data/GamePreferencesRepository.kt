package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "gravity_glitch_prefs")

data class PlayerStats(
  val bestScore: Int = 0,
  val totalRuns: Int = 0,
  val totalShards: Int = 0,
  val bestMultiplier: Int = 1,
  val selectedSkinId: String = "cyan_pulse",
  val soundEnabled: Boolean = true,
  val hapticsEnabled: Boolean = true,
)

class GamePreferencesRepository(private val context: Context) {

  private object Keys {
    val BEST_SCORE = intPreferencesKey("best_score")
    val TOTAL_RUNS = intPreferencesKey("total_runs")
    val TOTAL_SHARDS = intPreferencesKey("total_shards")
    val BEST_MULTIPLIER = intPreferencesKey("best_multiplier")
    val SELECTED_SKIN_ID = stringPreferencesKey("selected_skin_id")
    val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
    val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
  }

  val playerStats: Flow<PlayerStats> = context.dataStore.data.map { prefs ->
    PlayerStats(
      bestScore = prefs[Keys.BEST_SCORE] ?: 0,
      totalRuns = prefs[Keys.TOTAL_RUNS] ?: 0,
      totalShards = prefs[Keys.TOTAL_SHARDS] ?: 0,
      bestMultiplier = prefs[Keys.BEST_MULTIPLIER] ?: 1,
      selectedSkinId = prefs[Keys.SELECTED_SKIN_ID] ?: "cyan_pulse",
      soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
      hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
    )
  }

  suspend fun recordRunResult(score: Int, shardsCollected: Int, maxMultiplier: Int) {
    context.dataStore.edit { prefs ->
      val prevBest = prefs[Keys.BEST_SCORE] ?: 0
      if (score > prevBest) {
        prefs[Keys.BEST_SCORE] = score
      }
      prefs[Keys.TOTAL_RUNS] = (prefs[Keys.TOTAL_RUNS] ?: 0) + 1
      prefs[Keys.TOTAL_SHARDS] = (prefs[Keys.TOTAL_SHARDS] ?: 0) + shardsCollected
      val prevMult = prefs[Keys.BEST_MULTIPLIER] ?: 1
      if (maxMultiplier > prevMult) {
        prefs[Keys.BEST_MULTIPLIER] = maxMultiplier
      }
    }
  }

  suspend fun selectSkin(skinId: String) {
    context.dataStore.edit { prefs ->
      prefs[Keys.SELECTED_SKIN_ID] = skinId
    }
  }

  suspend fun setSoundEnabled(enabled: Boolean) {
    context.dataStore.edit { prefs ->
      prefs[Keys.SOUND_ENABLED] = enabled
    }
  }

  suspend fun setHapticsEnabled(enabled: Boolean) {
    context.dataStore.edit { prefs ->
      prefs[Keys.HAPTICS_ENABLED] = enabled
    }
  }
}
