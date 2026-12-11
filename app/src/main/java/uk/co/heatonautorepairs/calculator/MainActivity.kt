package uk.co.heatonautorepairs.calculator

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

private val Navy = Color(0xFF172D43)
private val Red = Color(0xFFC62828)
private val Pale = Color(0xFFF3F5F7)
private val Green = Color(0xFF176B45)
private val Muted = Color(0xFF627386)
private val Border = Color(0xFFE5EAF0)
private fun gbp(v: Double) = String.format(Locale.UK, "£%,.2f", v)
private fun today() = SimpleDateFormat("dd/MM/yyyy", Locale.UK).format(Date())
private fun safeNum(s: String) = s.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0

private data class Customer(val id: String, val name: String, val phone: String, val email: String, val address: String)
private data class Vehicle(val id: String, val customerId: String, val reg: String, val make: String, val model: String, val mileage: String, val notes: String)
private data class Quote(val id: String, val customerId: String, val vehicleId: String, val service: String, val labourHours: Double, val hourlyRate: Double, val parts: Double, val travel: Double, val discount: Double, val vatRate: Double, val vatOn: Boolean, val notes: String, val date: String, val status: String, val total: Double) 
private data class Invoice(val id: String, val quoteId: String, val customerId: String, val vehicleId: String, val service: String, val notes: String, val date: String, val total: Double, val paid: Double, val status: String)
private data class Job(val id: String, val invoiceId: String, val customerId: String, val vehicleId: String, val description: String, val notes: String, val startDate: String, val completedDate: String, val mileage: String, val status: String)
private data class Payment(val id: String, val invoiceId: String, val amount: Double, val method: String, val date: String, val note: String)

private class GarageStore(context: Context) {
    private val prefs = context.getSharedPreferences("heaton_garage", Context.MODE_PRIVATE)
    var customers by mutableStateOf<List<Customer>>(emptyList()); private set
    var vehicles by mutableStateOf<List<Vehicle>>(emptyList()); private set
    var quotes by mutableStateOf<List<Quote>>(emptyList()); private set
    var invoices by mutableStateOf<List<Invoice>>(emptyList()); private set
    var jobs by mutableStateOf<List<Job>>(emptyList()); private set
    var payments by mutableStateOf<List<Payment>>(emptyList()); private set
    val hasPin get() = prefs.contains("pin_hash")
    init { load() }
    private fun digest(pin: String) = MessageDigest.getInstance("SHA-256").digest(("heaton-auto:" + pin).toByteArray()).joinToString("") { "%02x".format(it) }
    fun setPin(pin: String) { prefs.edit().putString("pin_hash", digest(pin)).apply() }
    fun checkPin(pin: String) = prefs.getString("pin_hash", "") == digest(pin)
    private fun obj(vararg pairs: Pair<String, Any?>) = JSONObject().apply { pairs.forEach { put(it.first, it.second) } }
    private fun arr(list: List<JSONObject>) = JSONArray().apply { list.forEach { put(it) } }
    private fun readArray(key: String) = runCatching { JSONArray(prefs.getString(key, "[]")) }.getOrElse { JSONArray() }
    private fun load() {
        customers = (0 until readArray("customers").length()).map { val o=readArray("customers").getJSONObject(it); Customer(o.str("id"),o.str("name"),o.str("phone"),o.str("email"),o.str("address")) }
        vehicles = (0 until readArray("vehicles").length()).map { val o=readArray("vehicles").getJSONObject(it); Vehicle(o.str("id"),o.str("customerId"),o.str("reg"),o.str("make"),o.str("model"),o.str("mileage"),o.str("notes")) }
        quotes = (0 until readArray("quotes").length()).map { val o=readArray("quotes").getJSONObject(it); Quote(o.str("id"),o.str("customerId"),o.str("vehicleId"),o.str("service"),o.optDouble("labourHours"),o.optDouble("hourlyRate"),o.optDouble("parts"),o.optDouble("travel"),o.optDouble("discount"),o.optDouble("vatRate"),o.optBoolean("vatOn"),o.str("notes"),o.str("date"),o.str("status"),o.optDouble("total")) }
        invoices = (0 until readArray("invoices").length()).map { val o=readArray("invoices").getJSONObject(it); Invoice(o.str("id"),o.str("quoteId"),o.str("customerId"),o.str("vehicleId"),o.str("service"),o.str("notes"),o.str("date"),o.optDouble("total"),o.optDouble("paid"),o.str("status")) }
        jobs = (0 until readArray("jobs").length()).map { val o=readArray("jobs").getJSONObject(it); Job(o.str("id"),o.str("invoiceId"),o.str("customerId"),o.str("vehicleId"),o.str("description"),o.str("notes"),o.str("startDate"),o.str("completedDate"),o.str("mileage"),o.str("status")) }
        payments = (0 until readArray("payments").length()).map { val o=readArray("payments").getJSONObject(it); Payment(o.str("id"),o.str("invoiceId"),o.optDouble("amount"),o.str("method"),o.str("date"),o.str("note")) }
    }
    private fun save() {
        prefs.edit()
            .putString("customers", arr(customers.map { obj("id" to it.id,"name" to it.name,"phone" to it.phone,"email" to it.email,"address" to it.address) }).toString())
            .putString("vehicles", arr(vehicles.map { obj("id" to it.id,"customerId" to it.customerId,"reg" to it.reg,"make" to it.make,"model" to it.model,"mileage" to it.mileage,"notes" to it.notes) }).toString())
            .putString("quotes", arr(quotes.map { obj("id" to it.id,"customerId" to it.customerId,"vehicleId" to it.vehicleId,"service" to it.service,"labourHours" to it.labourHours,"hourlyRate" to it.hourlyRate,"parts" to it.parts,"travel" to it.travel,"discount" to it.discount,"vatRate" to it.vatRate,"vatOn" to it.vatOn,"notes" to it.notes,"date" to it.date,"status" to it.status,"total" to it.total) }).toString())
            .putString("invoices", arr(invoices.map { obj("id" to it.id,"quoteId" to it.quoteId,"customerId" to it.customerId,"vehicleId" to it.vehicleId,"service" to it.service,"notes" to it.notes,"date" to it.date,"total" to it.total,"paid" to it.paid,"status" to it.status) }).toString())
            .putString("jobs", arr(jobs.map { obj("id" to it.id,"invoiceId" to it.invoiceId,"customerId" to it.customerId,"vehicleId" to it.vehicleId,"description" to it.description,"notes" to it.notes,"startDate" to it.startDate,"completedDate" to it.completedDate,"mileage" to it.mileage,"status" to it.status) }).toString())
            .putString("payments", arr(payments.map { obj("id" to it.id,"invoiceId" to it.invoiceId,"amount" to it.amount,"method" to it.method,"date" to it.date,"note" to it.note) }).toString()).apply()
    }
    fun addCustomer(c: Customer) { customers = customers + c; save() }
    fun addVehicle(v: Vehicle) { vehicles = vehicles + v; save() }
    fun addQuote(q: Quote) { quotes = quotes + q; save() }
    fun convert(q: Quote): Invoice? { if (invoices.any { it.quoteId == q.id }) return null; val inv=Invoice(next("INV", invoices.map { it.id }),q.id,q.customerId,q.vehicleId,q.service,q.notes,today(),q.total,0.0,"Unpaid"); invoices=invoices+inv; quotes=quotes.map { if(it.id==q.id) it.copy(status="Invoiced") else it }; jobs=jobs+Job(next("JOB",jobs.map{it.id}),inv.id,inv.customerId,inv.vehicleId,inv.service,inv.notes,today(),"","","In progress"); save(); return inv }
    fun addPayment(invoice: Invoice, amount: Double, method: String, note: String) { val received=amount.coerceAtMost((invoice.total-invoice.paid).coerceAtLeast(0.0)); if(received<=0) return; payments=payments+Payment("PAY-${(payments.size+1).toString().padStart(4,'0')}",invoice.id,received,method,today(),note); invoices=invoices.map { if(it.id==invoice.id) { val p=(it.paid+received).coerceAtMost(it.total); it.copy(paid=p,status=if(p>=it.total) "Paid" else "Part paid") } else it }; save() }
    fun updateJob(job: Job, status: String, notes: String, mileage: String) { jobs=jobs.map { if(it.id==job.id) it.copy(status=status,notes=notes,mileage=mileage,completedDate=if(status=="Completed") today() else it.completedDate) else it }; save() }
    fun exportJson(): String = JSONObject().put("format","heaton-garage-backup-v1").put("customers",JSONArray(prefs.getString("customers","[]"))).put("vehicles",JSONArray(prefs.getString("vehicles","[]"))).put("quotes",JSONArray(prefs.getString("quotes","[]"))).put("invoices",JSONArray(prefs.getString("invoices","[]"))).put("jobs",JSONArray(prefs.getString("jobs","[]"))).put("payments",JSONArray(prefs.getString("payments","[]"))).toString(2)
    fun importJson(json: String) { val o=JSONObject(json); listOf("customers","vehicles","quotes","invoices","jobs","payments").forEach { k -> prefs.edit().putString(k,o.optJSONArray(k)?.toString() ?: "[]").apply() }; load() }
    private fun next(prefix: String, ids: List<String>) = "$prefix-${(ids.size+1).toString().padStart(4,'0')}"
    private fun JSONObject.str(k: String) = optString(k, "")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); val store=GarageStore(this); setContent { MaterialTheme(colorScheme=lightColorScheme(primary=Navy,secondary=Red,background=Pale)) { GarageApp(store) } } }
}

@Composable private fun GarageApp(store: GarageStore) {
    var unlocked by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf("") }; var confirm by remember { mutableStateOf("") }; var error by remember { mutableStateOf("") }
    if (!unlocked) {
        val setup = !store.hasPin
        Column(Modifier.fillMaxSize().background(Pale).padding(24.dp), verticalArrangement=Arrangement.Center, horizontalAlignment=Alignment.CenterHorizontally) {
            Text("🔧 HEATON AUTO REPAIRS", fontSize=24.sp, fontWeight=FontWeight.Bold, color=Navy)
            Text(if(setup) "Create your app PIN" else "Enter your app PIN", color=Color.Gray)
            Spacer(Modifier.height(20.dp)); OutlinedTextField(pin,{pin=it.filter(Char::isDigit).take(8)},label={Text("${if(setup) "New" else ""} PIN (4–8 digits)")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.NumberPassword),singleLine=true)
            if(setup) OutlinedTextField(confirm,{confirm=it.filter(Char::isDigit).take(8)},label={Text("Confirm PIN")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.NumberPassword),singleLine=true)
            if(error.isNotBlank()) Text(error,color=Red)
            Spacer(Modifier.height(12.dp)); Button(onClick={ if(pin.length<4) error="PIN must be at least 4 digits" else if(setup && pin!=confirm) error="PINs do not match" else if(setup){store.setPin(pin);unlocked=true;error=""} else if(store.checkPin(pin)){unlocked=true;error=""} else error="Incorrect PIN" },modifier=Modifier.fillMaxWidth()) { Text(if(setup) "Create PIN" else "Unlock") }
            Text("Your garage records are stored privately on this device.",fontSize=12.sp,color=Color.Gray)
        }; return
    }
    var tab by remember { mutableStateOf("Dashboard") }
    val context= LocalContext.current
    val exportLauncher= rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> if(uri!=null) runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(store.exportJson().toByteArray()) } } }
    val importLauncher= rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if(uri!=null) runCatching { val s=context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText() ?: ""; store.importJson(s) } }
    Scaffold(bottomBar={ NavigationBar(containerColor=Color.White,tonalElevation=8.dp) { listOf("Dashboard","Customers","Quotes","Invoices","Jobs","More").forEach { t -> NavigationBarItem(selected=tab==t,onClick={tab=t},icon={Text(when(t){"Dashboard"->"⌂";"Customers"->"♙";"Quotes"->"£";"Invoices"->"▤";"Jobs"->"⚒";else->"•••"},fontSize=18.sp)},label={Text(t,fontSize=9.sp,maxLines=1)}) } } }) { pad ->
        Column(Modifier.fillMaxSize().background(Pale).padding(pad)) {
            Row(Modifier.fillMaxWidth().background(Navy).padding(horizontal=18.dp, vertical=12.dp),verticalAlignment=Alignment.CenterVertically) {
                Box(Modifier.size(38.dp).background(Red,RoundedCornerShape(11.dp)),contentAlignment=Alignment.Center){Text("H",color=Color.White,fontWeight=FontWeight.Black,fontSize=21.sp)}
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)){Text("HEATON AUTO REPAIRS",color=Color.White,fontWeight=FontWeight.Bold,fontSize=16.sp);Text("MOBILE REPAIR MANAGER",color=Color(0xFFD4E1ED),fontSize=9.sp,letterSpacing=1.sp)}
                Box(Modifier.background(Color(0xFF29435B),RoundedCornerShape(50)).padding(horizontal=10.dp, vertical=6.dp)){Text("ON THE GO",color=Color(0xFFD4E1ED),fontWeight=FontWeight.Bold,fontSize=9.sp)}
            }
            when(tab) {
                "Dashboard" -> Dashboard(store,onNewQuote={tab="Quotes"},onCustomers={tab="Customers"},onJobs={tab="Jobs"})
                "Customers" -> CustomersScreen(store)
                "Quotes" -> QuotesScreen(store)
                "Invoices" -> InvoicesScreen(store,context)
                "Jobs" -> JobsScreen(store)
                else -> MoreScreen(onExport={exportLauncher.launch("Heaton-Garage-Backup-${today().replace('/','-')}.json")},onImport={importLauncher.launch(arrayOf("application/json","text/*"))},onLock={unlocked=false;pin=""})
            }
        }
    }
}

@Composable private fun Dashboard(s: GarageStore,onNewQuote:()->Unit,onCustomers:()->Unit,onJobs:()->Unit) {
    val outstanding=s.invoices.sumOf { max(0.0,it.total-it.paid) }
    val paid=s.payments.sumOf { it.amount }
    val activeJobs=s.jobs.count { it.status!="Completed" }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=18.dp, vertical=16.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement=Arrangement.spacedBy(3.dp)) {
            Text("Your business, at a glance",fontSize=22.sp,fontWeight=FontWeight.Bold,color=Navy)
            Text("Keep jobs moving wherever the work takes you.",fontSize=13.sp,color=Muted)
        }
        Card(
            modifier=Modifier.fillMaxWidth(),
            shape=RoundedCornerShape(20.dp),
            colors=CardDefaults.cardColors(containerColor=Navy)
        ) {
            Column(Modifier.fillMaxWidth().padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                        Text("WORK IN PROGRESS",color=Color(0xFFB8C9D8),fontSize=10.sp,fontWeight=FontWeight.Bold,letterSpacing=1.2.sp)
                        Text("$activeJobs active ${if(activeJobs==1)"job" else "jobs"}",color=Color.White,fontSize=22.sp,fontWeight=FontWeight.Bold)
                    }
                    Box(Modifier.size(48.dp).background(Color(0xFF29435B),RoundedCornerShape(15.dp)),contentAlignment=Alignment.Center) {
                        Text(activeJobs.toString(),color=Color.White,fontSize=20.sp,fontWeight=FontWeight.Bold)
                    }
                }
                Text(if(activeJobs==0)"Ready for your next booking? Create a quote in a few taps." else "Stay on top of each repair, from first inspection to invoice.",color=Color(0xFFD4E1ED),fontSize=13.sp)
                Row(horizontalArrangement=Arrangement.spacedBy(9.dp)) {
                    Button(onClick=onNewQuote,colors=ButtonDefaults.buttonColors(containerColor=Red),shape=RoundedCornerShape(12.dp)) { Text("＋ New quote",fontWeight=FontWeight.Bold) }
                    OutlinedButton(onClick=onJobs,shape=RoundedCornerShape(12.dp),colors=ButtonDefaults.outlinedButtonColors(contentColor=Color.White),border=androidx.compose.foundation.BorderStroke(1.dp,Color(0xFF6D8397))) { Text("View jobs") }
                }
            }
        }
        Column(verticalArrangement=Arrangement.spacedBy(9.dp)) {
            Text("Business snapshot",fontSize=16.sp,fontWeight=FontWeight.Bold,color=Navy)
            Row(horizontalArrangement=Arrangement.spacedBy(9.dp)) {
                Metric("Customers",s.customers.size.toString(),"PEOPLE",Modifier.weight(1f))
                Metric("Balance due",gbp(outstanding),"TO COLLECT",Modifier.weight(1f),Red)
            }
            Row(horizontalArrangement=Arrangement.spacedBy(9.dp)) {
                Metric("Active jobs",activeJobs.toString(),"IN PROGRESS",Modifier.weight(1f),Green)
                Metric("Received",gbp(paid),"PAYMENTS",Modifier.weight(1f))
            }
        }
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text("Recent jobs",fontWeight=FontWeight.Bold,color=Navy,fontSize=16.sp,modifier=Modifier.weight(1f))
            TextButton(onClick=onJobs){Text("All jobs")}
        }
        if(s.jobs.isEmpty()) {
            Card(shape=RoundedCornerShape(16.dp),colors=CardDefaults.cardColors(containerColor=Color.White)) {
                Column(Modifier.fillMaxWidth().padding(18.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text("Start with a customer",fontWeight=FontWeight.Bold,color=Navy,fontSize=16.sp)
                    Text("Save their vehicle, prepare a repair quote, then turn accepted work into an invoice and job card.",color=Muted,fontSize=13.sp)
                    OutlinedButton(onClick=onCustomers,shape=RoundedCornerShape(12.dp)){Text("＋ Add a customer")}
                }
            }
        } else s.jobs.takeLast(4).reversed().forEach { j ->
            val c=s.customers.find{it.id==j.customerId}
            val v=s.vehicles.find{it.id==j.vehicleId}
            JobSummaryCard(j,c?.name ?: "Customer",v?.reg ?: "Vehicle")
        }
    }
}
@Composable private fun Metric(label:String,value:String,kicker:String,modifier:Modifier=Modifier,accent:Color=Navy) {
    Card(modifier,shape=RoundedCornerShape(16.dp),colors=CardDefaults.cardColors(containerColor=Color.White),border=androidx.compose.foundation.BorderStroke(1.dp,Border)) {
        Column(Modifier.fillMaxWidth().padding(13.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
            Text(kicker,color=Muted,fontSize=9.sp,fontWeight=FontWeight.Bold,letterSpacing=0.8.sp)
            Text(value,color=accent,fontSize=20.sp,fontWeight=FontWeight.Bold,maxLines=1)
            Text(label,color=Muted,fontSize=11.sp)
        }
    }
}
@Composable private fun Empty(t:String){Text(t,color=Color.Gray,modifier=Modifier.fillMaxWidth().padding(16.dp))}
@Composable private fun JobSummaryCard(job:Job,customer:String,registration:String) {
    val statusColor=if(job.status=="Completed")Green else Red
    Card(shape=RoundedCornerShape(16.dp),colors=CardDefaults.cardColors(containerColor=Color.White),border=androidx.compose.foundation.BorderStroke(1.dp,Border)) {
        Row(Modifier.fillMaxWidth().padding(14.dp),verticalAlignment=Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).background(Pale,RoundedCornerShape(12.dp)),contentAlignment=Alignment.Center){Text("⚒",color=Navy,fontSize=18.sp)}
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                Text(customer,fontWeight=FontWeight.Bold,color=Navy,fontSize=14.sp,maxLines=1)
                Text("$registration  •  ${job.description}",color=Muted,fontSize=12.sp,maxLines=1)
                Text("${job.id}  •  ${job.startDate}",color=Muted,fontSize=10.sp)
            }
            Spacer(Modifier.width(8.dp))
            Box(Modifier.background(statusColor.copy(alpha=.10f),RoundedCornerShape(50)).padding(horizontal=9.dp, vertical=6.dp)) {
                Text(job.status,color=statusColor,fontSize=10.sp,fontWeight=FontWeight.Bold,maxLines=1)
            }
        }
    }
}

@Composable private fun CustomersScreen(s:GarageStore){ var show by remember{mutableStateOf(false)}; Column(Modifier.fillMaxSize().padding(16.dp)){Row(verticalAlignment=Alignment.CenterVertically){Text("Customers & vehicles",fontSize=20.sp,fontWeight=FontWeight.Bold,color=Navy,modifier=Modifier.weight(1f));Button(onClick={show=true}){Text("+ Add")}};Spacer(Modifier.height(8.dp));LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)){items(s.customers){c->val cars=s.vehicles.filter{it.customerId==c.id};Card(colors=CardDefaults.cardColors(containerColor=Color.White)){Column(Modifier.padding(14.dp)){Text(c.name,fontWeight=FontWeight.Bold,color=Navy);Text(listOf(c.phone,c.email,c.address).filter{it.isNotBlank()}.joinToString(" • "),fontSize=12.sp,color=Color.Gray);cars.forEach{Text("${it.reg} — ${it.make} ${it.model} • ${it.mileage} miles",fontSize=12.sp)}}}}};if(s.customers.isEmpty())Empty("Add a customer to get started.")};if(show) CustomerDialog(onDismiss={show=false},onSave={c,v->s.addCustomer(c);if(v!=null)s.addVehicle(v);show=false}) }
@Composable private fun CustomerDialog(onDismiss:()->Unit,onSave:(Customer,Vehicle?)->Unit){var name by remember{mutableStateOf("")};var phone by remember{mutableStateOf("")};var email by remember{mutableStateOf("")};var address by remember{mutableStateOf("")};var reg by remember{mutableStateOf("")};var make by remember{mutableStateOf("")};var model by remember{mutableStateOf("")};var mileage by remember{mutableStateOf("")}; AlertDialog(onDismissRequest=onDismiss,title={Text("Add customer and vehicle")},text={Column(Modifier.heightIn(max=480.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(7.dp)){FieldText("Customer name",name){name=it};FieldText("Telephone",phone){phone=it};FieldText("Email",email){email=it};FieldText("Address",address){address=it};Divider();Text("Vehicle (optional)",fontWeight=FontWeight.Bold);FieldText("Registration",reg){reg=it};FieldText("Make",make){make=it};FieldText("Model",model){model=it};FieldText("Mileage",mileage,true){mileage=it}}},confirmButton={TextButton(onClick={if(name.isNotBlank()){val id="CUS-${System.currentTimeMillis()}";val customer=Customer(id,name,phone,email,address);val vehicle=if(reg.isNotBlank()||make.isNotBlank()||model.isNotBlank()) Vehicle("VEH-${System.currentTimeMillis()}",id,reg.uppercase(),make,model,mileage,"") else null;onSave(customer,vehicle)}}){Text("Save")}},dismissButton={TextButton(onClick=onDismiss){Text("Cancel")}}) }

@Composable private fun QuotesScreen(s:GarageStore){var show by remember{mutableStateOf(false)};Column(Modifier.fillMaxSize().padding(16.dp)){Row(verticalAlignment=Alignment.CenterVertically){Text("Repair quotes",fontSize=20.sp,fontWeight=FontWeight.Bold,color=Navy,modifier=Modifier.weight(1f));Button(onClick={show=true},enabled=s.customers.isNotEmpty()){Text("+ New quote")}};Spacer(Modifier.height(8.dp));LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)){items(s.quotes.reversed()){q->val c=s.customers.find{it.id==q.customerId};val v=s.vehicles.find{it.id==q.vehicleId};Card(colors=CardDefaults.cardColors(containerColor=Color.White)){Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){Row{Column(Modifier.weight(1f)){Text(q.id,fontWeight=FontWeight.Bold,color=Navy);Text("${c?.name ?: "Customer"} • ${v?.reg ?: "Vehicle"}",fontSize=12.sp,color=Color.Gray)};Text(gbp(q.total),fontWeight=FontWeight.Bold,color=Navy)};Text("${q.service} • ${q.date}",fontSize=12.sp);Text(q.status,color=Green,fontSize=12.sp);if(q.status=="Draft"||q.status=="Accepted")Button(onClick={s.convert(q)},modifier=Modifier.fillMaxWidth()){Text("Convert to invoice & create job")}}}}};if(s.quotes.isEmpty())Empty("No quotes yet.")};if(show) QuoteDialog(s,onDismiss={show=false},onSave={s.addQuote(it);show=false}) }
@Composable private fun QuoteDialog(s:GarageStore,onDismiss:()->Unit,onSave:(Quote)->Unit){var customerId by remember{mutableStateOf(s.customers.firstOrNull()?.id?:"")};var vehicleId by remember{mutableStateOf("")};var service by remember{mutableStateOf("General repair")};var hours by remember{mutableStateOf("1")};var rate by remember{mutableStateOf("60")};var parts by remember{mutableStateOf("0")};var travel by remember{mutableStateOf("0")};var discount by remember{mutableStateOf("0")};var vatOn by remember{mutableStateOf(false)};var vatRate by remember{mutableStateOf("20")};var notes by remember{mutableStateOf("")};var accepted by remember{mutableStateOf(false)};val labour=safeNum(hours)*safeNum(rate);val sub=labour+safeNum(parts)+safeNum(travel);val taxable=(sub-safeNum(discount).coerceAtMost(sub)).coerceAtLeast(0.0);val total=taxable+if(vatOn)taxable*safeNum(vatRate)/100 else 0.0;val cars=s.vehicles.filter{it.customerId==customerId}; AlertDialog(onDismissRequest=onDismiss,title={Text("Create repair quote")},text={Column(Modifier.heightIn(max=540.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(7.dp)){Text("Customer",fontWeight=FontWeight.Bold);s.customers.forEach{c->Row(verticalAlignment=Alignment.CenterVertically){RadioButton(selected=customerId==c.id,onClick={customerId=c.id;vehicleId=""});Text(c.name)}};Text("Vehicle",fontWeight=FontWeight.Bold);if(cars.isEmpty())Text("No vehicle saved for this customer",fontSize=12.sp,color=Color.Gray) else cars.forEach{v->Row(verticalAlignment=Alignment.CenterVertically){RadioButton(selected=vehicleId==v.id,onClick={vehicleId=v.id});Text("${v.reg} ${v.make} ${v.model}")}};FieldText("Service / repair",service){service=it};Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){Box(Modifier.weight(1f)){FieldText("Labour hours",hours,true){hours=it}};Box(Modifier.weight(1f)){FieldText("Hourly rate £",rate,true){rate=it}}};FieldText("Parts £",parts,true){parts=it};FieldText("Travel / call-out £",travel,true){travel=it};FieldText("Discount £",discount,true){discount=it};Row(verticalAlignment=Alignment.CenterVertically){Checkbox(checked=vatOn,onCheckedChange={vatOn=it});Text("Apply VAT");if(vatOn)Box(Modifier.weight(1f)){FieldText("VAT %",vatRate,true){vatRate=it}}};FieldText("Repair notes",notes){notes=it};Row(verticalAlignment=Alignment.CenterVertically){Checkbox(checked=accepted,onCheckedChange={accepted=it});Text("Mark quote as accepted")};Text("Total: ${gbp(total)}",fontWeight=FontWeight.Bold,color=Green,fontSize=20.sp)}},confirmButton={TextButton(onClick={if(customerId.isNotBlank())onSave(Quote("QT-${(s.quotes.size+1).toString().padStart(4,'0')}",customerId,vehicleId,service,safeNum(hours),safeNum(rate),safeNum(parts),safeNum(travel),safeNum(discount),safeNum(vatRate),vatOn,notes,today(),if(accepted)"Accepted" else "Draft",total))}){Text("Save quote")}},dismissButton={TextButton(onClick=onDismiss){Text("Cancel")}}) }

@Composable private fun InvoicesScreen(s:GarageStore,context:Context){var selected by remember{mutableStateOf<Invoice?>(null)};Column(Modifier.fillMaxSize().padding(16.dp)){Text("Invoices & payments",fontSize=20.sp,fontWeight=FontWeight.Bold,color=Navy);Spacer(Modifier.height(8.dp));LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)){items(s.invoices.reversed()){i->val c=s.customers.find{it.id==i.customerId};val balance=(i.total-i.paid).coerceAtLeast(0.0);Card(colors=CardDefaults.cardColors(containerColor=Color.White)){Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(i.id,fontWeight=FontWeight.Bold,color=Navy);Text(c?.name?:"Customer",fontSize=12.sp,color=Color.Gray)};Text(gbp(i.total),fontWeight=FontWeight.Bold)};Row{Text("${i.status} • Balance ${gbp(balance)}",fontSize=12.sp,color=if(balance==0.0)Green else Red,modifier=Modifier.weight(1f));TextButton(onClick={selected=i}){Text("Record payment")}};OutlinedButton(onClick={shareInvoice(context,s,i) },modifier=Modifier.fillMaxWidth()){Text("Create & share PDF invoice")}}}}};if(s.invoices.isEmpty())Empty("Convert an accepted quote into an invoice.")};selected?.let{inv->PaymentDialog(inv,onDismiss={selected=null},onSave={amount,method,note->s.addPayment(inv,amount,method,note);selected=null})} }
@Composable private fun PaymentDialog(i:Invoice,onDismiss:()->Unit,onSave:(Double,String,String)->Unit){var amount by remember{mutableStateOf((i.total-i.paid).coerceAtLeast(0.0).toString())};var method by remember{mutableStateOf("Bank transfer")};var note by remember{mutableStateOf("")};AlertDialog(onDismissRequest=onDismiss,title={Text("Record payment – ${i.id}")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){Text("Outstanding: ${gbp((i.total-i.paid).coerceAtLeast(0.0))}");FieldText("Amount received £",amount,true){amount=it};Text("Payment method");listOf("Cash","Card","Bank transfer","Other").forEach{Row(verticalAlignment=Alignment.CenterVertically){RadioButton(selected=method==it,onClick={method=it});Text(it)}};FieldText("Payment reference / note",note){note=it}}},confirmButton={TextButton(onClick={onSave(safeNum(amount),method,note)}){Text("Save payment")}},dismissButton={TextButton(onClick=onDismiss){Text("Cancel")}}) }
@Composable private fun JobsScreen(s:GarageStore){var selected by remember{mutableStateOf<Job?>(null)};Column(Modifier.fillMaxSize().padding(16.dp)){Text("Job cards",fontSize=20.sp,fontWeight=FontWeight.Bold,color=Navy);Spacer(Modifier.height(8.dp));LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)){items(s.jobs.reversed()){j->val c=s.customers.find{it.id==j.customerId};val v=s.vehicles.find{it.id==j.vehicleId};Card(Modifier.fillMaxWidth().clickable{selected=j},colors=CardDefaults.cardColors(containerColor=Color.White)){Column(Modifier.padding(14.dp)){Text("${j.id} • ${c?.name?:"Customer"}",fontWeight=FontWeight.Bold,color=Navy);Text("${v?.reg?:"Vehicle"} • ${j.description}",fontSize=12.sp,color=Color.Gray);Text("${j.status} • Started ${j.startDate}",fontSize=12.sp,color=if(j.status=="Completed")Green else Red)}}}};if(s.jobs.isEmpty())Empty("Jobs are created automatically when you convert quotes into invoices.")};selected?.let{j->JobDialog(j,onDismiss={selected=null},onSave={status,notes,mileage->s.updateJob(j,status,notes,mileage);selected=null})} }
@Composable private fun JobDialog(j:Job,onDismiss:()->Unit,onSave:(String,String,String)->Unit){var status by remember{mutableStateOf(j.status)};var notes by remember{mutableStateOf(j.notes)};var mileage by remember{mutableStateOf(j.mileage)};AlertDialog(onDismissRequest=onDismiss,title={Text("${j.id} – Job card")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){Text(j.description,fontWeight=FontWeight.Bold);Text("Started: ${j.startDate}");FieldText("Mileage",mileage,true){mileage=it};FieldText("Work completed / technician notes",notes){notes=it};listOf("In progress","Awaiting parts","Completed").forEach{Row(verticalAlignment=Alignment.CenterVertically){RadioButton(selected=status==it,onClick={status=it});Text(it)}}}},confirmButton={TextButton(onClick={onSave(status,notes,mileage)}){Text("Save job")}},dismissButton={TextButton(onClick=onDismiss){Text("Cancel")}}) }
@Composable private fun MoreScreen(onExport:()->Unit,onImport:()->Unit,onLock:()->Unit){Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){Text("Settings & backup",fontSize=20.sp,fontWeight=FontWeight.Bold,color=Navy);Text("Business details",fontWeight=FontWeight.Bold);Card(colors=CardDefaults.cardColors(containerColor=Color.White)){Column(Modifier.padding(14.dp)){Text("Heaton Auto Repairs",fontWeight=FontWeight.Bold);Text("49 Rice Hey Road, CH44 0DX",fontSize=12.sp);Text("Telephone: 07762 904126",fontSize=12.sp);Text("peteruzumaki2@gmail.com",fontSize=12.sp);Text("heaton-auto-repairs.netlify.app",fontSize=12.sp)}};Text("Cloud backup",fontWeight=FontWeight.Bold);Text("Export a JSON backup to Google Drive or another cloud-storage provider using the Android file picker. Import the file to restore your records on this or another device.",fontSize=13.sp,color=Color.Gray);Button(onClick=onExport,modifier=Modifier.fillMaxWidth()){Text("Export backup to Drive / files")};OutlinedButton(onClick=onImport,modifier=Modifier.fillMaxWidth()){Text("Restore from backup")};Divider();OutlinedButton(onClick=onLock,modifier=Modifier.fillMaxWidth()){Text("Lock app")};Text("Privacy: PIN-protected app access. Records are stored in the app's private local storage. Keep backup files secure.",fontSize=11.sp,color=Color.Gray)} }

@Composable private fun FieldText(label:String,value:String,numeric:Boolean=false,onChange:(String)->Unit){OutlinedTextField(value=value,onValueChange={onChange(if(numeric)it.filter{c->c.isDigit()||c=='.'} else it)},label={Text(label)},singleLine=true,modifier=Modifier.fillMaxWidth(),keyboardOptions=KeyboardOptions(keyboardType=if(numeric)KeyboardType.Decimal else KeyboardType.Text))}

private fun shareInvoice(context:Context,s:GarageStore,i:Invoice){
    val c=s.customers.find{it.id==i.customerId};val v=s.vehicles.find{it.id==i.vehicleId};val job=s.jobs.find{it.invoiceId==i.id};val lines=listOf("HEATON AUTO REPAIRS","49 Rice Hey Road, CH44 0DX","Tel: 07762 904126","Email: peteruzumaki2@gmail.com","","INVOICE ${i.id}","Date: ${i.date}","","BILL TO",c?.name?:"Customer",c?.address?:"",c?.phone?:"",c?.email?:"","","VEHICLE",listOfNotNull(v?.reg,v?.make,v?.model).joinToString(" "),"Mileage: ${job?.mileage.orEmpty()}","","DESCRIPTION",i.service,i.notes,"","Invoice total: ${gbp(i.total)}","Paid: ${gbp(i.paid)}","Balance due: ${gbp((i.total-i.paid).coerceAtLeast(0.0))}","","Thank you for your business.")
    val doc=PdfDocument();val page=doc.startPage(PdfDocument.PageInfo.Builder(595,842,1).create());val paint=Paint().apply{ textSize=12f; color=android.graphics.Color.DKGRAY };var y=55f;lines.forEachIndexed{idx,line->if(idx==0){paint.textSize=20f;paint.isFakeBoldText=true;paint.color=android.graphics.Color.rgb(23,45,67)}else if(line.startsWith("INVOICE")){paint.textSize=16f;paint.isFakeBoldText=true}else if(line in listOf("BILL TO","VEHICLE","DESCRIPTION")){paint.textSize=13f;paint.isFakeBoldText=true}else{paint.textSize=11f;paint.isFakeBoldText=false;paint.color=android.graphics.Color.DKGRAY};page.canvas.drawText(line.take(85),40f,y,paint);y+=if(line.isBlank())12f else 19f};doc.finishPage(page)
    val file=File(context.cacheDir,"${i.id}.pdf");file.outputStream().use{doc.writeTo(it)};doc.close();val uri=FileProvider.getUriForFile(context,"${context.packageName}.provider",file);val intent=Intent(Intent.ACTION_SEND).apply{type="application/pdf";putExtra(Intent.EXTRA_SUBJECT,"Heaton Auto Repairs invoice ${i.id}");putExtra(Intent.EXTRA_TEXT,"Please find attached your invoice from Heaton Auto Repairs.");putExtra(Intent.EXTRA_STREAM,uri);addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)};context.startActivity(Intent.createChooser(intent,"Share invoice via email or WhatsApp"))
}
