package io.pureg.launcher.feature.homebutton

import android.content.Context
import android.view.KeyEvent
import org.json.JSONArray
import org.json.JSONObject

/**
 * Ações disponíveis para o remapeador de teclas do comando (TV e boxes Android TV / Google TV).
 */
sealed class RemoteKeyAction(val rawValue: String) {
    data object Default : RemoteKeyAction("DEFAULT")
    data object OpenPureGHome : RemoteKeyAction("PUREG_HOME")
    data object OpenPureGApps : RemoteKeyAction("PUREG_APPS")
    data object OpenPureGSettings : RemoteKeyAction("PUREG_SETTINGS")
    data object OpenScreensaver : RemoteKeyAction("PUREG_SCREENSAVER")
    data object DisableButton : RemoteKeyAction("DISABLE")
    data class LaunchApp(val packageName: String) : RemoteKeyAction("APP:$packageName")

    companion object {
        fun fromRaw(raw: String?): RemoteKeyAction = when {
            raw.isNullOrBlank() || raw == "DEFAULT" -> Default
            raw == "PUREG_HOME" -> OpenPureGHome
            raw == "PUREG_APPS" -> OpenPureGApps
            raw == "PUREG_SETTINGS" -> OpenPureGSettings
            raw == "PUREG_SCREENSAVER" -> OpenScreensaver
            raw == "DISABLE" -> DisableButton
            raw.startsWith("APP:") && raw.length > 4 -> LaunchApp(raw.removePrefix("APP:"))
            else -> Default
        }
    }
}

/**
 * Mapeamento de uma tecla física do comando (identificada por keyCode ou fallback por scanCode).
 */
data class RemoteKeyMapping(
    val keyCode: Int,
    val scanCode: Int = 0,
    val label: String,
    val singleAction: RemoteKeyAction = RemoteKeyAction.Default,
    val doubleAction: RemoteKeyAction = RemoteKeyAction.Default,
    val longAction: RemoteKeyAction = RemoteKeyAction.Default,
) {
    val storageKey: String
        get() = RemoteRemapStore.storageKeyFor(keyCode, scanCode) ?: "invalid"

    val isValidKey: Boolean
        get() = RemoteRemapStore.storageKeyFor(keyCode, scanCode) != null

    val hasCustomAction: Boolean
        get() = singleAction != RemoteKeyAction.Default ||
            doubleAction != RemoteKeyAction.Default ||
            longAction != RemoteKeyAction.Default
}

/**
 * Armazenamento leve em SharedPreferences dedicado ao remapeador de teclas,
 * permitindo leitura síncrona de baixíssima latência dentro do onKeyEvent().
 */
object RemoteRemapStore {
    private const val PREFS_NAME = "pureg_remote_remap"
    private const val KEY_MAPPINGS_JSON = "mappings_json"

    private val PROTECTED_KEYCODES = setOf(
        KeyEvent.KEYCODE_POWER,
        KeyEvent.KEYCODE_SLEEP,
        KeyEvent.KEYCODE_WAKEUP,
        KeyEvent.KEYCODE_DPAD_UP,
        KeyEvent.KEYCODE_DPAD_DOWN,
        KeyEvent.KEYCODE_DPAD_LEFT,
        KeyEvent.KEYCODE_DPAD_RIGHT,
        KeyEvent.KEYCODE_DPAD_CENTER,
        KeyEvent.KEYCODE_ENTER,
        KeyEvent.KEYCODE_BACK,
        KeyEvent.KEYCODE_ESCAPE,
        KeyEvent.KEYCODE_VOLUME_UP,
        KeyEvent.KEYCODE_VOLUME_DOWN,
    )

    @Volatile
    private var cachedMappings: Map<String, RemoteKeyMapping>? = null

    fun isProtectedKeyCode(keyCode: Int): Boolean = keyCode in PROTECTED_KEYCODES

    /**
     * Chave canónica de armazenamento e lookup:
     * - `"kc_<keyCode>"` quando `keyCode != KEYCODE_UNKNOWN`
     * - `"sc_<scanCode>"` quando `keyCode == KEYCODE_UNKNOWN` e `scanCode > 0`
     * - `null` quando ambos são inválidos (`keyCode == 0 && scanCode <= 0`).
     */
    fun storageKeyFor(keyCode: Int, scanCode: Int): String? = when {
        keyCode != KeyEvent.KEYCODE_UNKNOWN -> "kc_$keyCode"
        scanCode > 0 -> "sc_$scanCode"
        else -> null
    }

    fun preload(context: Context) {
        getMap(context)
    }

    fun hasAnyMapping(context: Context): Boolean = getMap(context).isNotEmpty()

    fun loadAll(context: Context): List<RemoteKeyMapping> {
        return getMap(context).values.toList()
    }

    fun findMapping(context: Context, keyCode: Int, scanCode: Int): RemoteKeyMapping? {
        val map = getMap(context)
        return findInMap(map, keyCode, scanCode)
    }

    /** Consulta exclusivamente em memória (sem ler `SharedPreferences` na Main Thread). */
    fun findMappingFromCache(keyCode: Int, scanCode: Int): RemoteKeyMapping? {
        val map = cachedMappings ?: return null
        return findInMap(map, keyCode, scanCode)
    }

    fun findMappingByStorageKey(context: Context, storageKey: String): RemoteKeyMapping? {
        return getMap(context)[storageKey]
    }

    private fun findInMap(
        map: Map<String, RemoteKeyMapping>,
        keyCode: Int,
        scanCode: Int,
    ): RemoteKeyMapping? {
        val exactKey = storageKeyFor(keyCode, scanCode) ?: return null
        map[exactKey]?.let { return it }
        if (keyCode != KeyEvent.KEYCODE_UNKNOWN && scanCode > 0) {
            map["sc_$scanCode"]?.let { return it }
        }
        return null
    }

    @Synchronized
    fun saveMapping(context: Context, mapping: RemoteKeyMapping) {
        if (isProtectedKeyCode(mapping.keyCode)) return
        val key = storageKeyFor(mapping.keyCode, mapping.scanCode) ?: return
        val updated = getMap(context).toMutableMap()
        if (mapping.hasCustomAction) {
            updated[key] = mapping
        } else {
            updated.remove(key)
        }
        persist(context, updated)
    }

    @Synchronized
    fun removeMapping(context: Context, storageKey: String) {
        val updated = getMap(context).toMutableMap()
        if (updated.remove(storageKey) != null) {
            persist(context, updated)
        }
    }

    @Synchronized
    fun clearAll(context: Context) {
        persist(context, emptyMap())
    }

    @Synchronized
    private fun getMap(context: Context): Map<String, RemoteKeyMapping> {
        cachedMappings?.let { return it }
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_MAPPINGS_JSON, null)
        val parsed = parseJson(raw)
        cachedMappings = parsed
        return parsed
    }

    @Synchronized
    private fun persist(context: Context, map: Map<String, RemoteKeyMapping>) {
        cachedMappings = map
        val arr = JSONArray()
        map.values.forEach { m ->
            arr.put(
                JSONObject().apply {
                    put("keyCode", m.keyCode)
                    put("scanCode", m.scanCode)
                    put("label", m.label)
                    put("single", m.singleAction.rawValue)
                    put("double", m.doubleAction.rawValue)
                    put("long", m.longAction.rawValue)
                },
            )
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MAPPINGS_JSON, arr.toString())
            .apply()
    }

    private fun parseJson(raw: String?): Map<String, RemoteKeyMapping> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val arr = JSONArray(raw)
            buildMap {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val keyCode = obj.optInt("keyCode", KeyEvent.KEYCODE_UNKNOWN)
                    val scanCode = obj.optInt("scanCode", 0)
                    if (isProtectedKeyCode(keyCode)) continue
                    val key = storageKeyFor(keyCode, scanCode) ?: continue
                    val label = obj.optString("label", KeyEvent.keyCodeToString(keyCode))
                    val single = RemoteKeyAction.fromRaw(obj.optString("single"))
                    val doubleAct = RemoteKeyAction.fromRaw(obj.optString("double"))
                    val longAct = RemoteKeyAction.fromRaw(obj.optString("long"))
                    val mapping = RemoteKeyMapping(keyCode, scanCode, label, single, doubleAct, longAct)
                    if (mapping.hasCustomAction) {
                        put(key, mapping)
                    }
                }
            }
        }.getOrDefault(emptyMap())
    }
}
