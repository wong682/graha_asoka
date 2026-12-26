package com.example.core.auth

/**
 * Shared password policy validation used by both Change Password and Reset Password.
 * Enforces the same rules in UI indicators and AuthService implementations.
 */
object PasswordPolicy {
    const val MIN_LENGTH = 8

    private val COMMON_PASSWORDS = setOf(
        "admin123",
        "admin1234",
        "password",
        "password1",
        "password123",
        "12345678",
        "123456789",
        "1234567890",
        "00000000",
        "11111111",
        "qwerty123",
        "qwertyui",
        "letmein1",
        "letmein123",
        "welcome1",
        "welcome123",
        "graha123",
        "grahaasoka",
        "grahaadmin",
        "asoka123",
        "badminton",
        "badminton1",
        "abcdef12",
        "abc12345"
    )

    data class Status(
        val minLengthMet: Boolean,
        val notCommonMet: Boolean,
        val hasLetterAndNumber: Boolean,
        val matchesConfirmation: Boolean,
        val differentFromCurrent: Boolean
    ) {
        val isStrongEnough: Boolean
            get() = minLengthMet && notCommonMet && hasLetterAndNumber
    }

    fun evaluate(
        newPassword: String,
        confirmPassword: String,
        currentPassword: String? = null
    ): Status {
        val minLength = newPassword.length >= MIN_LENGTH
        val lower = newPassword.lowercase()
        val isRepeatedChar = newPassword.isNotEmpty() && newPassword.all { it == newPassword[0] }
        val notCommon = newPassword.isNotEmpty() && lower !in COMMON_PASSWORDS && !isRepeatedChar
        val hasLetterAndNumber = newPassword.any { it.isLetter() } && newPassword.any { it.isDigit() }
        val matches = confirmPassword.isNotEmpty() && newPassword == confirmPassword
        val different = currentPassword == null || (newPassword.isNotEmpty() && newPassword != currentPassword)
        return Status(
            minLengthMet = minLength,
            notCommonMet = notCommon,
            hasLetterAndNumber = hasLetterAndNumber,
            matchesConfirmation = matches,
            differentFromCurrent = different
        )
    }

    /** Returns null when [newPassword] satisfies policy, or a clear Indonesian error message. */
    fun validateNewPassword(newPassword: String, currentPassword: String? = null): String? {
        if (newPassword.isEmpty()) return "Password baru wajib diisi."
        if (newPassword.length < MIN_LENGTH) return "Password baru minimal $MIN_LENGTH karakter."
        if (currentPassword != null && newPassword == currentPassword) {
            return "Password baru tidak boleh sama dengan password saat ini."
        }
        val lower = newPassword.lowercase()
        if (lower in COMMON_PASSWORDS || newPassword.all { it == newPassword[0] }) {
            return "Password terlalu umum atau mudah ditebak. Gunakan kombinasi yang lebih kuat."
        }
        if (!newPassword.any { it.isLetter() } || !newPassword.any { it.isDigit() }) {
            return "Password baru harus mengandung kombinasi huruf dan angka."
        }
        return null
    }
}

/** Masks an email address for OTP verification display, e.g. h***@gmail.com. */
fun maskEmailForDisplay(email: String): String {
    val clean = email.trim()
    val at = clean.indexOf('@')
    if (at <= 0 || at >= clean.length - 1) return clean
    val local = clean.substring(0, at)
    val domain = clean.substring(at)
    val visible = if (local.length <= 2) local.take(1) else local.take(2)
    return "$visible***$domain"
}
