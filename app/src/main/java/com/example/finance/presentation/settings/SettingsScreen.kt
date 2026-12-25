package com.example.finance.presentation.settings

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.finance.R
import com.example.finance.data.preferences.AppPreferences
import com.example.finance.presentation.components.GradientHeroCard
import com.example.finance.presentation.components.ModernCard
import com.example.finance.presentation.components.StaggeredItem
import com.example.finance.presentation.theme.FinTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        StaggeredItem(index = 0) {
            ProfileHeader(profileName = state.profileName)
        }

        // ── Appearance section ─────────────────────────────────────────────
        StaggeredItem(index = 1) {
            SettingsSection(stringResource(R.string.settings_appearance), Icons.Filled.Palette) {
                Text(
                    stringResource(R.string.settings_theme),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ThemeChip(
                        label = stringResource(R.string.settings_theme_dark),
                        icon = Icons.Filled.DarkMode,
                        selected = state.themeMode == AppPreferences.THEME_DARK,
                        onClick = { viewModel.setThemeMode(AppPreferences.THEME_DARK) }
                    )
                    ThemeChip(
                        label = stringResource(R.string.settings_theme_light),
                        icon = Icons.Filled.LightMode,
                        selected = state.themeMode == AppPreferences.THEME_LIGHT,
                        onClick = { viewModel.setThemeMode(AppPreferences.THEME_LIGHT) }
                    )
                }
            }
        }

        // ── Language section ───────────────────────────────────────────────
        StaggeredItem(index = 2) {
            SettingsSection(stringResource(R.string.settings_language), Icons.Filled.Language) {
                val languages = listOf(
                    LANG_SYSTEM to stringResource(R.string.settings_lang_system),
                    LANG_EN     to stringResource(R.string.settings_lang_english),
                    LANG_ES     to stringResource(R.string.settings_lang_spanish)
                )
                languages.forEach { (code, label) ->
                    LangRadioRow(
                        label = label,
                        selected = state.language == code,
                        onClick = { viewModel.setLanguage(code) }
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = state.translateContent,
                            role = Role.Switch,
                            onValueChange = { viewModel.setTranslateContent(it) }
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(stringResource(R.string.settings_translate_content), modifier = Modifier.weight(1f))
                    Switch(checked = state.translateContent, onCheckedChange = null)
                }
                Text(
                    stringResource(R.string.settings_translate_content_help),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val uriHandler = LocalUriHandler.current
                val translateUrl = stringResource(R.string.translation_service_url)
                TextButton(onClick = { runCatching { uriHandler.openUri(translateUrl) } }) {
                    Text(stringResource(R.string.settings_translation_service_link))
                }
                Text(
                    stringResource(R.string.translation_disclaimer),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // ── Bank notifications ────────────────────────────────────────────
        StaggeredItem(index = 3) {
            BankCaptureSection(
                enabled = state.bankCapture,
                onEnabledChange = viewModel::setBankCapture
            )
        }

        // ── Sync section ──────────────────────────────────────────────────
        StaggeredItem(index = 3) {
            SettingsSection(stringResource(R.string.settings_sync), Icons.Filled.Sync) {
                val syncLabel = when {
                    state.lastSyncAt != null -> stringResource(
                        R.string.settings_last_sync,
                        SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault())
                            .format(Date(state.lastSyncAt!!))
                    )
                    else -> stringResource(R.string.settings_sync_never)
                }
                Text(
                    syncLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                state.lastSyncResult?.let { result ->
                    Spacer(Modifier.height(4.dp))
                    if (result.hasErrors) {
                        result.errors.forEach { error ->
                            Text(
                                error,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    } else {
                        Text(
                            stringResource(R.string.settings_sync_success)
                                    + " (pushed: ${result.pushed}, pulled: ${result.pulled})",
                            style = MaterialTheme.typography.bodySmall,
                            color = FinTheme.colors.income
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = { viewModel.syncNow() },
                    enabled = !state.isSyncing,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SyncIcon(isSyncing = state.isSyncing)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (state.isSyncing) stringResource(R.string.settings_syncing)
                        else stringResource(R.string.settings_sync_now)
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileHeader(profileName: String?) {
    GradientHeroCard(modifier = Modifier.fillMaxWidth(), brush = FinTheme.gradients.hero) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                if (profileName != null) {
                    Text(
                        text = profileName.first().toString(),
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Black
                    )
                } else {
                    Icon(
                        Icons.Filled.Person,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Column {
                Text(
                    text = profileName ?: stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.75f)
                )
            }
        }
    }
}

@Composable
private fun SyncIcon(isSyncing: Boolean) {
    if (isSyncing) {
        val transition = rememberInfiniteTransition(label = "syncSpin")
        val angle by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "syncAngle"
        )
        Icon(
            Icons.Filled.Sync, null,
            modifier = Modifier
                .size(18.dp)
                .graphicsLayer { rotationZ = -angle }
        )
    } else {
        Icon(Icons.Filled.Sync, null, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun SettingsSection(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {
    ModernCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerHigh)
            content()
        }
    }
}

@Composable
private fun ThemeChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = { Icon(icon, null, modifier = Modifier.size(16.dp)) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
    )
}

@Composable
private fun LangRadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.primary)
        )
    }
}

@Composable
private fun BankCaptureSection(enabled: Boolean, onEnabledChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasAccess by remember { mutableStateOf(notificationAccessGranted(context)) }

    // Se vuelve a revisar al regresar de los ajustes de Android.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) hasAccess = notificationAccessGranted(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    SettingsSection(stringResource(R.string.bank_settings_title), Icons.Filled.Sync) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(value = enabled, role = Role.Switch, onValueChange = onEnabledChange),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(stringResource(R.string.bank_settings_switch), modifier = Modifier.weight(1f))
            Switch(checked = enabled, onCheckedChange = null)
        }
        Text(
            stringResource(R.string.bank_settings_help),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (enabled && !hasAccess) {
            Text(
                stringResource(R.string.bank_settings_needs_access),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
        if (!hasAccess) {
            TextButton(onClick = {
                context.startActivity(
                    Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }) { Text(stringResource(R.string.bank_settings_grant_access)) }
        } else {
            Text(
                stringResource(R.string.bank_settings_access_granted),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun notificationAccessGranted(context: Context): Boolean =
    NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
