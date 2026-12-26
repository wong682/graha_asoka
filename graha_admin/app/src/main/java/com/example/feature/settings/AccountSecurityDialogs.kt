package com.example.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalAutofillManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.auth.EmailUpdateResult
import com.example.core.auth.PasswordPolicy
import com.example.core.designsystem.StatusAmberBg
import com.example.core.designsystem.StatusAmberText
import com.example.core.designsystem.StatusRedBg
import com.example.core.designsystem.StatusRedText
import com.example.core.domain.DomainResult
import com.example.feature.auth.PasswordRequirementList

@Composable
fun ChangeEmailDialog(
    currentEmail: String,
    isMockAuthMode: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        newEmail: String,
        currentPassword: String,
        onResult: (DomainResult<EmailUpdateResult>) -> Unit
    ) -> Unit
) {
    var newEmail by remember { mutableStateOf("") }
    var confirmEmail by remember { mutableStateOf("") }
    var currentPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val autofillManager = LocalAutofillManager.current

    fun validateAndSubmit() {
        if (isSubmitting) return
        val normalizedNew = newEmail.trim().lowercase()
        val normalizedConfirm = confirmEmail.trim().lowercase()
        val normalizedCurrent = currentEmail.trim().lowercase()
        val emailRegex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

        when {
            normalizedNew.isBlank() -> {
                errorMessage = "Email baru wajib diisi."
                return
            }
            !emailRegex.matches(normalizedNew) -> {
                errorMessage = "Format email baru tidak valid."
                return
            }
            normalizedNew == normalizedCurrent -> {
                errorMessage = "Email baru tidak boleh sama dengan email saat ini."
                return
            }
            normalizedNew != normalizedConfirm -> {
                errorMessage = "Konfirmasi email baru tidak cocok."
                return
            }
            currentPassword.isEmpty() -> {
                errorMessage = "Password saat ini wajib diisi."
                return
            }
        }

        isSubmitting = true
        errorMessage = null
        onSubmit(normalizedNew, currentPassword) { result ->
            isSubmitting = false
            when (result) {
                is DomainResult.Success -> {
                    autofillManager?.commit()
                    onDismiss()
                }
                is DomainResult.Error -> {
                    errorMessage = result.message
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = { Text("Ganti Email Akun") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Mengganti email login pada akun admin yang sama. Data profil, booking, order, nota, laporan, dan pengaturan GOR tetap dipertahankan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (isMockAuthMode) {
                    Surface(
                        color = StatusAmberBg,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Outlined.Science, null, tint = StatusAmberText, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Mode simulasi: verifikasi email disimulasikan lokal. Setelah disimpan, email baru langsung menjadi identifier login di perangkat ini.",
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusAmberText
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = currentEmail,
                    onValueChange = {},
                    enabled = false,
                    label = { Text("Email Saat Ini") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = newEmail,
                    onValueChange = { newEmail = it; errorMessage = null },
                    enabled = !isSubmitting,
                    label = { Text("Email Baru") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentType = ContentType.EmailAddress }
                        .testTag("change_email_new_input")
                )

                OutlinedTextField(
                    value = confirmEmail,
                    onValueChange = { confirmEmail = it; errorMessage = null },
                    enabled = !isSubmitting,
                    label = { Text("Konfirmasi Email Baru") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("change_email_confirm_input")
                )

                OutlinedTextField(
                    value = currentPassword,
                    onValueChange = { currentPassword = it; errorMessage = null },
                    enabled = !isSubmitting,
                    label = { Text("Password Saat Ini") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    trailingIcon = {
                        IconButton(
                            onClick = { showPassword = !showPassword },
                            modifier = Modifier.testTag("change_email_toggle_password")
                        ) {
                            Icon(
                                imageVector = if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (showPassword) "Sembunyikan password" else "Tampilkan password"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentType = ContentType.Password }
                        .testTag("change_email_password_input")
                )

                errorMessage?.let { err ->
                    DialogErrorBanner(err, "change_email_error_banner")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { validateAndSubmit() },
                enabled = !isSubmitting,
                modifier = Modifier.testTag("change_email_save_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                    Spacer(Modifier.size(6.dp))
                    Text("Menyimpan...")
                } else {
                    Text("Simpan Perubahan")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text("Batal")
            }
        }
    )
}

@Composable
fun ChangePasswordDialog(
    isMockAuthMode: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        currentPassword: String,
        newPassword: String,
        onResult: (DomainResult<Unit>) -> Unit
    ) -> Unit
) {
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showCurrent by remember { mutableStateOf(false) }
    var showNew by remember { mutableStateOf(false) }
    var showConfirm by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val autofillManager = LocalAutofillManager.current
    val policy = remember(currentPassword, newPassword, confirmPassword) {
        PasswordPolicy.evaluate(newPassword, confirmPassword, currentPassword)
    }

    fun validateAndSubmit() {
        if (isSubmitting) return
        if (currentPassword.isEmpty()) {
            errorMessage = "Password saat ini wajib diisi."
            return
        }
        PasswordPolicy.validateNewPassword(newPassword, currentPassword)?.let {
            errorMessage = it
            return
        }
        if (newPassword != confirmPassword) {
            errorMessage = "Konfirmasi password baru tidak cocok."
            return
        }

        isSubmitting = true
        errorMessage = null
        onSubmit(currentPassword, newPassword) { result ->
            isSubmitting = false
            when (result) {
                is DomainResult.Success -> {
                    autofillManager?.commit()
                    onDismiss()
                }
                is DomainResult.Error -> {
                    errorMessage = result.message
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = { Text("Ganti Password") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Setelah password diubah, sesi aktif akan diakhiri dan Anda diminta masuk kembali menggunakan password baru.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (isMockAuthMode) {
                    Surface(
                        color = StatusAmberBg,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Outlined.Science, null, tint = StatusAmberText, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Mode simulasi: verifier hash PBKDF2 disimpan lokal di perangkat ini tanpa password mentah.",
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusAmberText
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = currentPassword,
                    onValueChange = { currentPassword = it; errorMessage = null },
                    enabled = !isSubmitting,
                    label = { Text("Password Saat Ini") },
                    singleLine = true,
                    visualTransformation = if (showCurrent) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Next
                    ),
                    trailingIcon = {
                        IconButton(
                            onClick = { showCurrent = !showCurrent },
                            modifier = Modifier.testTag("change_pwd_toggle_current")
                        ) {
                            Icon(
                                imageVector = if (showCurrent) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (showCurrent) "Sembunyikan password saat ini" else "Tampilkan password saat ini"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentType = ContentType.Password }
                        .testTag("change_pwd_current_input")
                )

                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it; errorMessage = null },
                    enabled = !isSubmitting,
                    label = { Text("Password Baru") },
                    singleLine = true,
                    visualTransformation = if (showNew) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Next
                    ),
                    trailingIcon = {
                        IconButton(
                            onClick = { showNew = !showNew },
                            modifier = Modifier.testTag("change_pwd_toggle_new")
                        ) {
                            Icon(
                                imageVector = if (showNew) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (showNew) "Sembunyikan password baru" else "Tampilkan password baru"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentType = ContentType.NewPassword }
                        .testTag("change_pwd_new_input")
                )

                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it; errorMessage = null },
                    enabled = !isSubmitting,
                    label = { Text("Konfirmasi Password Baru") },
                    singleLine = true,
                    visualTransformation = if (showConfirm) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    trailingIcon = {
                        IconButton(
                            onClick = { showConfirm = !showConfirm },
                            modifier = Modifier.testTag("change_pwd_toggle_confirm")
                        ) {
                            Icon(
                                imageVector = if (showConfirm) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (showConfirm) "Sembunyikan konfirmasi password" else "Tampilkan konfirmasi password"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentType = ContentType.NewPassword }
                        .testTag("change_pwd_confirm_input")
                )

                PasswordRequirementList(
                    status = policy,
                    includeDifferentFromCurrent = true
                )

                errorMessage?.let { err ->
                    DialogErrorBanner(err, "change_pwd_error_banner")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { validateAndSubmit() },
                enabled = !isSubmitting && policy.isStrongEnough && policy.matchesConfirmation && policy.differentFromCurrent,
                modifier = Modifier.testTag("change_pwd_save_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                    Spacer(Modifier.size(6.dp))
                    Text("Menyimpan...")
                } else {
                    Text("Simpan Password")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text("Batal")
            }
        }
    )
}

@Composable
private fun DialogErrorBanner(message: String, testTag: String) {
    Surface(
        color = StatusRedBg,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Outlined.ErrorOutline, null, tint = StatusRedText, modifier = Modifier.size(16.dp))
            Text(message, color = StatusRedText, style = MaterialTheme.typography.bodySmall)
        }
    }
}
