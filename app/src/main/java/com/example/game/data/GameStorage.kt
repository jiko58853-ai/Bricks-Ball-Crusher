package com.example.game.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.game.model.GameSettings
import com.example.game.model.PlayerProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.gameDataStore by preferencesDataStore(name = "prism_breaker_store")

class GameStorage(private val context: Context) {
  private val progressKey = stringPreferencesKey("player_progress_json")

  val progressFlow: Flow<PlayerProgress> =
    context.gameDataStore.data.map { prefs ->
      val raw = prefs[progressKey]
      if (raw.isNullOrBlank()) PlayerProgress() else decode(raw)
    }

  suspend fun saveProgress(progress: PlayerProgress) {
    val encoded = encode(progress)
    context.gameDataStore.edit { prefs -> prefs[progressKey] = encoded }
  }

  suspend fun resetProgress(keepSettings: GameSettings) {
    saveProgress(PlayerProgress(settings = keepSettings))
  }

  private fun encode(p: PlayerProgress): String {
    val root = JSONObject()
    root.put("highestUnlockedLevel", p.highestUnlockedLevel)
    root.put("highScoreClassic", p.highScoreClassic)
    root.put("highScoreEndless", p.highScoreEndless)
    root.put("bestEndlessWave", p.bestEndlessWave)
    root.put("highScoreChallenge", p.highScoreChallenge)
    root.put("highScoreRescue", p.highScoreRescue)

    val starsObj = JSONObject()
    p.levelStars.forEach { (lvl, stars) -> starsObj.put(lvl.toString(), stars) }
    root.put("levelStars", starsObj)

    root.put("clearedChallengeLevels", JSONArray(p.clearedChallengeLevels.toList()))
    root.put("clearedRescueLevels", JSONArray(p.clearedRescueLevels.toList()))

    val s = JSONObject()
    s.put("sfxEnabled", p.settings.sfxEnabled)
    s.put("musicEnabled", p.settings.musicEnabled)
    s.put("hapticsEnabled", p.settings.hapticsEnabled)
    s.put("extendedAimGuide", p.settings.extendedAimGuide)
    root.put("settings", s)
    return root.toString()
  }

  private fun decode(raw: String): PlayerProgress {
    return try {
      val root = JSONObject(raw)
      val starsMap = mutableMapOf<Int, Int>()
      root.optJSONObject("levelStars")?.let { obj ->
        obj.keys().forEach { key ->
          key.toIntOrNull()?.let { lvl -> starsMap[lvl] = obj.optInt(key, 0) }
        }
      }
      val challengeSet = mutableSetOf<Int>()
      root.optJSONArray("clearedChallengeLevels")?.let { arr ->
        for (i in 0 until arr.length()) challengeSet.add(arr.optInt(i))
      }
      val rescueSet = mutableSetOf<Int>()
      root.optJSONArray("clearedRescueLevels")?.let { arr ->
        for (i in 0 until arr.length()) rescueSet.add(arr.optInt(i))
      }
      val sObj = root.optJSONObject("settings")
      val settings =
        GameSettings(
          sfxEnabled = sObj?.optBoolean("sfxEnabled", true) ?: true,
          musicEnabled = sObj?.optBoolean("musicEnabled", true) ?: true,
          hapticsEnabled = sObj?.optBoolean("hapticsEnabled", true) ?: true,
          extendedAimGuide = sObj?.optBoolean("extendedAimGuide", true) ?: true,
        )
      PlayerProgress(
        highestUnlockedLevel = root.optInt("highestUnlockedLevel", 1).coerceAtLeast(1),
        levelStars = starsMap,
        highScoreClassic = root.optInt("highScoreClassic", 0),
        highScoreEndless = root.optInt("highScoreEndless", 0),
        bestEndlessWave = root.optInt("bestEndlessWave", 1),
        highScoreChallenge = root.optInt("highScoreChallenge", 0),
        clearedChallengeLevels = challengeSet,
        highScoreRescue = root.optInt("highScoreRescue", 0),
        clearedRescueLevels = rescueSet,
        settings = settings,
      )
    } catch (_: Throwable) {
      PlayerProgress()
    }
  }
}
