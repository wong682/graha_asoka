package com.example.core.domain

/**
 * Strict Indonesian WhatsApp mobile number validator and E.164 normalizer.
 *
 * Accepted inputs: 085230012179, 6285230012179, +6285230012179, with optional
 * spaces, hyphens, or parentheses.
 * Normalized E.164 output: +6285230012179.
 * wa.me output digits: 6285230012179 (no leading '+').
 */
object IndonesianPhoneValidator {
    const val OFFICIAL_DEFAULT_LOCAL = "085230012179"
    const val OFFICIAL_DEFAULT_E164 = "+6285230012179"

    private val allowedCharsRegex = Regex("^[0-9+\\-\\s()]+$")
    private val indonesianMobileRegex = Regex("^628[1-357-9][0-9]{7,10}$")

    sealed interface ValidationResult {
        data class Valid(val e164: String, val waDigits: String) : ValidationResult
        data class Invalid(val message: String) : ValidationResult
    }

    /** Trim and collapse extra formatting while preserving only allowed characters for checking. */
    fun sanitizeInput(raw: String): String = raw.trim()

    /** Returns normalized digits starting with 62 (without '+') if structurally convertible, or null. */
    fun toWaDigitsOrNull(raw: String): String? {
        return when (val result = validate(raw)) {
            is ValidationResult.Valid -> result.waDigits
            is ValidationResult.Invalid -> null
        }
    }

    /** Returns E.164 (+628...) if valid, or null. */
    fun normalizeToE164OrNull(raw: String): String? {
        return when (val result = validate(raw)) {
            is ValidationResult.Valid -> result.e164
            is ValidationResult.Invalid -> null
        }
    }

    /** Validate an Indonesian WhatsApp mobile number strictly. */
    fun validate(raw: String, required: Boolean = true): ValidationResult {
        val cleaned = sanitizeInput(raw)
        if (cleaned.isEmpty()) {
            return if (required) {
                ValidationResult.Invalid("Nomor WhatsApp wajib diisi.")
            } else {
                ValidationResult.Valid("", "")
            }
        }

        if (!allowedCharsRegex.matches(cleaned)) {
            return ValidationResult.Invalid("Masukkan nomor WhatsApp Indonesia yang valid (hanya angka, spasi, -, atau +62).")
        }

        // Only allow '+' at the very start of the string.
        val plusCount = cleaned.count { it == '+' }
        if (plusCount > 1 || (plusCount == 1 && !cleaned.startsWith("+"))) {
            return ValidationResult.Invalid("Format awalan + pada nomor WhatsApp tidak valid.")
        }

        val digits = cleaned.filter { it.isDigit() }
        if (digits.isEmpty()) {
            return ValidationResult.Invalid("Nomor WhatsApp wajib berisi angka.")
        }

        val waDigits = when {
            cleaned.startsWith("+62") -> digits
            digits.startsWith("62") -> digits
            digits.startsWith("0") -> "62${digits.drop(1)}"
            cleaned.startsWith("+") -> return ValidationResult.Invalid("Hanya nomor WhatsApp Indonesia (+62) yang didukung.")
            else -> return ValidationResult.Invalid("Nomor WhatsApp Indonesia harus diawali 08, 628, atau +628.")
        }

        // Total length check: 62 + 8[prefix] + 7..10 digits => 12..15 digits (08xxxxxxxx..08xxxxxxxxxxx).
        if (!indonesianMobileRegex.matches(waDigits)) {
            return ValidationResult.Invalid("Masukkan nomor WhatsApp Indonesia yang valid (contoh: 085230012179).")
        }

        val national = waDigits.removePrefix("62") // starts with 8, length 9..12
        val subscriber = national.drop(1) // after '8', length 8..11

        // Reject obvious dummy/test patterns: repeated identical digits or pure sequential digits.
        if (isRepeatedDummy(subscriber) || isSequentialDummy(subscriber)) {
            return ValidationResult.Invalid("Nomor WhatsApp terdeteksi tidak valid. Gunakan nomor aktif yang benar.")
        }

        return ValidationResult.Valid(e164 = "+$waDigits", waDigits = waDigits)
    }

    private fun isRepeatedDummy(s: String): Boolean {
        if (s.toSet().size <= 2) return true
        // Reject 7+ consecutive identical digits (e.g., 0000000, 1111111)
        var run = 1
        for (i in 1 until s.length) {
            if (s[i] == s[i - 1]) {
                run++
                if (run >= 7) return true
            } else {
                run = 1
            }
        }
        return false
    }

    private fun isSequentialDummy(s: String): Boolean {
        val asc = "01234567890"
        val desc = "09876543210"
        for (i in 0..s.length - 7) {
            val chunk = s.substring(i, i + 7)
            if (asc.contains(chunk) || desc.contains(chunk)) return true
        }
        return false
    }

    /** Human-readable display format from stored E.164 or raw digits, e.g. +62 852-3001-2179. */
    fun formatDisplay(stored: String): String {
        val wa = toWaDigitsOrNull(stored) ?: return stored.ifBlank { "-" }
        val local = wa.removePrefix("62")
        return when {
            local.length >= 10 -> "+62 ${local.substring(0, 3)}-${local.substring(3, 7)}-${local.substring(7)}"
            local.length >= 7 -> "+62 ${local.substring(0, 3)}-${local.substring(3)}"
            else -> "+$wa"
        }
    }
}
