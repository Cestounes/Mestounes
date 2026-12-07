package dev.lefredy.mestounes.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

enum class AuthDialogMode {
    LOGIN,
    SIGN_UP,
}

@Composable
fun AuthDialog(
    initialMode: AuthDialogMode,
    serverAddress: String,
    onDismiss: () -> Unit,
    onLogin: suspend (String, String) -> Result<*>,
    onSignUp: suspend (String, String) -> Result<*>,
) {
    var mode by remember(initialMode) { mutableStateOf(initialMode) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val submit: () -> Unit = {
        if (!isLoading) {
            if (mode == AuthDialogMode.SIGN_UP && password != confirmPassword) {
                errorMessage = "Passwords do not match."
            } else {
                isLoading = true
                errorMessage = null
                scope.launch {
                    val result = if (mode == AuthDialogMode.LOGIN) {
                        onLogin(username, password)
                    } else {
                        onSignUp(username, password)
                    }
                    isLoading = false
                    if (result.isSuccess) {
                        onDismiss()
                    } else {
                        errorMessage = result.exceptionOrNull()?.message ?: "Authentication failed."
                    }
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        title = {
            Text(text = if (mode == AuthDialogMode.LOGIN) "Log in" else "Create account")
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Server: $serverAddress",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = username,
                    onValueChange = {
                        username = it
                        errorMessage = null
                    },
                    label = { Text("Username") },
                    singleLine = true,
                    enabled = !isLoading,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        errorMessage = null
                    },
                    label = { Text("Password") },
                    singleLine = true,
                    enabled = !isLoading,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = if (mode == AuthDialogMode.SIGN_UP) ImeAction.Next else ImeAction.Done,
                    ),
                    keyboardActions = if (mode == AuthDialogMode.LOGIN) {
                        KeyboardActions(onDone = { submit() })
                    } else {
                        KeyboardActions.Default
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (mode == AuthDialogMode.SIGN_UP) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = {
                            confirmPassword = it
                            errorMessage = null
                        },
                        label = { Text("Confirm password") },
                        singleLine = true,
                        enabled = !isLoading,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                errorMessage?.let { message ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                TextButton(
                    onClick = {
                        mode = if (mode == AuthDialogMode.LOGIN) {
                            AuthDialogMode.SIGN_UP
                        } else {
                            AuthDialogMode.LOGIN
                        }
                        password = ""
                        confirmPassword = ""
                        errorMessage = null
                    },
                    enabled = !isLoading,
                ) {
                    Text(
                        text = if (mode == AuthDialogMode.LOGIN) {
                            "Need an account? Sign up"
                        } else {
                            "Already have an account? Log in"
                        }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = submit,
                enabled = !isLoading && username.isNotBlank() && password.isNotEmpty() &&
                    (mode == AuthDialogMode.LOGIN || confirmPassword.isNotEmpty()),
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Text(if (mode == AuthDialogMode.LOGIN) "Log in" else "Sign up")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isLoading,
            ) {
                Text("Cancel")
            }
        },
    )
}
