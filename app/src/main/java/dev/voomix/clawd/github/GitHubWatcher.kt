package dev.voomix.clawd.github

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONException
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resumeWithException

data class GitHubActivity(
    val sha: String,
    val message: String,
    val author: String,
    val date: String,
)

object GitHubActivityParser {
    fun parse(json: String): GitHubActivity {
        val commits = JSONArray(json)
        if (commits.length() == 0) {
            throw JSONException("The repository has no commits to display.")
        }

        val item = commits.getJSONObject(0)
        val commit = item.getJSONObject("commit")
        val author = commit.optJSONObject("author")
        val sha = item.getString("sha").take(12)
        val message = commit.getString("message").lineSequence().first().trim()
        if (sha.isBlank() || message.isBlank()) {
            throw JSONException("GitHub returned an incomplete commit.")
        }

        return GitHubActivity(
            sha = sha,
            message = message,
            author = author?.optString("name").orEmpty(),
            date = author?.optString("date").orEmpty(),
        )
    }
}

class GitHubWatcher(
    private val callFactory: (Request) -> Call = { DEFAULT_CLIENT.newCall(it) },
) {

    suspend fun latestActivity(repository: String): GitHubActivity {
        require(repository.matches(REPOSITORY_PATTERN)) {
            "Enter a public repository as owner/repository."
        }
        require(repository.split('/').none { it == "." || it == ".." }) {
            "Repository path segments must be valid names."
        }

        val request = Request.Builder()
            .url("https://api.github.com/repos/$repository/commits?per_page=1")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .build()
        val response = callFactory(request).await()
        val body = response.use {
            if (!it.isSuccessful) {
                throw IOException("GitHub returned HTTP ${it.code}.")
            }
            it.body?.string() ?: throw IOException("GitHub returned an empty response.")
        }

        return try {
            GitHubActivityParser.parse(body)
        } catch (error: JSONException) {
            throw IOException("GitHub returned an unreadable commit response.", error)
        }
    }

    private suspend fun Call.await(): Response = suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) continuation.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                if (continuation.isActive) {
                    continuation.resumeWith(Result.success(response))
                } else {
                    response.close()
                }
            }
        })
    }

    private companion object {
        val REPOSITORY_PATTERN = Regex("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")
        val DEFAULT_CLIENT = OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .callTimeout(12, TimeUnit.SECONDS)
            .build()
    }
}
