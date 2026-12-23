package dev.voomix.clawd

import android.Manifest
import android.content.pm.PackageManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import dev.voomix.clawd.github.GitHubActivity
import dev.voomix.clawd.github.GitHubWatcher
import dev.voomix.clawd.pet.PetOverlayService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import java.io.IOException
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    private val foregroundState = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val colors = darkColorScheme(
                primary = Color(0xFFFF967B),
                secondary = Color(0xFF8FD4C2),
                background = Color(0xFF10151A),
                surface = Color(0xFF1A2229),
                surfaceVariant = Color(0xFF252F38),
                onBackground = Color(0xFFF4F2EF),
                onSurface = Color(0xFFF4F2EF),
                onSurfaceVariant = Color(0xFFC2C9CE),
            )
            MaterialTheme(colorScheme = colors) {
                ClawdSettings()
            }
        }
    }
    override fun onStart() {
        super.onStart()
        foregroundState.value = true
    }

    override fun onStop() {
        foregroundState.value = false
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        if (PetOverlayService.isRunning && !Settings.canDrawOverlays(this)) {
            stopService(Intent(this, PetOverlayService::class.java))
        }
    }

    @Composable
    private fun ClawdSettings() {
        val preferences = remember {
            getSharedPreferences(PREFERENCES, MODE_PRIVATE)
        }
        val scope = rememberCoroutineScope()
        val watcher = remember { GitHubWatcher() }
        val checkMutex = remember { Mutex() }
        val overlayState by PetOverlayService.overlayState.collectAsState()
        val overlayRunning = overlayState == dev.voomix.clawd.pet.OverlayState.VISIBLE
        val overlayStarting = overlayState == dev.voomix.clawd.pet.OverlayState.STARTING
        val appVisible by foregroundState
        var showOverlayExplanation by rememberSaveable { mutableStateOf(false) }
        var showNotificationExplanation by rememberSaveable { mutableStateOf(false) }
        var repository by rememberSaveable {
            mutableStateOf(preferences.getString(PREFERENCE_REPOSITORY, DEFAULT_REPOSITORY) ?: DEFAULT_REPOSITORY)
        }
        var repositoryInput by rememberSaveable { mutableStateOf(repository) }
        var monitoring by rememberSaveable {
            mutableStateOf(preferences.getBoolean(PREFERENCE_MONITORING, false))
        }
        var intervalMinutes by rememberSaveable {
            mutableIntStateOf(preferences.getInt(PREFERENCE_INTERVAL, DEFAULT_INTERVAL_MINUTES))
        }
        var pollingIntervalMinutes by rememberSaveable {
            mutableIntStateOf(preferences.getInt(PREFERENCE_INTERVAL, DEFAULT_INTERVAL_MINUTES))
        }
        var petSize by rememberSaveable {
            mutableIntStateOf(preferences.getInt(PREFERENCE_PET_SIZE, DEFAULT_PET_SIZE))
        }
        var latestActivity by remember { mutableStateOf<GitHubActivity?>(null) }
        var activityError by remember { mutableStateOf<String?>(null) }
        var isChecking by remember { mutableStateOf(false) }
        val startPet = {
            ContextCompat.startForegroundService(
                this@MainActivity,
                Intent(this@MainActivity, PetOverlayService::class.java)
                    .setAction(PetOverlayService.ACTION_START),
            )
        }
        val notificationPermissionLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission(),
        ) {
            startPet()
        }

        suspend fun refreshActivity(celebrateNewCommit: Boolean) {
            if (!checkMutex.tryLock()) return
            isChecking = true
            activityError = null
            try {
                val latest = watcher.latestActivity(repository)
                val previousSha = preferences.getString(commitPreferenceKey(repository), null)
                if (celebrateNewCommit && previousSha != null && previousSha != latest.sha && overlayRunning) {
                    PetOverlayService.celebrateIfVisible()
                }
                preferences.edit().putString(commitPreferenceKey(repository), latest.sha).apply()
                latestActivity = latest
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: IOException) {
                activityError = error.message ?: "Could not reach GitHub."
            } catch (error: IllegalArgumentException) {
                activityError = error.message ?: "Enter a valid public repository."
            } finally {
                isChecking = false
                checkMutex.unlock()
            }
        }

        LaunchedEffect(appVisible, monitoring, repository, pollingIntervalMinutes) {
            if (appVisible && monitoring) {
                while (isActive) {
                    refreshActivity(celebrateNewCommit = true)
                    delay(pollingIntervalMinutes * MILLIS_PER_MINUTE)
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Header()

            SettingsCard(
                title = "Floating companion",
                subtitle = if (overlayRunning) "Clawd is visible above your apps." else "A little company, wherever you work.",
            ) {
                Text(
                    "The pet uses Android's special display-over-other-apps access. You choose when to enable it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            if (Settings.canDrawOverlays(this@MainActivity)) {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    showNotificationExplanation = true
                                } else {
                                    startPet()
                                }
                            } else {
                                showOverlayExplanation = true
                            }
                        },
                        enabled = !overlayRunning && !overlayStarting,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    ) {
                        Text(if (overlayStarting) "Starting pet…" else "Enable floating pet")
                    }
                    if (overlayRunning) {
                        OutlinedButton(
                            onClick = {
                                stopService(Intent(this@MainActivity, PetOverlayService::class.java))
                            },
                        ) {
                            Text("Stop")
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                Text("Pet size · $petSize dp", style = MaterialTheme.typography.titleSmall)
                Slider(
                    value = petSize.toFloat(),
                    onValueChange = { petSize = it.roundToInt() },
                    onValueChangeFinished = {
                        PetOverlayService.updatePetSize(this@MainActivity, petSize)
                    },
                    valueRange = MIN_PET_SIZE.toFloat()..MAX_PET_SIZE.toFloat(),
                    modifier = Modifier.semantics {
                        contentDescription = "Pet size"
                        stateDescription = "$petSize density-independent pixels"
                    },
                )
            }

            SettingsCard(
                title = "GitHub activity",
                subtitle = "Watch the latest commit in one public repository.",
            ) {
                OutlinedTextField(
                    value = repositoryInput,
                    onValueChange = { repositoryInput = it },
                    label = { Text("owner/repository") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                )
                Button(
                    onClick = {
                        val candidate = repositoryInput.trim()
                        if (!candidate.matches(REPOSITORY_PATTERN)) {
                            activityError = "Use owner/repository with letters, numbers, dots, underscores, or hyphens."
                        } else {
                            repository = candidate
                            preferences.edit().putString(PREFERENCE_REPOSITORY, candidate).apply()
                            activityError = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Text("Save repository")
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Automatic checks", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Only while this screen is open.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Switch(
                        checked = monitoring,
                        onCheckedChange = { enabled ->
                            monitoring = enabled
                            preferences.edit().putBoolean(PREFERENCE_MONITORING, enabled).apply()
                        },
                    )
                }
                if (monitoring) {
                    Text(
                        "Check interval · $intervalMinutes minutes",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Slider(
                        value = intervalMinutes.toFloat(),
                        onValueChange = { intervalMinutes = it.roundToInt() },
                        onValueChangeFinished = {
                            intervalMinutes = intervalMinutes.coerceIn(MIN_INTERVAL_MINUTES, MAX_INTERVAL_MINUTES)
                            pollingIntervalMinutes = intervalMinutes
                            preferences.edit().putInt(PREFERENCE_INTERVAL, intervalMinutes).apply()
                        },
                        valueRange = MIN_INTERVAL_MINUTES.toFloat()..MAX_INTERVAL_MINUTES.toFloat(),
                        steps = 20,
                        modifier = Modifier.semantics {
                            contentDescription = "GitHub check interval"
                            stateDescription = "$intervalMinutes minutes"
                        },
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Button(
                        onClick = { scope.launch { refreshActivity(celebrateNewCommit = false) } },
                        enabled = !isChecking,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    ) {
                        if (isChecking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(if (isChecking) "Checking GitHub" else "Check now")
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    latestActivity?.let { activity ->
                        Text(
                            "Updated · ${activity.sha}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        CommitSummary(activity)
                    }
                    activityError?.let { message ->
                        Text(message, color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            SettingsCard(
                title = "Privacy and integrations",
                subtitle = "Permission stays in your hands.",
            ) {
                Text(
                    "The pet only appears after you grant overlay access. GitHub checks use the public API without a token. Clawd does not read local prompts, source files, terminal output, or credentials.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                Text("Claude Code and Codex", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Optional status-bridge design only; no local CLI integration is implemented. A future bridge would send coarse status events only, with explicit pairing and opt-in.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            Text(
                "Clawd for Android · Unofficial community project",
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
            )
            Spacer(Modifier.height(8.dp))
        }

        if (showOverlayExplanation) {
            AlertDialog(
                onDismissRequest = { showOverlayExplanation = false },
                title = { Text("Allow the floating pet?") },
                text = {
                    Text(
                        "Android requires special access to display Clawd above other apps. The pet starts only after you grant access, and you can stop it here or from its ongoing notification.",
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showOverlayExplanation = false
                            startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:$packageName"),
                                )
                            )
                        },
                    ) {
                        Text("Open Android settings")
                    }
                },
                dismissButton = {
                    OutlinedButton(onClick = { showOverlayExplanation = false }) {
                        Text("Not now")
                    }
                },
            )
        }

        if (showNotificationExplanation) {
            AlertDialog(
                onDismissRequest = { showNotificationExplanation = false },
                title = { Text("Allow the pet notification?") },
                text = {
                    Text(
                        "The ongoing notification provides a stop control while the pet is visible. You can also stop the pet in this screen. Android may hide foreground-service notifications if this permission is denied.",
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showNotificationExplanation = false
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        },
                    ) {
                        Text("Allow notifications")
                    }
                },
                dismissButton = {
                    OutlinedButton(
                        onClick = {
                            showNotificationExplanation = false
                            startPet()
                        },
                    ) {
                        Text("Start without")
                    }
                },
            )
        }
    }

    @Composable
    private fun Header() {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                modifier = Modifier.height(54.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
            ) {
                Text(
                    "C",
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            Column {
                Text("Clawd", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(
                    "A small companion for your Android desktop.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }

    @Composable
    private fun SettingsCard(
        title: String,
        subtitle: String,
        content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text(
                        subtitle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                content()
            }
        }
    }

    @Composable
    private fun CommitSummary(activity: GitHubActivity) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    activity.message,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.Medium,
                )
                val attribution = listOf(activity.author, activity.date).filter(String::isNotBlank).joinToString(" · ")
                if (attribution.isNotEmpty()) {
                    Text(
                        attribution,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }

    private companion object {
        const val DEFAULT_INTERVAL_MINUTES = 30
        const val DEFAULT_PET_SIZE = 104
        const val DEFAULT_REPOSITORY = "Zlaxrr/clawd-pet"
        const val MAX_INTERVAL_MINUTES = 120
        const val MAX_PET_SIZE = 148
        const val MILLIS_PER_MINUTE = 60_000L
        const val MIN_INTERVAL_MINUTES = 15
        const val MIN_PET_SIZE = 84
        const val PREFERENCE_INTERVAL = "github_interval_minutes"
        const val PREFERENCE_MONITORING = "github_monitoring"
        const val PREFERENCE_PET_SIZE = "pet_size_dp"
        const val PREFERENCE_REPOSITORY = "github_repository"
        const val PREFERENCES = "clawd_settings"
        val REPOSITORY_PATTERN = Regex("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")

        fun commitPreferenceKey(repository: String) = "last_commit_$repository"
    }
}
