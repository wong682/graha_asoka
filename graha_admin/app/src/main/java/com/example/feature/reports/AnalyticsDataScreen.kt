package com.example.feature.reports

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.GrahaAdminViewModel
import com.example.GrahaUiState
import com.example.core.data.*
import com.example.core.designsystem.Formatters
import com.example.core.designsystem.GrahaChoiceChip
import com.example.core.designsystem.GrahaGreenDark
import com.example.core.domain.DomainResult
import com.example.core.domain.ReceiptKind
import com.example.feature.expenses.ExpenseFormDialog
import com.example.feature.receipts.ManualReceiptDialog
import com.example.feature.receipts.CorrectionReceiptDialog

@Composable
internal fun AnalyticsDataScreen(
    state:GrahaUiState, viewModel:GrahaAdminViewModel, reportRange:ReportRange, onBack:()->Unit,
    onOpenBooking:()->Unit,onOpenOrders:()->Unit,onOpenReceipts:()->Unit,onOpenExpenses:()->Unit,
    onMessage:(String)->Unit
) {
    val data=state.reportData ?: return
    var query by remember { mutableStateOf("") }
    var scope by remember { mutableStateOf(ReportScope.ALL) }
    var onlyPeriod by remember { mutableStateOf(false) }
    var type by remember { mutableStateOf<ReportRowType?>(null) }
    var selection by remember { mutableStateOf<Map<ReportKey,Boolean>>(emptyMap()) }
    var target by remember { mutableStateOf<Boolean?>(null) }
    var reason by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var detail by remember { mutableStateOf<ReportRow?>(null) }
    var form by remember { mutableStateOf("") }
    var receipt by remember { mutableStateOf<ReceiptEntity?>(null) }
    var expense by remember { mutableStateOf<ExpenseEntity?>(null) }
    var deleteRow by remember { mutableStateOf<ReportRow?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val all=remember(data) { data.rows() }
    val visible=remember(all,query,scope,type,onlyPeriod,reportRange) { all.filter { r ->
        (scope==ReportScope.ALL || r.dummy==(scope==ReportScope.DUMMY)) && (type==null || r.type==type) && (!onlyPeriod || r.date in reportRange.from until reportRange.toExclusive) &&
        (query.isBlank() || listOf(r.title,r.reference,r.status,r.type.label,Formatters.wibIsoDate(r.date)).any { it.contains(query.trim(),true) })
    } }
    val visibleRoots=remember(visible) { visible.distinctBy { it.root }.associate { it.root to it.dummy } }
    fun resetSelection() { selection=emptyMap() }
    fun finish(result:DomainResult<Unit>) {
        busy=false
        when(result) {
            is DomainResult.Success -> { error=null; form=""; deleteRow=null; detail=null; target=null; resetSelection(); onMessage("Perubahan tersimpan di Supabase.") }
            is DomainResult.Error -> { error=result.message; onMessage(result.message) }
        }
    }
    BackHandler(enabled=true) { if(!busy) onBack() }
    Column(Modifier.fillMaxSize().padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            TextButton(onClick=onBack,enabled=!busy) { Text("Kembali") }
            Text("Kelola Data Analitik",style=MaterialTheme.typography.titleLarge,modifier=Modifier.weight(1f))
        }
        Text("Tandai booking beserta seluruh pesanan, pembayaran, nota dan koreksinya. Nominal tagihan bukan total pendapatan.",style=MaterialTheme.typography.bodySmall)
        if(state.testMode) Text("MODE PENGUJIAN AKTIF — data baru admin menjadi dummy",color=GrahaGreenDark,style=MaterialTheme.typography.labelMedium)
        OutlinedTextField(value=query,onValueChange={query=it;resetSelection()},label={Text("Cari nama, ID, tanggal (YYYY-MM-DD)")},singleLine=true,modifier=Modifier.fillMaxWidth(),enabled=!busy)
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            GrahaChoiceChip(selected=onlyPeriod,onClick={onlyPeriod=!onlyPeriod;resetSelection()},label={Text(if(onlyPeriod) "Periode laporan" else "Semua tanggal")},enabled=!busy)
            ReportScope.entries.forEach { s -> GrahaChoiceChip(selected=scope==s,onClick={scope=s;resetSelection()},label={Text(s.label)},enabled=!busy) }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            GrahaChoiceChip(selected=type==null,onClick={type=null;resetSelection()},label={Text("Semua jenis")},enabled=!busy)
            ReportRowType.entries.forEach { t -> GrahaChoiceChip(selected=type==t,onClick={type=t;resetSelection()},label={Text(t.label)},enabled=!busy) }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick={receipt=null;form="RECEIPT"},enabled=!busy) { Text("+ Nota manual") }
            OutlinedButton(onClick={expense=null;form="EXPENSE"},enabled=!busy) { Text("+ Pengeluaran") }
            TextButton(onClick={viewModel.refreshExpirySweep()},enabled=!busy) { Text("Muat ulang") }
        }
        Row(verticalAlignment=Alignment.CenterVertically) {
            Checkbox(checked=visibleRoots.isNotEmpty() && visibleRoots.keys.all { it in selection },enabled=!busy && visibleRoots.size in 1..100,onCheckedChange={selection=if(it) visibleRoots else emptyMap()})
            Text("${visible.size} baris • ${selection.size} kelompok dipilih",style=MaterialTheme.typography.bodySmall,modifier=Modifier.weight(1f))
            TextButton(onClick={resetSelection()},enabled=!busy && selection.isNotEmpty()) { Text("Reset") }
        }
        if(visibleRoots.size>100) Text("Pilih maksimal 100 kelompok; persempit pencarian untuk pilih semua.",style=MaterialTheme.typography.labelSmall)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Button(onClick={reason="";error=null;target=true},enabled=!busy && selection.isNotEmpty() && selection.size<=100,modifier=Modifier.weight(1f)) { Text("Tandai dummy") }
            OutlinedButton(onClick={reason="";error=null;target=false},enabled=!busy && selection.isNotEmpty() && selection.size<=100,modifier=Modifier.weight(1f)) { Text("Operasional") }
        }
        if(error!=null) Text(error.orEmpty(),color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
        Text("Geser tabel ke kanan untuk nominal, status dan aksi.",style=MaterialTheme.typography.labelSmall)
        if(visible.isEmpty()) Text("Tidak ada data sesuai filter.",style=MaterialTheme.typography.bodyMedium)
        else Box(Modifier.weight(1f).fillMaxWidth().horizontalScroll(rememberScrollState())) {
            LazyColumn(Modifier.width(890.dp).fillMaxHeight()) {
                item {
                    Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically) {
                        Cell("Pilih",48,true); Cell("Tanggal WIB",108,true); Cell("Jenis / transaksi",230,true); Cell("Nominal",110,true); Cell("Status",140,true); Cell("Klasifikasi",110,true); Cell("Aksi",100,true)
                    }
                }
                items(visible,key={"${it.type}:${it.id}"}) { row ->
                    Row(Modifier.fillMaxWidth().background(if(row.root in selection) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface).padding(vertical=4.dp),verticalAlignment=Alignment.CenterVertically) {
                        Box(Modifier.width(48.dp),contentAlignment=Alignment.Center) {
                            Checkbox(checked=row.root in selection,enabled=!busy && (selection.size<100 || row.root in selection),onCheckedChange={ checked -> selection=if(checked) selection+(row.root to row.dummy) else selection-row.root })
                        }
                        Cell(Formatters.wibIsoDate(row.date),108)
                        Column(Modifier.width(230.dp).padding(6.dp)) {
                            Text("${row.type.label} • ${row.title}",style=MaterialTheme.typography.bodySmall,fontWeight=FontWeight.Medium)
                            Text(row.reference,style=MaterialTheme.typography.labelSmall,maxLines=2,overflow=TextOverflow.Ellipsis)
                        }
                        Cell(row.amount?.let{Formatters.idrSigned(it)} ?: "—",110)
                        Cell(row.status,140)
                        Cell(if(row.dummy) "Dummy" else "Operasional",110,true)
                        TextButton(onClick={detail=row;error=null},enabled=!busy,modifier=Modifier.width(100.dp)) { Text("Detail") }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
    target?.let { dummy ->
        AlertDialog(onDismissRequest={if(!busy) target=null},title={Text(if(dummy) "Tandai data dummy" else "Kembalikan ke operasional")},text={
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text("${selection.size} kelompok transaksi akan ${if(dummy) "dikecualikan dari" else "dimasukkan ke"} laporan resmi. Booking dan semua transaksi turunannya ikut berubah. Tidak menghapus transaksi atau membebaskan jadwal.")
                OutlinedTextField(value=reason,onValueChange={reason=it.take(500)},label={Text("Alasan wajib (audit)")},enabled=!busy,modifier=Modifier.fillMaxWidth())
                if(error!=null) Text(error.orEmpty(),color=MaterialTheme.colorScheme.error)
            }
        },confirmButton={Button(enabled=!busy && reason.isNotBlank() && selection.isNotEmpty(),onClick={
            busy=true; error=null
            viewModel.classifyReportRows(selection.map{ReportClassification(it.key,it.value)},dummy,reason,::finish)
        }) { Text(if(busy) "Menyimpan…" else "Konfirmasi") }},dismissButton={TextButton(onClick={target=null},enabled=!busy) {Text("Batal")}})
    }
    detail?.let { row ->
        val r=data.receipts.firstOrNull{it.id==row.id}; val e=data.expenses.firstOrNull{it.id==row.id}
        AlertDialog(onDismissRequest={detail=null},title={Text(row.type.label)},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text(row.title,fontWeight=FontWeight.Bold);Text(row.reference);Text("${Formatters.wibIsoDate(row.date)} • ${row.status}")
            Text(row.amount?.let{Formatters.idrSigned(it)} ?: "—");Text(if(row.dummy) "Dummy — di luar laporan resmi" else "Operasional")
            if(row.root.type==ReportRootType.BOOKING) Text("Klasifikasi berlaku juga untuk pesanan, pembayaran, nota dan koreksi dari booking ini.")
            when(row.type) {
                ReportRowType.BOOKING,ReportRowType.BLOCK -> OutlinedButton(onClick={detail=null;onOpenBooking()}){Text("Kelola di Booking & Jadwal")}
                ReportRowType.ORDER -> OutlinedButton(onClick={detail=null;onOpenOrders()}){Text("Kelola di Order")}
                ReportRowType.RECEIPT -> if(r?.kind==ReceiptKind.MANUAL) {
                    OutlinedButton(onClick={receipt=r;form="RECEIPT";detail=null}){Text("Edit nota manual")}
                    TextButton(onClick={deleteRow=row;detail=null}){Text("Hapus nota manual")}
                } else if(r?.kind==ReceiptKind.AUTO) OutlinedButton(onClick={receipt=r;form="CORRECTION";detail=null}){Text("Koreksi dengan audit")}
                ReportRowType.CORRECTION -> OutlinedButton(onClick={detail=null;onOpenReceipts()}){Text("Lihat nota asal")}
                ReportRowType.EXPENSE -> if(e!=null) {
                    OutlinedButton(onClick={expense=e;form="EXPENSE";detail=null}){Text("Edit pengeluaran")}
                    TextButton(onClick={deleteRow=row;detail=null}){Text("Hapus pengeluaran")}
                } else OutlinedButton(onClick={detail=null;onOpenExpenses()}){Text("Kelola pengeluaran")}
            }
        }},confirmButton={TextButton(onClick={detail=null}){Text("Tutup")}})
    }
    if(form=="RECEIPT") ManualReceiptDialog(initial=receipt,onDismiss={form=""},busy=busy,onSave={ src,title,desc,amount ->
        if(!busy) { busy=true; viewModel.reportSaveReceipt(receipt?.id,src,title,desc,amount,::finish) }
    })
    if(form=="EXPENSE") ExpenseFormDialog(initial=expense,onDismiss={form=""},busy=busy,onSave={ name,cat,amount,desc,proof ->
        if(!busy) { busy=true; viewModel.reportSaveExpense(expense?.id,name,cat,amount,desc,proof,::finish) }
    })
    if(form=="CORRECTION") receipt?.let { r -> CorrectionReceiptDialog(receipt=r,onDismiss={form=""},busy=busy,onSubmit={ amount,why ->
        if(!busy) { busy=true; viewModel.reportCorrectReceipt(r.id,amount,why,::finish) }
    }) }
    deleteRow?.let { row -> AlertDialog(onDismissRequest={if(!busy) deleteRow=null},title={Text("Hapus data manual?")},text={Text("${row.title} akan dihapus secara soft delete melalui aturan dan audit yang sudah tersedia. Data transaksi otomatis tidak dapat dihapus dari sini.")},confirmButton={Button(enabled=!busy,onClick={busy=true;if(row.type==ReportRowType.EXPENSE) viewModel.reportDeleteExpense(row.id,::finish) else viewModel.reportDeleteReceipt(row.id,::finish)}){Text(if(busy) "Menyimpan…" else "Hapus")}},dismissButton={TextButton(onClick={deleteRow=null},enabled=!busy){Text("Batal")}}) }
}

@Composable private fun Cell(value:String,width:Int,bold:Boolean=false) {
    Text(value,modifier=Modifier.width(width.dp).padding(6.dp),style=MaterialTheme.typography.bodySmall,fontWeight=if(bold) FontWeight.SemiBold else FontWeight.Normal)
}
