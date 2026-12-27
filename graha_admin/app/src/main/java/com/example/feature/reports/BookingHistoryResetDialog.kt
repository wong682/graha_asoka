package com.example.feature.reports

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.GrahaAdminViewModel
import com.example.core.data.BookingResetPreview
import com.example.core.data.BookingResetScope
import com.example.core.data.ReportRange
import com.example.core.designsystem.Formatters
import com.example.core.domain.DomainResult

/** A server-backed preview, then an explicit permanent deletion. No optimistic local deletion. */
@Composable
internal fun BookingHistoryResetDialog(range:ReportRange,vm:GrahaAdminViewModel,onDismiss:()->Unit,onMessage:(String)->Unit) {
    var scope by remember { mutableStateOf(BookingResetScope.DUMMY) }
    var preview by remember { mutableStateOf<BookingResetPreview?>(null) }
    var busy by remember { mutableStateOf(false) }
    var reason by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    fun clearPreview() { preview=null; confirmation=""; error=null }
    AlertDialog(onDismissRequest={if(!busy) onDismiss()},title={Text("Reset riwayat booking")},text={
        Column(Modifier.fillMaxWidth().heightIn(max=420.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text("${Formatters.wibIsoDate(range.from)} – ${Formatters.wibIsoDate(range.toExclusive-1)} (WIB, berdasarkan tanggal mulai booking)")
            Text("Penghapusan permanen, tidak dapat dibatalkan. Cadangkan data/PDF yang masih dibutuhkan.",color=MaterialTheme.colorScheme.error)
            BookingResetScope.entries.forEach { option ->
                Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                    RadioButton(selected=scope==option,onClick={scope=option;clearPreview()},enabled=!busy)
                    Text(option.label,modifier=Modifier.weight(1f))
                }
            }
            Text(if(scope==BookingResetScope.DUMMY) "Hanya booking dummy yang sudah berakhir dan tidak mempunyai sesi/order aktif. Pesanan, pembayaran dan nota UJI terkait ikut dihapus. Pastikan klasifikasinya benar." else "Hanya booking asli ditolak, batal, kedaluwarsa atau no-show yang sudah berakhir, tanpa sesi bermain, pesanan, atau penerimaan. Statistik periode tersebut akan berubah. Booking asli yang dimainkan/dibayar dilindungi.",style=MaterialTheme.typography.bodySmall)
            OutlinedButton(enabled=!busy,onClick={
                clearPreview();busy=true
                vm.previewBookingReset(range,scope) { result ->
                    busy=false
                    when(result) { is DomainResult.Success -> preview=result.data; is DomainResult.Error -> error=result.message }
                }
            },modifier=Modifier.fillMaxWidth()) { Text(if(busy) "Memproses…" else "Pratinjau dari Supabase") }
            preview?.let { result ->
                Text("${result.total} booking pada periode • ${result.eligible} memenuhi syarat • ${result.rows.size} akan dihapus (maks. 100 sekali).")
                Text("${result.total-result.eligible} tidak memenuhi scope/syarat dan dipertahankan.",style=MaterialTheme.typography.bodySmall)
                result.rows.forEach { row -> Text("${row.date} • ${row.code}\n${row.status} • ${row.orders} order • ${row.receipts} nota • dibayar ${Formatters.idr(row.paid)}",style=MaterialTheme.typography.bodySmall) }
                if(result.rows.isNotEmpty()) {
                    if(result.eligible>result.rows.size) Text("Ulangi pratinjau setelah batch ini jika masih diperlukan.")
                    OutlinedTextField(value=reason,onValueChange={reason=it.take(500)},label={Text("Alasan penghapusan (audit)")},enabled=!busy,modifier=Modifier.fillMaxWidth())
                    OutlinedTextField(value=confirmation,onValueChange={confirmation=it},label={Text("Ketik HAPUS")},singleLine=true,enabled=!busy,modifier=Modifier.fillMaxWidth())
                }
            }
            error?.let{Text(it,color=MaterialTheme.colorScheme.error)}
        }
    },confirmButton={Button(enabled=!busy && preview?.rows?.isNotEmpty()==true && confirmation=="HAPUS" && reason.isNotBlank(),colors=ButtonDefaults.buttonColors(containerColor=MaterialTheme.colorScheme.error),onClick={
        val target=preview ?: return@Button
        busy=true;error=null
        vm.executeBookingReset(target,reason){ result ->
            busy=false
            when(result) {
                is DomainResult.Success -> {onMessage("${result.data} booking dihapus dari Supabase. Analitik diperbarui.");onDismiss()}
                is DomainResult.Error -> {clearPreview();error=result.message}
            }
        }
    }) { Text("Hapus permanen") }},dismissButton={TextButton(onClick=onDismiss,enabled=!busy){Text("Batal")}})
}
