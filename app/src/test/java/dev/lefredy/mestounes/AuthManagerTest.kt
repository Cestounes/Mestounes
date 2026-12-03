package dev.lefredy.mestounes

import dev.lefredy.mestounes.modules.AuthCredentialsDto
import dev.lefredy.mestounes.modules.AuthHttpClient
import dev.lefredy.mestounes.modules.AuthManager
import dev.lefredy.mestounes.modules.AuthSession
import dev.lefredy.mestounes.modules.AuthTokenStore
import dev.lefredy.mestounes.modules.HttpResponse
import dev.lefredy.mestounes.modules.extractJwtToken
import dev.lefredy.mestounes.modules.normalizeApiV1BaseUrl
import dev.lefredy.mestounes.modules.validateServerAddress
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

class AuthManagerTest {

    private class FakeTokenStore(
        initialToken: String = "",
        initialUsername: String? = null,
        private val serverUrl: String = "https://lestounes.lefredy.dev",
    ) : AuthTokenStore {
        val data = mutableMapOf<String, String>().apply {
            if (initialToken.isNotEmpty()) put("auth_token", initialToken)
            if (!initialUsername.isNullOrBlank()) put("auth_username", initialUsername)
        }

        override fun getToken(): String = data["auth_token"] ?: ""
        override fun getUsername(): String? = data["auth_username"]
        override fun getServerAddress(): String = serverUrl

        override fun saveSession(token: String, username: String) {
            data["auth_token"] = token
            data["auth_username"] = username
        }

        override fun clearSession() {
            data.remove("auth_token")
            data.remove("auth_username")
        }
    }

    private data class RecordedRequest(
        val method: String,
        val url: String,
        val jsonBody: String?,
        val bearerToken: String?,
    )

    private class FakeHttpClient(
        private val handler: suspend (RecordedRequest) -> HttpResponse,
    ) : AuthHttpClient {
        val requests = mutableListOf<RecordedRequest>()

        override suspend fun request(
            method: String,
            url: String,
            jsonBody: String?,
            bearerToken: String?,
        ): HttpResponse {
            val req = RecordedRequest(method, url, jsonBody, bearerToken)
            requests.add(req)
            return handler(req)
        }
    }

    @OptIn(ExperimentalEncodingApi::class)
    private fun buildJwt(sub: String, expEpochSeconds: Long): String {
        val urlEncoder = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT)
        val header = urlEncoder.encode("""{"alg":"HS256"}""".toByteArray(Charsets.UTF_8))
        val payload = urlEncoder.encode("""{"sub":"$sub","exp":$expEpochSeconds}""".toByteArray(Charsets.UTF_8))
        return "$header.$payload.signature"
    }

    @Test
    fun normalizeApiV1BaseUrl_handlesVariousFormats() {
        assertEquals(
            "https://lestounes.lefredy.dev/api/v1",
            normalizeApiV1BaseUrl("https://lestounes.lefredy.dev"),
        )
        assertEquals(
            "https://lestounes.lefredy.dev/api/v1",
            normalizeApiV1BaseUrl("https://lestounes.lefredy.dev/"),
        )
        assertEquals(
            "https://lestounes.lefredy.dev/api/v1",
            normalizeApiV1BaseUrl("https://lestounes.lefredy.dev/api"),
        )
        assertEquals(
            "https://lestounes.lefredy.dev/api/v1",
            normalizeApiV1BaseUrl("https://lestounes.lefredy.dev/api/v1/"),
        )
        assertEquals(
            "https://lestounes.lefredy.dev/api/v1",
            normalizeApiV1BaseUrl("lestounes.lefredy.dev"),
        )
    }

    @Test
    fun login_rejectsShortCredentialsWithoutNetworkCall() = runBlocking {
        val store = FakeTokenStore()
        val client = FakeHttpClient { error("Should not call network") }
        val manager = AuthManager(store, client)

        val shortUser = manager.login("ab", "password123")
        val shortPass = manager.login("alice", "12")

        assertTrue(shortUser.isFailure)
        assertTrue(shortPass.isFailure)
        assertTrue(client.requests.isEmpty())
        assertFalse(manager.session.value.isLoggedIn)
    }

    @Test
    fun login_successPersistsTokenUsernameAndTriggersCallback() = runBlocking {
        val jwt = buildJwt("alice", (System.currentTimeMillis() / 1000) + 900)
        val store = FakeTokenStore()
        val client = FakeHttpClient { HttpResponse(200, jwt) }
        var onSuccessCalls = 0
        val manager = AuthManager(store, client, onLoginSuccess = { onSuccessCalls++ })

        val result = manager.login("  alice  ", "secret123")

        assertTrue(result.isSuccess)
        assertEquals(1, client.requests.size)
        assertEquals("POST", client.requests[0].method)
        assertEquals("https://lestounes.lefredy.dev/api/v1/users/auth/public/login", client.requests[0].url)
        assertEquals(jwt, store.data["auth_token"])
        assertEquals("alice", store.data["auth_username"])
        assertTrue(manager.session.value.isLoggedIn)
        assertEquals("alice", manager.session.value.username)
        assertEquals(1, onSuccessCalls)
    }

    @Test
    fun login_mapsUnauthorizedAndNetworkErrors() = runBlocking {
        val store = FakeTokenStore()
        val unauthorizedClient = FakeHttpClient { HttpResponse(401, "Unauthorized") }
        val manager401 = AuthManager(store, unauthorizedClient)

        val res401 = manager401.login("alice", "wrongpass")
        assertTrue(res401.isFailure)
        assertEquals("Invalid username or password.", res401.exceptionOrNull()?.message)
        assertFalse(manager401.session.value.isLoggedIn)

        val offlineClient = FakeHttpClient { throw IOException("timeout") }
        val managerOffline = AuthManager(store, offlineClient)
        val resOffline = managerOffline.login("alice", "secret123")
        assertTrue(resOffline.isFailure)
        assertTrue(resOffline.exceptionOrNull() is IOException)
        assertTrue(resOffline.exceptionOrNull()?.message?.contains("Cannot reach server") == true)
    }

    @Test
    fun signUp_postsSignUpThenLogsInAutomatically() = runBlocking {
        val jwt = buildJwt("newuser", (System.currentTimeMillis() / 1000) + 900)
        val store = FakeTokenStore()
        val client = FakeHttpClient { req ->
            when {
                req.url.endsWith("/users/auth/public/sign-up") ->
                    HttpResponse(201, """{"username":"newuser","roles":["USER"]}""")
                req.url.endsWith("/users/auth/public/login") ->
                    HttpResponse(200, jwt)
                else -> HttpResponse(404, "")
            }
        }
        val manager = AuthManager(store, client)

        val result = manager.signUp("newuser", "secret123")

        assertTrue(result.isSuccess)
        assertEquals(2, client.requests.size)
        assertEquals("POST", client.requests[0].method)
        assertEquals("https://lestounes.lefredy.dev/api/v1/users/auth/public/sign-up", client.requests[0].url)
        assertEquals("POST", client.requests[1].method)
        assertEquals("https://lestounes.lefredy.dev/api/v1/users/auth/public/login", client.requests[1].url)
        assertEquals(jwt, store.data["auth_token"])
        assertEquals("newuser", store.data["auth_username"])
        assertTrue(manager.session.value.isLoggedIn)
    }

    @Test
    fun refreshSession_updatesTokenOn200ClearsOn401AndKeepsWhenOffline() = runBlocking {
        val initialJwt = buildJwt("alice", (System.currentTimeMillis() / 1000) + 300)
        val refreshedJwt = buildJwt("alice", (System.currentTimeMillis() / 1000) + 900)

        // 1. 200 OK refreshes token
        val store200 = FakeTokenStore(initialToken = initialJwt, initialUsername = "alice")
        val client200 = FakeHttpClient { HttpResponse(200, refreshedJwt) }
        val manager200 = AuthManager(store200, client200)

        val res200 = manager200.refreshSession()
        assertTrue(res200.isSuccess)
        assertEquals("GET", client200.requests[0].method)
        assertEquals("https://lestounes.lefredy.dev/api/v1/users/auth/refresh-login", client200.requests[0].url)
        assertEquals(initialJwt, client200.requests[0].bearerToken)
        assertEquals(refreshedJwt, store200.data["auth_token"])
        assertEquals("alice", manager200.session.value.username)

        // 2. 401 clears session
        val store401 = FakeTokenStore(initialToken = initialJwt, initialUsername = "alice")
        val client401 = FakeHttpClient { HttpResponse(401, "") }
        val manager401 = AuthManager(store401, client401)

        val res401 = manager401.refreshSession()
        assertTrue(res401.isFailure)
        assertFalse(manager401.session.value.isLoggedIn)
        assertNull(store401.data["auth_token"])

        // 3. IOException keeps stored session intact (offline-first)
        val storeOffline = FakeTokenStore(initialToken = initialJwt, initialUsername = "alice")
        val clientOffline = FakeHttpClient { throw IOException("offline") }
        val managerOffline = AuthManager(storeOffline, clientOffline)

        val resOffline = managerOffline.refreshSession()
        assertTrue(resOffline.isFailure)
        assertTrue(managerOffline.session.value.isLoggedIn)
        assertEquals(initialJwt, storeOffline.data["auth_token"])
        assertEquals("alice", managerOffline.session.value.username)
    }

    @Test
    fun logout_clearsSessionAndStore() {
        val jwt = buildJwt("alice", (System.currentTimeMillis() / 1000) + 900)
        val store = FakeTokenStore(initialToken = jwt, initialUsername = "alice")
        val client = FakeHttpClient { HttpResponse(200, "") }
        val manager = AuthManager(store, client)

        assertTrue(manager.session.value.isLoggedIn)
        manager.logout()

        assertFalse(manager.session.value.isLoggedIn)
        assertNull(manager.session.value.username)
        assertNull(store.data["auth_token"])
        assertNull(store.data["auth_username"])
    }

    @Test
    fun normalizeApiV1BaseUrl_enforcesHttpsAndRejectsUrlInjection() {
        assertEquals(
            "http://localhost:8080/api/v1",
            normalizeApiV1BaseUrl("http://localhost:8080"),
        )
        assertEquals(
            "http://10.0.2.2:8080/api/v1",
            normalizeApiV1BaseUrl("http://10.0.2.2:8080"),
        )
        assertTrue(validateServerAddress("http://lestounes.lefredy.dev").isFailure)
        assertTrue(validateServerAddress("https://user:pass@lestounes.lefredy.dev").isFailure)
        assertTrue(validateServerAddress("https://lestounes.lefredy.dev?foo=bar").isFailure)
        assertTrue(validateServerAddress("https://lestounes.lefredy.dev#frag").isFailure)
    }

    @Test
    fun extractJwtToken_rejectsMalformedAndHeaderInjectionStrings() {
        assertNull(extractJwtToken(""))
        assertNull(extractJwtToken("OK"))
        assertNull(extractJwtToken("only.two"))
        assertNull(extractJwtToken("a.b.c\r\nInjected: 1"))

        val validJwt = buildJwt("alice", (System.currentTimeMillis() / 1000) + 900)
        assertEquals(validJwt, extractJwtToken(validJwt))
        assertNotNull(extractJwtToken("""{"token":"$validJwt"}"""))
        assertEquals(validJwt, extractJwtToken("""{"token":"$validJwt"}"""))
    }

    @Test
    fun toString_redactsSensitiveFields() {
        val sessionString = AuthSession(token = "secret.jwt.sig", username = "alice").toString()
        val credsString = AuthCredentialsDto("alice", "supersecret").toString()

        assertFalse(sessionString.contains("secret.jwt.sig"))
        assertTrue(sessionString.contains("alice"))
        assertFalse(credsString.contains("supersecret"))
        assertTrue(credsString.contains("REDACTED"))
    }
}
