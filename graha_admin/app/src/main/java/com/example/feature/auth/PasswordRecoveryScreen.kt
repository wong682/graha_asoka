package com.example.feature.auth

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.LockReset
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.auth.OtpVerificationResult
import com.example.core.auth.PasswordPolicy
import com.example.core.auth.PasswordResetRequestResult
import com.example.core.designsystem.GrahaCard
import com.example.core.designsystem.GrahaGreen
import com.example.core.designsystem.GrahaGreenDark
import com.example.core.designsystem.GrahaGreenSoft
import com.example.core.designsystem.StatusAmberBg
import com.example.core.designsystem.StatusAmberText
import com.example.core.designsystem.StatusEmeraldBg
import com.example.core.designsystem.StatusEmeraldText
import com.example.core.designsystem.StatusRedBg
import com.example.core.designsystem.StatusRedText
import com.example.core.domain.DomainResult
import kotlinx.coroutines.delay

private enum class RecoveryStep {
    REQUEST_EMAIL,
    VERIFY_OTP,
    CREATE_NEW_PASSWORD,
    SUCCESS
}

@Composable
fun PasswordRecoveryScreen(
    initialEmail: String,
    emailPlaceholder: String,
    isMockAuthMode: Boolean,
    isProviderAvailable: Boolean,
    simulatedOtpNotice: String?,
    onRequestReset: (email: String, onResult: (DomainResult<PasswordResetRequestResult>) -> Unit) -> Unit,
    onVerifyOtp: (email: String, otp: String, onResult: (DomainResult<OtpVerificationResult>) -> Unit) -> Unit,
    onResetPassword: (recoveryToken: String, newPassword: String, onResult: (DomainResult<Unit>) -> Unit) -> Unit,
    onBackToLogin: () -> Unit
) {
    var step by remember { mutableStateOf(RecoveryStep.REQUEST_EMAIL) }
    var email by remember { mutableStateOf(initialEmail) }
    var maskedEmail by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }
    var recoveryToken by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showNewPassword by remember { mutableStateOf(false) }
    var showConfirmPassword by remember { mutableStateOf(false) }
    var noticeText by remember { mutableStateOf(simulatedOtpNotice) }
    var isSimulatedOtp by remember { mutableStateOf(isMockAuthMode) }
    var resendSeconds by remember { mutableIntStateOf(0) }
    var isSubmitting by remember { mutableStateOf(false) }
    var inlineError by remember { mutableStateOf<String?>(null) }

    val focusManager = LocalFocusManager.current
    val otpFocusRequester = remember { FocusRequester() }

    BackHandler {
        when (step) {
            RecoveryStep.REQUEST_EMAIL, RecoveryStep.SUCCESS -> onBackToLogin()
            RecoveryStep.VERIFY_OTP -> {
                inlineError = null
                otpCode = ""
                step = RecoveryStep.REQUEST_EMAIL
            }
            RecoveryStep.CREATE_NEW_PASSWORD -> {
                inlineError = null
                onBackToLogin()
            }
        }
    }

    LaunchedEffect(step, resendSeconds) {
        if (step == RecoveryStep.VERIFY_OTP && resendSeconds > 0) {
            delay(1_000L)
            resendSeconds -= 1
        }
    }

    LaunchedEffect(step) {
        if (step == RecoveryStep.VERIFY_OTP) {
            delay(150L)
            runCatching { otpFocusRequester.requestFocus() }
        }
    }

    fun requestOtp(isResend: Boolean) {
        if (isSubmitting) return
        focusManager.clearFocus()
        inlineError = null
        val trimmed = email.trim()
        if (trimmed.isBlank()) {
            inlineError = "Email akun wajib diisi."
            return
        }
        isSubmitting = true
        onRequestReset(trimmed) { result ->
            isSubmitting = false
            when (result) {
                is DomainResult.Success -> {
                    maskedEmail = result.data.maskedEmail
                    resendSeconds = result.data.resendAfterSeconds
                    noticeText = result.data.noticeMessage
                    isSimulatedOtp = result.data.isSimulatedOtp
                    if (isResend) otpCode = ""
                    step = RecoveryStep.VERIFY_OTP
                }
                is DomainResult.Error -> {
                    inlineError = result.message
                }
            }
        }
    }

    fun verifyOtp() {
        if (isSubmitting) return
        focusManager.clearFocus()
        inlineError = null
        if (otpCode.length != 6) {
            inlineError = "Masukkan 6 digit kode OTP."
            return
        }
        isSubmitting = true
        onVerifyOtp(email.trim(), otpCode) { result ->
            isSubmitting = false
            when (result) {
                is DomainResult.Success -> {
                    recoveryToken = result.data.recoveryToken
                    maskedEmail = result.data.maskedEmail
                    step = RecoveryStep.CREATE_NEW_PASSWORD
                }
                is DomainResult.Error -> {
                    inlineError = result.message
                }
            }
        }
    }

    fun submitNewPassword() {
        if (isSubmitting) return
        focusManager.clearFocus()
        inlineError = null
        PasswordPolicy.validateNewPassword(newPassword)?.let {
            inlineError = it
            return
        }
        if (newPassword != confirmPassword) {
            inlineError = "Konfirmasi password baru tidak cocok."
            return
        }
        isSubmitting = true
        onResetPassword(recoveryToken, newPassword) { result ->
            isSubmitting = false
            when (result) {
                is DomainResult.Success -> {
                    recoveryToken = ""
                    newPassword = ""
                    confirmPassword = ""
                    otpCode = ""
                    step = RecoveryStep.SUCCESS
                }
                is DomainResult.Error -> {
                    inlineError = result.message
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header back row
            if (step != RecoveryStep.SUCCESS) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = {
                            if (step == RecoveryStep.VERIFY_OTP) {
                                inlineError = null
                                otpCode = ""
                                step = RecoveryStep.REQUEST_EMAIL
                            } else {
                                onBackToLogin()
                            }
                        },
                        enabled = !isSubmitting,
                        modifier = Modifier.testTag("recovery_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Kembali")
                    }
                    Text(
                        text = "Pemulihan Akun Admin",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(12.dp))
            }

            AnimatedContent(
                targetState = step,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "recovery_step_transition"
            ) { currentStep ->
                when (currentStep) {
                    RecoveryStep.REQUEST_EMAIL -> {
                        GrahaCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                StepIconHeader(
                                    icon = Icons.Outlined.LockReset,
                                    title = "Lupa Sandi?",
                                    subtitle = "Masukkan email akun admin Anda. Kami akan memproses permintaan kode OTP 6 digit untuk pemulihan sandi."
                                )

                                if (isMockAuthMode && !simulatedOtpNotice.isNullOrBlank()) {
                                    SimulationNoticeBanner(
                                        text = "Mode simulasi aktif: email tidak dikirim ke Gmail sungguhan. Setelah mengirim permintaan, gunakan kode OTP simulasi untuk pengujian."
                                    )
                                }

                                OutlinedTextField(
                                    value = email,
                                    onValueChange = {
                                        email = it
                                        inlineError = null
                                    },
                                    enabled = !isSubmitting,
                                    label = { Text("Email Akun Admin") },
                                    placeholder = { Text(emailPlaceholder) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Email,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(onDone = { requestOtp(isResend = false) }),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .semantics { contentType = ContentType.EmailAddress }
                                        .testTag("recovery_email_input")
                                )

                                inlineError?.let { ErrorBanner(it, "recovery_error_banner") }

                                Button(
                                    onClick = { requestOtp(isResend = false) },
                                    enabled = !isSubmitting && isProviderAvailable,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("recovery_send_otp_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = GrahaGreen)
                                ) {
                                    if (isSubmitting) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = Color.White,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(Modifier.size(10.dp))
                                        Text("Memproses...", fontWeight = FontWeight.SemiBold)
                                    } else {
                                        Text("Kirim Kode OTP", fontWeight = FontWeight.SemiBold)
                                    }
                                }

                                TextButton(
                                    onClick = onBackToLogin,
                                    enabled = !isSubmitting,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("recovery_back_to_login_button")
                                ) {
                                    Text("Kembali ke Login")
                                }
                            }
                        }
                    }

                    RecoveryStep.VERIFY_OTP -> {
                        GrahaCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                StepIconHeader(
                                    icon = Icons.Outlined.MarkEmailRead,
                                    title = "Verifikasi Email",
                                    subtitle = "Masukkan kode OTP 6 digit untuk akun $maskedEmail. Kode berlaku selama 5 menit dan hanya dapat digunakan satu kali."
                                )

                                if (isSimulatedOtp && !noticeText.isNullOrBlank()) {
                                    SimulationNoticeBanner(text = noticeText.orEmpty())
                                }

                                OtpCodeInputRow(
                                    value = otpCode,
                                    enabled = !isSubmitting,
                                    focusRequester = otpFocusRequester,
                                    onValueChange = { raw ->
                                        val digitsOnly = raw.filter(Char::isDigit).take(6)
                                        otpCode = digitsOnly
                                        inlineError = null
                                    },
                                    onDone = { verifyOtp() }
                                )

                                Text(
                                    text = "Mendukung tempel (paste) langsung 6 digit kode OTP.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                inlineError?.let { ErrorBanner(it, "recovery_otp_error_banner") }

                                Button(
                                    onClick = { verifyOtp() },
                                    enabled = !isSubmitting && otpCode.length == 6,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("recovery_verify_otp_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = GrahaGreen)
                                ) {
                                    if (isSubmitting) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = Color.White,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(Modifier.size(10.dp))
                                        Text("Memverifikasi...", fontWeight = FontWeight.SemiBold)
                                    } else {
                                        Text("Verifikasi", fontWeight = FontWeight.SemiBold)
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    if (resendSeconds > 0) {
                                        Text(
                                            text = "Kirim ulang kode dalam ${resendSeconds} detik",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(vertical = 12.dp)
                                        )
                                    } else {
                                        TextButton(
                                            onClick = { requestOtp(isResend = true) },
                                            enabled = !isSubmitting,
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("recovery_resend_otp_button")
                                        ) {
                                            Text("Kirim Ulang Kode", fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    RecoveryStep.CREATE_NEW_PASSWORD -> {
                        val policyStatus = remember(newPassword, confirmPassword) {
                            PasswordPolicy.evaluate(newPassword, confirmPassword)
                        }
                        GrahaCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                StepIconHeader(
                                    icon = Icons.Outlined.Password,
                                    title = "Buat Password Baru",
                                    subtitle = "Identitas untuk $maskedEmail terverifikasi. Buat password baru yang kuat untuk mengamankan akun admin."
                                )

                                OutlinedTextField(
                                    value = newPassword,
                                    onValueChange = {
                                        newPassword = it
                                        inlineError = null
                                    },
                                    enabled = !isSubmitting,
                                    label = { Text("Password Baru") },
                                    singleLine = true,
                                    visualTransformation = if (showNewPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Next
                                    ),
                                    trailingIcon = {
                                        IconButton(
                                            onClick = { showNewPassword = !showNewPassword },
                                            modifier = Modifier.testTag("recovery_toggle_new_password")
                                        ) {
                                            Icon(
                                                imageVector = if (showNewPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                                contentDescription = if (showNewPassword) "Sembunyikan password baru" else "Tampilkan password baru"
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .semantics { contentType = ContentType.NewPassword }
                                        .testTag("recovery_new_password_input")
                                )

                                OutlinedTextField(
                                    value = confirmPassword,
                                    onValueChange = {
                                        confirmPassword = it
                                        inlineError = null
                                    },
                                    enabled = !isSubmitting,
                                    label = { Text("Konfirmasi Password Baru") },
                                    singleLine = true,
                                    visualTransformation = if (showConfirmPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(onDone = { submitNewPassword() }),
                                    trailingIcon = {
                                        IconButton(
                                            onClick = { showConfirmPassword = !showConfirmPassword },
                                            modifier = Modifier.testTag("recovery_toggle_confirm_password")
                                        ) {
                                            Icon(
                                                imageVector = if (showConfirmPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                                contentDescription = if (showConfirmPassword) "Sembunyikan konfirmasi password" else "Tampilkan konfirmasi password"
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .semantics { contentType = ContentType.NewPassword }
                                        .testTag("recovery_confirm_password_input")
                                )

                                PasswordRequirementList(
                                    status = policyStatus,
                                    includeDifferentFromCurrent = false
                                )

                                inlineError?.let { ErrorBanner(it, "recovery_reset_error_banner") }

                                Button(
                                    onClick = { submitNewPassword() },
                                    enabled = !isSubmitting && policyStatus.isStrongEnough && policyStatus.matchesConfirmation,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("recovery_reset_password_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = GrahaGreen)
                                ) {
                                    if (isSubmitting) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = Color.White,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(Modifier.size(10.dp))
                                        Text("Menyimpan...", fontWeight = FontWeight.SemiBold)
                                    } else {
                                        Text("Reset Password", fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }

                    RecoveryStep.SUCCESS -> {
                        GrahaCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(StatusEmeraldBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = null,
                                        tint = StatusEmeraldText,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                                Text(
                                    text = "Password Berhasil Diperbarui",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Password lama Anda tidak lagi dapat digunakan dan sesi pemulihan telah diakhiri. Silakan masuk kembali menggunakan password baru.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                if (isMockAuthMode) {
                                    SimulationNoticeBanner(
                                        text = "Mode simulasi: perubahan password disimpan sebagai verifier hash di perangkat ini (bukan password mentah) dan tidak tersinkron ke perangkat lain."
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Button(
                                    onClick = onBackToLogin,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("recovery_done_login_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = GrahaGreen)
                                ) {
                                    Text("Kembali ke Login", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun StepIconHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(GrahaGreenSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = GrahaGreenDark, modifier = Modifier.size(24.dp))
        }
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SimulationNoticeBanner(text: String) {
    Surface(
        color = StatusAmberBg,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("recovery_simulation_notice")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Science,
                contentDescription = null,
                tint = StatusAmberText,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = StatusAmberText
            )
        }
    }
}

@Composable
private fun ErrorBanner(message: String, testTag: String) {
    Surface(
        color = StatusRedBg,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = StatusRedText,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = message,
                color = StatusRedText,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun OtpCodeInputRow(
    value: String,
    enabled: Boolean,
    focusRequester: FocusRequester,
    onValueChange: (String) -> Unit,
    onDone: () -> Unit
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.NumberPassword,
            imeAction = ImeAction.Done
        ),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        cursorBrush = SolidColor(Color.Transparent),
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .testTag("recovery_otp_input"),
        decorationBox = { _ ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                repeat(6) { index ->
                    val char = value.getOrNull(index)?.toString().orEmpty()
                    val isFocused = index == value.length || (index == 5 && value.length == 6)
                    val borderColor = when {
                        isFocused -> GrahaGreen
                        char.isNotEmpty() -> GrahaGreenDark.copy(alpha = 0.45f)
                        else -> MaterialTheme.colorScheme.outlineVariant
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(
                                width = if (isFocused) 2.dp else 1.dp,
                                color = borderColor,
                                shape = RoundedCornerShape(12.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = char,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    )
}
