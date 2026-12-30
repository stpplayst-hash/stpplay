package com.stpplay.android.data

import android.content.Context
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Teste grátis automático de 4h no primeiro arranque.
 *
 * No primeiro arranque (sem login), o app chama o endpoint do site, que cria uma conta
 * de teste no painel (via "Teste Automático"/BotBot) e devolve os dados de login Xtream.
 * O app entra sozinho com esses dados — o utilizador instala e já está a ver.
 *
 * O anti-abuso (1 teste por dispositivo + limite por IP) é feito no servidor; aqui só
 * enviamos um id estável do dispositivo (ANDROID_ID).
 */
@Singleton
class TrialManager @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    companion object {
        /** Endpoint no site (Hostinger). */
        private const val ENDPOINT = "https://stp-play.online/api/trial.php"
        /** Chave partilhada app<->servidor (tem de ser igual à do config.php no servidor). */
        private const val APP_KEY = ""
        private const val TAG = "TrialManager"
    }

    sealed class Result {
        /** Conta de teste criada; dados prontos para login Xtream. */
        data class Success(
            val server: String,
            val username: String,
            val password: String,
            val hours: Int,
            val expiresAt: String?
        ) : Result()

        /** O servidor respondeu mas recusou (já usou o teste / limite de IP). Decisão final. */
        object AlreadyUsed : Result()

        /** Sem internet ou timeout — convém tentar de novo no próximo arranque. */
        object NoNetwork : Result()

        /** Outra falha com resposta do servidor (não vale a pena insistir já). */
        object Error : Result()
    }

    /** Id estável do dispositivo (ANDROID_ID). O servidor usa-o para o anti-abuso. */
    fun getDeviceId(): String {
        val androidId = try {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        } catch (e: Exception) {
            null
        }
        return if (!androidId.isNullOrBlank() && androidId.length >= 8) {
            "and-$androidId"
        } else {
            // Fallback improvável: id derivado do nome do dispositivo (ainda assim estável no device)
            "and-" + (android.os.Build.FINGERPRINT.hashCode().toUInt().toString()) + "0000"
        }
    }

    /** Faz o POST ao endpoint e devolve o resultado. Chamar fora da main thread (usa IO). */
    suspend fun requestTrial(platform: String = "android"): Result = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            val body = JSONObject()
                .put("device_id", getDeviceId())
                .put("platform", platform)
                .toString()

            conn = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15000
                readTimeout = 30000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("X-App-Key", APP_KEY)
            }
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""

            android.util.Log.d(TAG, "trial code=$code resp=${text.take(300)}")

            if (text.isBlank()) return@withContext Result.Error
            val obj = JSONObject(text)

            if (code in 200..299 && obj.optBoolean("ok", false)) {
                val server = obj.optString("server").trim()
                val user = obj.optString("username").trim()
                val pass = obj.optString("password").trim()
                if (server.isBlank() || user.isBlank() || pass.isBlank()) {
                    return@withContext Result.Error
                }
                return@withContext Result.Success(
                    server = server,
                    username = user,
                    password = pass,
                    hours = obj.optInt("hours", 4),
                    expiresAt = obj.optString("expires_at").ifBlank { null }
                )
            }

            // Respostas de recusa definitivas do anti-abuso
            when (obj.optString("error")) {
                "already_used", "ip_limit" -> Result.AlreadyUsed
                else -> Result.Error
            }
        } catch (e: Exception) {
            android.util.Log.w(TAG, "trial falhou: ${e.message}")
            Result.NoNetwork
        } finally {
            conn?.disconnect()
        }
    }
}
