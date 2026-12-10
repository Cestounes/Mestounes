package dev.lefredy.mestounes.modules

import android.content.Context
import dev.lefredy.mestounes.storage.SettingsPreferences
import dev.lefredy.mestounes.storage.Stockage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.io.File
import java.io.IOException
import java.io.Reader
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

// TODO: Nuke this file

data class AuthSession(
    val token: String = "",
    val username: String? = null,
) {
    val isLoggedIn: Boolean get() = token.isNotBlank()

    override fun toString(): String = "AuthSession(isLoggedIn=$isLoggedIn, username=$username)"
}

@Serializable
data class AuthCredentialsDto(
    val username: String,
    val password: String,
) {
    override fun toString(): String = "AuthCredentialsDto(username=$username, password=[REDACTED])"
}

@Serializable
private data class TokenJsonFallback(
    val token: String? = null,
    val jwt: String? = null,
)

data class HttpResponse(
    val code: Int,
    val body: String,
)

interface AuthTokenStore {
    fun getToken(): String
    fun getUsername(): String?
    fun getServerAddress(): String
    fun saveSession(token: String, username: String)
    fun clearSession()
}

interface AuthHttpClient {
    suspend fun request(
        method: String,
        url: String,
        jsonBody: String? = null,
        bearerToken: String? = null,
    ): HttpResponse
}

private class StockageAuthTokenStore(context: Context) : AuthTokenStore {
    private val appContext = context.applicationContext
    private val stockage by lazy { Stockage(appContext) }
    private val preferences by lazy { SettingsPreferences(appContext, stockage) }

    override fun getToken(): String = try {
        stockage.charger(KEY_AUTH_TOKEN, "")
    } catch (_: Exception) {
        ""
    }

    override fun getUsername(): String? = try {
        stockage.charger(KEY_AUTH_USERNAME, "").takeIf { it.isNotBlank() }
    } catch (_: Exception) {
        null
    }

    override fun getServerAddress(): String = preferences.getServerAddress()

    override fun saveSession(token: String, username: String) {
        stockage.sauvegarder(KEY_AUTH_TOKEN, token)
        stockage.sauvegarder(KEY_AUTH_USERNAME, username)
    }

    override fun clearSession() {
        stockage.supprimer(KEY_AUTH_TOKEN)
        stockage.supprimer(KEY_AUTH_USERNAME)
    }

    companion object {
        const val KEY_AUTH_TOKEN = "auth_token"
        const val KEY_AUTH_USERNAME = "auth_username"
    }
}

private const val MAX_AUTH_RESPONSE_CHARS = 16_384
private const val MAX_JWT_LENGTH = 4096

private fun Reader.readBoundedText(maxChars: Int, throwOnExceed: Boolean): String {
    val buffer = CharArray(1024)
    val builder = StringBuilder()
    while (true) {
        val read = read(buffer)
        if (read == -1) break
        val remaining = maxChars - builder.length
        if (read > remaining) {
            if (throwOnExceed) {
                throw IOException("Response body too large.")
            }
            if (remaining > 0) {
                builder.append(buffer, 0, remaining)
            }
            break
        }
        builder.append(buffer, 0, read)
    }
    return builder.toString()
}

class HttpUrlConnectionAuthClient : AuthHttpClient {
    override suspend fun request(
        method: String,
        url: String,
        jsonBody: String?,
        bearerToken: String?,
    ): HttpResponse = withContext(Dispatchers.IO) {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.instanceFollowRedirects = false
            conn.useCaches = false
            conn.connectTimeout = 10_000
            conn.readTimeout = 15_000
            if (!bearerToken.isNullOrBlank()) {
                conn.setRequestProperty("Authorization", "Bearer $bearerToken")
            }
            if (jsonBody != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                conn.outputStream.use { out ->
                    out.write(jsonBody.toByteArray(Charsets.UTF_8))
                }
            }
            val code = conn.responseCode
            val isSuccess = code in 200..299
            val stream = if (isSuccess) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use {
                it.readBoundedText(maxChars = MAX_AUTH_RESPONSE_CHARS, throwOnExceed = isSuccess)
            } ?: ""
            HttpResponse(code = code, body = body)
        } finally {
            conn.disconnect()
        }
    }
}

private val authJson = Json { ignoreUnknownKeys = true }
private val loopbackHosts = setOf("localhost", "127.0.0.1", "10.0.2.2", "[::1]", "::1")

internal fun normalizeApiV1BaseUrl(rawServerAddress: String): String {
    val trimmed = rawServerAddress.trim()
    val base = trimmed.ifBlank { SettingsPreferences.DEFAULT_SERVER_ADDRESS }
    if (base.any { it.isWhitespace() || it.isISOControl() }) {
        throw IllegalArgumentException("Server address must not contain whitespace or control characters.")
    }

    val candidate = if (base.contains("://")) base else "https://$base"
    val uri = try {
        URI(candidate)
    } catch (_: Exception) {
        throw IllegalArgumentException("Invalid server address.")
    }

    val scheme = uri.scheme?.lowercase()
    if (scheme != "http" && scheme != "https") {
        throw IllegalArgumentException("Server address must use http or https.")
    }
    val host = uri.host
    if (host.isNullOrBlank()) {
        throw IllegalArgumentException("Server address must include a valid host.")
    }
    if (uri.userInfo != null || uri.rawQuery != null || uri.rawFragment != null) {
        throw IllegalArgumentException("Server address must not contain credentials, query parameters, or fragments.")
    }
    if (scheme == "http" && host.lowercase() !in loopbackHosts) {
        throw IllegalArgumentException("HTTPS is required for remote servers.")
    }
    val authority = uri.rawAuthority
        ?: throw IllegalArgumentException("Server address must include a valid host.")

    val rawPath = uri.path.orEmpty().trimEnd('/')
    val normalizedPath = when {
        rawPath.endsWith("/api/v1") -> rawPath
        rawPath.endsWith("/api") -> "$rawPath/v1"
        else -> "$rawPath/api/v1"
    }
    return "$scheme://$authority$normalizedPath"
}

internal fun checkDirectoryPath(rawStorageLocation: String): String {
    val file = File(rawStorageLocation)
    if (!file.exists()) {
        throw IllegalArgumentException("Location must exist.")
    }
    if (!file.isDirectory) {
        throw IllegalArgumentException("Location must be a directory.")
    }
    return file.path
}

internal fun validateStorageLocation(rawStorageLocation: String): Result<String> =
    runCatching { checkDirectoryPath(rawStorageLocation) }
internal fun validateServerAddress(rawServerAddress: String): Result<String> =
    runCatching { normalizeApiV1BaseUrl(rawServerAddress) } // this method is bullshit, a validator should not fundamentally change the data

private fun isBase64UrlChar(c: Char): Boolean =
    c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9' || c == '-' || c == '_'

internal fun extractJwtToken(rawBody: String): String? {
    val trimmed = rawBody.trim()
    if (trimmed.isEmpty()) return null

    val candidate = if (trimmed.startsWith("{")) {
        try {
            val parsed = authJson.decodeFromString<TokenJsonFallback>(trimmed)
            (parsed.token ?: parsed.jwt)?.trim()
        } catch (_: Exception) {
            null
        }
    } else {
        trimmed.trim('"').trim()
    } ?: return null

    if (candidate.isBlank() || candidate.length > MAX_JWT_LENGTH) {
        return null
    }
    val segments = candidate.split('.')
    if (segments.size != 3 || segments.any { it.isEmpty() || !it.all(::isBase64UrlChar) }) {
        return null
    }
    return candidate
}

@OptIn(ExperimentalEncodingApi::class)
internal fun decodeJwtPayloadClaims(token: String): Pair<String?, Long?> {
    return try {
        val parts = token.split('.')
        if (parts.size < 2) return null to null
        val payloadBytes = Base64.UrlSafe
            .withPadding(Base64.PaddingOption.ABSENT_OPTIONAL)
            .decode(parts[1])
        val payloadJson = authJson.parseToJsonElement(String(payloadBytes, Charsets.UTF_8)).jsonObject
        val sub = payloadJson["sub"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
        val exp = payloadJson["exp"]?.jsonPrimitive?.longOrNull
        sub to exp
    } catch (_: Exception) {
        null to null
    }
}

class AuthManager internal constructor(
    private val store: AuthTokenStore,
    private val httpClient: AuthHttpClient,
    private val onLoginSuccess: () -> Unit = {},
) {
    private val _session = MutableStateFlow(loadInitialSession())
    val session: StateFlow<AuthSession> = _session.asStateFlow()

    private fun loadInitialSession(): AuthSession {
        val token = store.getToken().trim()
        if (token.isEmpty()) return AuthSession()
        val username = store.getUsername() ?: decodeJwtPayloadClaims(token).first
        return AuthSession(token = token, username = username)
    }

    private fun validateCredentials(username: String, password: String): Result<String> {
        val trimmedUsername = username.trim()
        if (trimmedUsername.length !in 3..150 || password.length !in 3..150) {
            return Result.failure(
                IllegalArgumentException("Username and password must be between 3 and 150 characters.")
            )
        }
        return Result.success(trimmedUsername)
    }

    suspend fun login(username: String, password: String): Result<AuthSession> {
        val validUsername = validateCredentials(username, password).getOrElse {
            return Result.failure(it)
        }

        val serverAddress = store.getServerAddress()
        val baseUrl = validateServerAddress(serverAddress).getOrElse {
            return Result.failure(it)
        }
        val url = "$baseUrl/users/auth/public/login"
        val payload = authJson.encodeToString(AuthCredentialsDto(validUsername, password))

        return try {
            val res = httpClient.request(method = "POST", url = url, jsonBody = payload)
            when (res.code) {
                in 200..299 -> {
                    val token = extractJwtToken(res.body)
                        ?: return Result.failure(IllegalStateException("Invalid token received from server."))
                    val resolvedUsername = decodeJwtPayloadClaims(token).first ?: validUsername
                    store.saveSession(token = token, username = resolvedUsername)
                    val newSession = AuthSession(token = token, username = resolvedUsername)
                    _session.value = newSession
                    onLoginSuccess()
                    Result.success(newSession)
                }
                400 -> Result.failure(IllegalArgumentException("Invalid username or password format (3–150 characters required)."))
                401, 403, 404 -> Result.failure(IllegalStateException("Invalid username or password."))
                else -> Result.failure(IllegalStateException("Server error during login (HTTP ${res.code})."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            Result.failure(
                IOException("Cannot reach server ($serverAddress). Check server address or network connection.")
            )
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "Login failed."))
        }
    }

    suspend fun signUp(username: String, password: String): Result<AuthSession> {
        val validUsername = validateCredentials(username, password).getOrElse {
            return Result.failure(it)
        }

        val serverAddress = store.getServerAddress()
        val baseUrl = validateServerAddress(serverAddress).getOrElse {
            return Result.failure(it)
        }
        val url = "$baseUrl/users/auth/public/sign-up"
        val payload = authJson.encodeToString(AuthCredentialsDto(validUsername, password))

        return try {
            val res = httpClient.request(method = "POST", url = url, jsonBody = payload)
            when (res.code) {
                in 200..299 -> login(validUsername, password)
                400 -> Result.failure(IllegalArgumentException("Invalid registration details (3–150 characters required)."))
                409 -> Result.failure(IllegalStateException("This username is already taken."))
                500 -> Result.failure(IllegalStateException("Could not create account (username may already exist)."))
                else -> Result.failure(IllegalStateException("Sign-up failed (HTTP ${res.code})."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            Result.failure(
                IOException("Cannot reach server ($serverAddress). Check server address or network connection.")
            )
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "Sign-up failed."))
        }
    }

    suspend fun refreshSession(): Result<AuthSession> {
        val currentToken = store.getToken().trim()
        if (currentToken.isEmpty()) {
            return Result.failure(IllegalStateException("No active session to refresh."))
        }

        val serverAddress = store.getServerAddress()
        val baseUrl = validateServerAddress(serverAddress).getOrElse {
            return Result.failure(it)
        }
        val url = "$baseUrl/users/auth/refresh-login"

        return try {
            val res = httpClient.request(method = "GET", url = url, bearerToken = currentToken)
            when (res.code) {
                in 200..299 -> {
                    val freshToken = extractJwtToken(res.body)
                        ?: return Result.failure(IllegalStateException("Invalid token received during refresh."))
                    val resolvedUsername = store.getUsername()
                        ?: decodeJwtPayloadClaims(freshToken).first
                        ?: decodeJwtPayloadClaims(currentToken).first
                        ?: ""
                    store.saveSession(token = freshToken, username = resolvedUsername)
                    val newSession = AuthSession(
                        token = freshToken,
                        username = resolvedUsername.takeIf { it.isNotBlank() },
                    )
                    _session.value = newSession
                    Result.success(newSession)
                }
                401, 403 -> {
                    logout()
                    Result.failure(IllegalStateException("Session expired. Please log in again."))
                }
                500 -> {
                    val exp = decodeJwtPayloadClaims(currentToken).second
                    val nowSeconds = System.currentTimeMillis() / 1000
                    if (exp != null && nowSeconds >= exp) {
                        logout()
                        Result.failure(IllegalStateException("Session expired. Please log in again."))
                    } else {
                        Result.failure(IllegalStateException("Session refresh failed (HTTP 500)."))
                    }
                }
                else -> Result.failure(IllegalStateException("Session refresh failed (HTTP ${res.code})."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            // Keep stored session intact when offline / server unreachable (offline-first).
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "Session refresh failed."))
        }
    }

    fun logout() {
        store.clearSession()
        _session.value = AuthSession()
    }

    companion object {
        @Volatile
        private var instance: AuthManager? = null

        fun require(context: Context): AuthManager {
            return instance ?: synchronized(this) {
                instance ?: run {
                    val appContext = context.applicationContext
                    AuthManager(
                        store = StockageAuthTokenStore(appContext),
                        httpClient = HttpUrlConnectionAuthClient(),
                        onLoginSuccess = { DistantSource.require(appContext).onStartup() },
                    ).also { instance = it }
                }
            }
        }
    }
}
