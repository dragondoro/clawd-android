package dev.voomix.clawd.github

import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Request

class GitHubActivityParserTest {
    @Test
    fun parsesLatestCommitFieldsAndShortSha() {
        val result = GitHubActivityParser.parse(
            """
            [
              {
                "sha": "0123456789abcdef0123456789abcdef01234567",
                "commit": {
                  "message": "Improve overlay lifecycle\nMore detail",
                  "author": {
                    "name": "Clawd contributor",
                    "date": "2026-12-23T09:00:00Z"
                  }
                }
              }
            ]
            """.trimIndent(),
        )

        assertEquals("0123456789ab", result.sha)
        assertEquals("Improve overlay lifecycle", result.message)
        assertEquals("Clawd contributor", result.author)
        assertEquals("2026-12-23T09:00:00Z", result.date)
    }

    @Test
    fun rejectsAnEmptyCommitList() {
        assertThrows(JSONException::class.java) {
            GitHubActivityParser.parse("[]")
        }
    }

    @Test
    fun rejectsMalformedJson() {
        assertThrows(JSONException::class.java) {
            GitHubActivityParser.parse("{")
        }
    }

    @Test
    fun cancellingTheCallerCancelsTheHttpCall() = runBlocking {
        var callback: Callback? = null
        var cancelled = false
        var request: Request? = null
        val fakeCall = Proxy.newProxyInstance(
            Call::class.java.classLoader,
            arrayOf(Call::class.java),
        ) { _, method, arguments ->
            when (method.name) {
                "enqueue" -> {
                    callback = arguments?.get(0) as Callback
                    null
                }
                "cancel" -> {
                    cancelled = true
                    null
                }
                "isCanceled" -> cancelled
                "isExecuted" -> callback != null
                "request" -> request
                else -> null
            }
        } as Call
        val watcher = GitHubWatcher {
            request = it
            fakeCall
        }

        val job = launch(start = CoroutineStart.UNDISPATCHED) {
            watcher.latestActivity("owner/repo")
        }
        assertNotNull(callback)
        job.cancelAndJoin()

        assertTrue(cancelled)
        assertTrue(request?.url?.host == "api.github.com")
    }
}
