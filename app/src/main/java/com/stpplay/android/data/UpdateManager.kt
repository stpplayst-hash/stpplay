package com.stpplay.android.data

import android.content.Context
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.jsonArray
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class UpdateInfo(
    val tagName: String,
    val downloadUrl: String,
    val releaseNotes: String? = null,
    val htmlUrl: String? = null
)

@Singleton
class UpdateManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val githubUrl = "https://api.github.com/repos/stpplayst-hash/stpplay/releases/latest"
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun checkForUpdates(currentVersion: String): UpdateInfo? {
        return try {
            val connection = URL(githubUrl).openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = 10000
            connection.readTimeout = 10000
            connection.setRequestProperty("Accept", "application/vnd.github.v3+json")

            if (connection.responseCode == 200) {
                val response = connection.inputStream.bufferedReader().use { it.readText() }
                val jsonObject = json.parseToJsonElement(response).jsonObject
                
                val latestTag = jsonObject["tag_name"]?.jsonPrimitive?.content ?: ""
                
                // Comparação simples de versão (ex: v1.3 > v1.2)
                if (isNewer(latestTag, currentVersion)) {
                    val assets = jsonObject["assets"]?.jsonArray
                    val apkAsset = assets?.firstOrNull { 
                        it.jsonObject["name"]?.jsonPrimitive?.content?.endsWith(".apk") == true 
                    }
                    val downloadUrl = apkAsset?.jsonObject["browser_download_url"]?.jsonPrimitive?.content 
                        ?: jsonObject["html_url"]?.jsonPrimitive?.content 
                        ?: ""

                    UpdateInfo(
                        tagName = latestTag,
                        downloadUrl = downloadUrl,
                        releaseNotes = jsonObject["body"]?.jsonPrimitive?.content,
                        htmlUrl = jsonObject["html_url"]?.jsonPrimitive?.content
                    )
                } else {
                    null
                }
            } else {
                null
            }
        } catch (e: Exception) {
            Log.e("UpdateManager", "Erro ao verificar atualizações: ${e.message}")
            null
        }
    }

    private fun isNewer(latestTag: String, currentVersion: String): Boolean {
        val latest = latestTag.lowercase().removePrefix("v").trim()
        val current = currentVersion.lowercase().removePrefix("v").trim()
        
        if (latest == current) return false
        
        return try {
            val latestParts = latest.split(".").map { it.toIntOrNull() ?: 0 }
            val currentParts = current.split(".").map { it.toIntOrNull() ?: 0 }
            
            val size = maxOf(latestParts.size, currentParts.size)
            for (i in 0 until size) {
                val l = latestParts.getOrElse(i) { 0 }
                val c = currentParts.getOrElse(i) { 0 }
                if (l > c) return true
                if (l < c) return false
            }
            false
        } catch (e: Exception) {
            latest > current // Fallback para comparação de string se o split falhar
        }
    }
}
