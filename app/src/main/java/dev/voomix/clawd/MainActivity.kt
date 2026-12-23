package dev.voomix.clawd

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import dev.voomix.clawd.pet.PetOverlayService
import dev.voomix.clawd.github.GitHubWatcher
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                var overlayOn by remember { mutableStateOf(false) }
                var repo by remember { mutableStateOf("Zlaxrr/clawd-pet") }
                var githubStatus by remember { mutableStateOf("Not checked yet") }
                val scope = rememberCoroutineScope()
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("CLAWD", style = MaterialTheme.typography.displayMedium)
                    Text("A little coding companion for Android.")
                    Card { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Floating pet", style = MaterialTheme.typography.titleLarge)
                        Text("Clawd can stay above other apps. Android requires you to grant the overlay permission.")
                        Button(onClick = {
                            if (!Settings.canDrawOverlays(this@MainActivity)) {
                                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                            } else {
                                ContextCompat.startForegroundService(this@MainActivity, Intent(this@MainActivity, PetOverlayService::class.java))
                                overlayOn = true
                            }
                        }) { Text(if (overlayOn) "Start / restart Clawd" else "Enable floating Clawd") }
                        OutlinedButton(onClick = {
                            stopService(Intent(this@MainActivity, PetOverlayService::class.java)); overlayOn = false
                        }) { Text("Stop pet") }
                    } }
                    Card { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("GitHub activity", style = MaterialTheme.typography.titleLarge)
                        Text("Watch public repository commits and recent activity.")
                        OutlinedTextField(value = repo, onValueChange = { repo = it }, label = { Text("owner/repository") }, singleLine = true)
                        Button(onClick = {
                            scope.launch {
                                githubStatus = runCatching { GitHubWatcher().latestCommit(repo.trim()) }
                                    .fold({ it }, { "Could not load repository: ${it.message ?: "network error"}" })
                            }
                        }) { Text("Check GitHub") }
                        Text(githubStatus)
                    } }
                    Text("Version 0.1.0 · Unofficial community project", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
