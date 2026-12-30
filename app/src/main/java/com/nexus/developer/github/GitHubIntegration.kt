package com.nexus.developer.github

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores a GitHub token encrypted with an AES key held by Android Keystore.
 * The key is non-exportable and the token is never written to logs or source files.
 */
class GitHubTokenVault(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    @Synchronized
    fun save(token: String) {
        val normalized = token.trim()
        require(normalized.isNotEmpty()) { "GitHub token cannot be blank." }
        require(normalized.length <= 512) { "GitHub token is unexpectedly long." }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(normalized.toByteArray(StandardCharsets.UTF_8))
        check(preferences.edit()
            .putString(KEY_IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .putString(KEY_DATA, Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .commit()) { "Could not persist encrypted GitHub token." }
    }

    @Synchronized
    fun load(): String? {
        val ivText = preferences.getString(KEY_IV, null) ?: return null
        val dataText = preferences.getString(KEY_DATA, null) ?: return null
        return runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                getOrCreateKey(),
                GCMParameterSpec(128, Base64.decode(ivText, Base64.NO_WRAP))
            )
            String(cipher.doFinal(Base64.decode(dataText, Base64.NO_WRAP)), StandardCharsets.UTF_8)
        }.getOrNull()
    }

    @Synchronized
    fun clear() {
        check(preferences.edit().remove(KEY_IV).remove(KEY_DATA).commit()) {
            "Could not clear encrypted GitHub token storage."
        }
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (keyStore.containsAlias(KEY_ALIAS)) keyStore.deleteEntry(KEY_ALIAS)
    }

    fun hasToken(): Boolean =
        preferences.contains(KEY_IV) && preferences.contains(KEY_DATA)

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    companion object {
        private const val PREFERENCES = "nexus_github_credentials"
        private const val KEY_ALIAS = "nexus.github.token.aes.v1"
        private const val KEY_IV = "token_iv"
        private const val KEY_DATA = "token_ciphertext"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}

data class GitHubRepository(
    val fullName: String,
    val defaultBranch: String,
    val isPrivate: Boolean,
    val htmlUrl: String
)

data class GitHubWorkflowRun(
    val id: Long,
    val name: String,
    val status: String,
    val conclusion: String?
)

data class GitHubFile(val path: String, val sha: String, val content: String)

/** Minimal HTTPS-only GitHub REST client. Call it from Dispatchers.IO. */
class GitHubApiClient(private val token: String) {
    init {
        require(token.isNotBlank()) { "GitHub token is required." }
        require(token.length <= 512) { "GitHub token is unexpectedly long." }
    }

    fun getRepository(owner: String, repository: String): GitHubRepository {
        validateSegment(owner)
        validateSegment(repository)
        val json = request("GET", "/repos/$owner/$repository")
        return GitHubRepository(
            fullName = json.getString("full_name"),
            defaultBranch = json.optString("default_branch", "main"),
            isPrivate = json.optBoolean("private", false),
            htmlUrl = json.getString("html_url")
        )
    }

    fun latestWorkflowRuns(owner: String, repository: String, limit: Int = 10): List<GitHubWorkflowRun> {
        validateSegment(owner)
        validateSegment(repository)
        require(limit in 1..50) { "Workflow run limit must be between 1 and 50." }
        val json = request("GET", "/repos/$owner/$repository/actions/runs?per_page=$limit")
        val runs = json.getJSONArray("workflow_runs")
        return (0 until runs.length()).map { index ->
            val run = runs.getJSONObject(index)
            GitHubWorkflowRun(
                id = run.getLong("id"),
                name = run.optString("name", "GitHub Actions"),
                status = run.optString("status", "unknown"),
                conclusion = if (run.isNull("conclusion")) null else run.optString("conclusion")
            )
        }
    }

    fun readFile(owner: String, repository: String, path: String): GitHubFile {
        validateSegment(owner)
        validateSegment(repository)
        require(path.isNotBlank() && path.length <= 500 && !path.startsWith("/") &&
            path.split("/").none { it == ".." || it.isBlank() }) { "Invalid repository file path." }
        val encodedPath = path.split("/").joinToString("/") {
            URLEncoder.encode(it, "UTF-8").replace("+", "%20")
        }
        val json = request("GET", "/repos/$owner/$repository/contents/$encodedPath")
        require(json.optString("encoding") == "base64") { "GitHub did not return base64 file content." }
        val encoded = json.getString("content").replace("\n", "")
        val bytes = Base64.decode(encoded, Base64.DEFAULT)
        require(bytes.size <= MAX_FILE_BYTES) { "Repository file exceeds the 2 MiB read limit." }
        return GitHubFile(json.getString("path"), json.getString("sha"),
            String(bytes, StandardCharsets.UTF_8))
    }

    private fun request(method: String, path: String): JSONObject {
        val connection = (URL(API_BASE + path).openConnection() as HttpURLConnection)
        try {
            connection.requestMethod = method
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            connection.setRequestProperty("User-Agent", "NEXUS-DEVELOPER-ANDROID")
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.use { readLimited(it, MAX_RESPONSE_BYTES) }.orEmpty()
            if (code !in 200..299) {
                val message = runCatching { JSONObject(body).optString("message") }.getOrDefault("")
                throw IOException("GitHub API HTTP $code${if (message.isNotBlank()) ": $message" else ""}")
            }
            return JSONObject(body)
        } finally {
            connection.disconnect()
        }
    }

    private fun validateSegment(value: String) {
        require(value.matches(Regex("[A-Za-z0-9_.-]{1,100}")) && value != "." && value != "..") {
            "Invalid GitHub owner or repository name."
        }
    }

    private fun readLimited(input: java.io.InputStream, maxBytes: Int): String {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (output.size() + count > maxBytes) throw IOException("GitHub response exceeds the size limit.")
            output.write(buffer, 0, count)
        }
        return output.toString("UTF-8")
    }

    companion object {
        private const val API_BASE = "https://api.github.com"
        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 15_000
        private const val MAX_RESPONSE_BYTES = 3 * 1024 * 1024
        private const val MAX_FILE_BYTES = 2 * 1024 * 1024
    }
}
