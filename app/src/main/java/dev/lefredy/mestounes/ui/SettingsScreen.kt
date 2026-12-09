package dev.lefredy.mestounes.ui

import dev.lefredy.mestounes.ui.icons.Icons
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.lefredy.mestounes.modules.validateServerAddress
import dev.lefredy.mestounes.modules.validateStorageLocation
import dev.lefredy.mestounes.storage.QueueBehavior
import dev.lefredy.mestounes.storage.SettingsPreferences
import dev.lefredy.mestounes.storage.ThemeMode
import dev.lefredy.mestounes.ui.theme.PremierKotlinAppTheme

@Composable
fun SettingsScreen(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    isLoggedIn: Boolean = false,
    username: String? = null,
    onThemeModeChange: (ThemeMode) -> Unit = {},
    onLoginClick: () -> Unit = {},
    onSignInClick: () -> Unit = {},
    onLogoutClick: () -> Unit = {},
    onBack: () -> Unit = {},
) {
    val context = LocalContext.current
    val preferences = remember(context) { SettingsPreferences(context) }

    var serverAddress by remember { mutableStateOf(preferences.getServerAddress()) }
    var storageLocation by remember { mutableStateOf(preferences.getStorageLocation()) }
    var queueBehavior by remember { mutableStateOf(preferences.getQueueBehavior()) }
    var wifiOnlySync by remember { mutableStateOf(preferences.isWifiOnlySync()) }

    SettingsScreenContent(
        serverAddress = serverAddress,
        storageLocation = storageLocation,
        themeMode = themeMode,
        queueBehavior = queueBehavior,
        wifiOnlySync = wifiOnlySync,
        isLoggedIn = isLoggedIn,
        username = username,
        onServerAddressChange = {
            serverAddress = it
            preferences.setServerAddress(it)
        },
        onStorageLocationChange = {
            storageLocation = it
            preferences.setStorageLocation(it)
        },
        onThemeModeChange = {
            preferences.setThemeMode(it)
            onThemeModeChange(it)
        },
        onQueueBehaviorChange = {
            queueBehavior = it
            preferences.setQueueBehavior(it)
        },
        onWifiOnlySyncChange = {
            wifiOnlySync = it
            preferences.setWifiOnlySync(it)
        },
        onLoginClick = onLoginClick,
        onSignInClick = onSignInClick,
        onLogoutClick = onLogoutClick,
        onBack = onBack,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreenContent(
    serverAddress: String,
    storageLocation: String,
    themeMode: ThemeMode,
    queueBehavior: QueueBehavior,
    wifiOnlySync: Boolean,
    isLoggedIn: Boolean,
    username: String? = null,
    onServerAddressChange: (String) -> Unit = {},
    onStorageLocationChange: (String) -> Unit = {},
    onThemeModeChange: (ThemeMode) -> Unit = {},
    onQueueBehaviorChange: (QueueBehavior) -> Unit = {},
    onWifiOnlySyncChange: (Boolean) -> Unit = {},
    onLoginClick: () -> Unit = {},
    onSignInClick: () -> Unit = {},
    onLogoutClick: () -> Unit = {},
    onBack: () -> Unit = {},
) {
    var showServerDialog by remember { mutableStateOf(false) }
    var showStorageDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showQueueDialog by remember { mutableStateOf(false) }

//    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        TopAppBar(
            windowInsets = WindowInsets(0),
            title = {
                Text(
                    text = "Settings",
                    fontWeight = FontWeight.SemiBold,
                )
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icons.ArrowBack()
                }
            },
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            SettingsSection(title = "Connection & Sync") {
                SettingsRow(
                    title = "Library location",
                    subtitle = storageLocation,
                    onClick = { showStorageDialog = true },
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp))
                SettingsRow(
                    title = "Server address",
                    subtitle = serverAddress,
                    onClick = { showServerDialog = true },
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp))
                SettingsSwitchRow(
                    title = "Sync on Wi-Fi only",
                    subtitle = "Avoid downloading tracks over mobile data",
                    checked = wifiOnlySync,
                    onCheckedChange = onWifiOnlySyncChange,
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            SettingsSection(title = "Appearance & Playback") {
                SettingsRow(
                    title = "Theme",
                    subtitle = themeMode.label,
                    onClick = { showThemeDialog = true },
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp))
                SettingsRow(
                    title = "Queue behavior",
                    subtitle = queueBehavior.label,
                    onClick = { showQueueDialog = true },
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            SettingsSection(title = "Account") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    Text(
                        text = when {
                            isLoggedIn && !username.isNullOrBlank() -> "Signed in as $username"
                            isLoggedIn -> "Connected to server"
                            else -> "Not signed in"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    if (isLoggedIn) {
                        OutlinedButton(
                            onClick = onLogoutClick,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Log out")
                        }
                    } else {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = onLoginClick,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Log in")
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            OutlinedButton(
                                onClick = onSignInClick,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Sign up")
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(88.dp))
        }
    }

    if (showServerDialog) {
        ServerAddressDialog(
            currentAddress = serverAddress,
            onDismiss = { showServerDialog = false },
            onConfirm = { newAddress ->
                onServerAddressChange(newAddress)
                showServerDialog = false
            },
        )
    }

    if (showStorageDialog) {
        StorageLocationDialog(
            currentLocation = storageLocation,
            onDismiss = { showStorageDialog = false },
            onConfirm = { newLocation ->
                onStorageLocationChange(newLocation)
                showStorageDialog = false
            },
        )
    }

    if (showThemeDialog) {
        OptionPickerDialog(
            title = "Choose theme",
            options = ThemeMode.entries,
            selected = themeMode,
            labelOf = { it.label },
            onSelect = {
                onThemeModeChange(it)
                showThemeDialog = false
            },
            onDismiss = { showThemeDialog = false },
        )
    }

    if (showQueueDialog) {
        OptionPickerDialog(
            title = "Queue behavior",
            options = QueueBehavior.entries,
            selected = queueBehavior,
            labelOf = { it.label },
            onSelect = {
                onQueueBehaviorChange(it)
                showQueueDialog = false
            },
            onDismiss = { showQueueDialog = false },
        )
    }
}

@Composable
private fun ServerAddressDialog(
    currentAddress: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember { mutableStateOf(currentAddress) }
    val validationError = if (text.isBlank()) null else validateServerAddress(text).exceptionOrNull()?.message

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Server address") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("URL") },
                singleLine = true,
                isError = validationError != null,
                supportingText = validationError?.let { msg -> { Text(msg) } },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(text.trim()) },
                enabled = text.isNotBlank() && validationError == null,
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun StorageLocationDialog(
    currentLocation: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember { mutableStateOf(currentLocation) }
    val validationError = if (text.isBlank()) null else validateStorageLocation(text).exceptionOrNull()?.message

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Storage Location") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Path") },
                singleLine = true,
                isError = validationError != null,
                supportingText = validationError?.let { msg -> { Text(msg) } },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(text.trim()) },
                enabled = text.isNotBlank() && validationError == null,
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun <T> OptionPickerDialog(
    title: String,
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelect(option) }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = option == selected,
                            onClick = { onSelect(option) },
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = labelOf(option),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}

@Composable
fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow),
        ) {
            content()
        }
    }
}

@Composable
fun SettingsRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Preview(showBackground = true)
@Composable
fun SettingsScreenPreview() {
    PremierKotlinAppTheme {
        SettingsScreenContent(
            serverAddress = SettingsPreferences.DEFAULT_SERVER_ADDRESS,
            storageLocation = SettingsPreferences.DEFAULT_STORAGE_LOCATION,
            themeMode = ThemeMode.SYSTEM,
            queueBehavior = QueueBehavior.REPLACE,
            wifiOnlySync = true,
            isLoggedIn = false,
        )
    }
}

@Preview(showBackground = true)
@Composable
fun SettingsScreenLoggedInPreview() {
    PremierKotlinAppTheme {
        SettingsScreenContent(
            serverAddress = SettingsPreferences.DEFAULT_SERVER_ADDRESS,
            storageLocation = SettingsPreferences.DEFAULT_STORAGE_LOCATION,
            themeMode = ThemeMode.SYSTEM,
            queueBehavior = QueueBehavior.REPLACE,
            wifiOnlySync = true,
            isLoggedIn = true,
        )
    }
}
