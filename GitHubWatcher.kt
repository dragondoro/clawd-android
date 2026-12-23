package dev.voomix.clawd.github

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class GitHubWatcher {
    private val client = OkHttpClient.Builder().callTimeout(12, TimeUnit.SECONDS).build()

    suspend fun latestCommit(repository: String): String {
        require(repository.matches(Regex("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+"))) { "Use owner/repository format." }
        val request = Request.Builder()
            .url("https://api.github.com/repos/$repository/commits?per_page=1")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .build()
        return kotlinx.coroutines.suspendCancellableCoroutine { continuation ->
            client.newCall(request).enqueue(object : okhttp3.Callback {
                override fun onFailure(call: okhttp3.Call, e: java.io.IOException) {
                    if (continuation.isActive) continuation.resumeWith(Result.failure(e))
                }
                override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) {
                    response.use {
                        if (!it.isSuccessful) {
                            if (continuation.isActive) continuation.resumeWith(Result.failure(IllegalStateException("GitHub returned HTTP ${it.code}")))
                            return
                        }
                        val arr = JSONObject.wrap(org.json.JSONArray(it.body?.string().orEmpty()))
                        val message = runCatching {
                            val item = (arr as org.json.JSONArray).getJSONObject(0)
                            item.getJSONObject("commit").getString("message")
                        }.getOrElse { "No commits found." }
                        if (continuation.isActive) continuation.resumeWith(Result.success("Latest commit: $message"))
                    }
                }
            })
        }
    }
}
