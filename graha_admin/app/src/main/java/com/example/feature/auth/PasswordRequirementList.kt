package com.example.feature.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.core.auth.PasswordPolicy
import com.example.core.designsystem.GrahaGreenDark

@Composable
fun PasswordRequirementList(
    status: PasswordPolicy.Status,
    includeDifferentFromCurrent: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        RequirementRow(
            label = "Minimal ${PasswordPolicy.MIN_LENGTH} karakter",
            met = status.minLengthMet
        )
        RequirementRow(
            label = "Kombinasi huruf dan angka",
            met = status.hasLetterAndNumber
        )
        RequirementRow(
            label = "Bukan password umum atau mudah ditebak",
            met = status.notCommonMet
        )
        if (includeDifferentFromCurrent) {
            RequirementRow(
                label = "Berbeda dari password saat ini",
                met = status.differentFromCurrent
            )
        }
        RequirementRow(
            label = "Konfirmasi password cocok",
            met = status.matchesConfirmation
        )
    }
}

@Composable
private fun RequirementRow(label: String, met: Boolean) {
    val tint = if (met) GrahaGreenDark else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = if (met) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = tint
        )
    }
}
