package ir.abyar.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Locale

data class Resident(val name: String, val floor: String, val phone: String)
data class Share(val resident: Resident, val amount: Long)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AbyarApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AbyarApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("abyar_data", 0) }
    fun loadResidents(): List<Resident> {
        val arr = runCatching { JSONArray(prefs.getString("residents", "[]")) }.getOrNull() ?: JSONArray()
        return (0 until arr.length()).mapNotNull { i ->
            runCatching {
                val o = arr.getJSONObject(i)
                Resident(o.optString("name"), o.optString("floor"), o.optString("phone"))
            }.getOrNull()
        }
    }
    var residents by remember { mutableStateOf(loadResidents()) }
    var name by remember { mutableStateOf("") }
    var floor by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var billText by remember { mutableStateOf("") }
    var shares by remember { mutableStateOf<List<Share>>(emptyList()) }
    var billAmount by remember { mutableLongStateOf(0L) }
    var status by remember { mutableStateOf("اطلاعات ساکنان را ثبت کنید؛ سپس مبلغ قبض را وارد کنید.") }

    fun saveResidents(list: List<Resident>) {
        val arr = JSONArray()
        list.forEach { r ->
            arr.put(JSONObject().put("name", r.name).put("floor", r.floor).put("phone", r.phone))
        }
        prefs.edit().putString("residents", arr.toString()).apply()
    }
    fun money(value: Long): String = NumberFormat.getNumberInstance(Locale("fa", "IR")).format(value) + " تومان"

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = androidx.compose.ui.graphics.Color(0xFF087F8C),
            secondary = androidx.compose.ui.graphics.Color(0xFF39AFA4),
            background = androidx.compose.ui.graphics.Color(0xFFF4F8F8),
            surface = androidx.compose.ui.graphics.Color.White
        )
    ) {
        Scaffold(
            topBar = {
                CenterAlignedTopAppBar(
                    title = { Text("آب‌یار", fontWeight = FontWeight.Bold) },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = androidx.compose.ui.graphics.Color(0xFF07545D),
                        titleContentColor = androidx.compose.ui.graphics.Color.White
                    )
                )
            }
        ) { padding ->
            Column(
                Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = androidx.compose.ui.graphics.Color(0xFFE2F3F1))) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Text("مدیریت و تقسیم قبض آب", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("تقسیم هزینه بر اساس تعداد نفرات؛ اطلاعات روی همین گوشی ذخیره می‌شود.", style = MaterialTheme.typography.bodyMedium)
                    }
                }

                Text("۱. ثبت ساکنان", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedTextField(name, { name = it }, label = { Text("نام و نام خانوادگی") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(floor, { floor = it }, label = { Text("طبقه / واحد") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(phone, { phone = it }, label = { Text("شماره موبایل با کد کشور") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                Button(
                    onClick = {
                        if (name.isBlank() || floor.isBlank() || phone.isBlank()) status = "لطفاً هر سه مشخصات ساکن را وارد کنید."
                        else {
                            val updated = residents + Resident(name.trim(), floor.trim(), phone.trim())
                            residents = updated
                            saveResidents(updated)
                            name = ""; floor = ""; phone = ""
                            status = "ساکن با موفقیت ذخیره شد."
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("افزودن ساکن") }

                if (residents.isNotEmpty()) {
                    Text("فهرست ساکنان (${residents.size} نفر)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    residents.forEachIndexed { index, r ->
                        Card {
                            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(r.name, fontWeight = FontWeight.SemiBold)
                                    Text("طبقه/واحد ${r.floor} • ${r.phone}", style = MaterialTheme.typography.bodySmall)
                                }
                                TextButton(onClick = {
                                    residents = residents.toMutableList().also { it.removeAt(index) }
                                    saveResidents(residents)
                                    shares = emptyList()
                                }) { Text("حذف") }
                            }
                        }
                    }
                }

                HorizontalDivider()
                Text("۲. ثبت مبلغ قبض و محاسبه", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = billText, onValueChange = { billText = it.filter(Char::isDigit) },
                    label = { Text("مبلغ کل قبض (تومان)") }, modifier = Modifier.fillMaxWidth(),
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                Button(
                    onClick = {
                        val amount = billText.toLongOrNull()
                        when {
                            residents.isEmpty() -> status = "ابتدا حداقل یک ساکن ثبت کنید."
                            amount == null || amount <= 0 -> status = "مبلغ قبض معتبر وارد کنید."
                            else -> {
                                // تقسیم دقیق: باقیمانده یک‌تومانی بین نفرات اول توزیع می‌شود تا جمع سهم‌ها برابر قبض بماند.
                                val base = amount / residents.size
                                val remainder = amount % residents.size
                                shares = residents.mapIndexed { i, r -> Share(r, base + if (i < remainder) 1 else 0) }
                                billAmount = amount
                                status = "محاسبه انجام شد؛ جمع سهم‌ها دقیقاً برابر مبلغ قبض است."
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("محاسبه سهم همه ساکنان") }

                if (shares.isNotEmpty()) {
                    Card(shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("نتیجه تقسیم قبض", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("مبلغ کل: ${money(billAmount)}")
                            Text("تعداد افراد: ${shares.size}")
                            HorizontalDivider()
                            shares.forEach { s ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(s.resident.name, fontWeight = FontWeight.SemiBold)
                                            Text("طبقه/واحد ${s.resident.floor}", style = MaterialTheme.typography.bodySmall)
                                        }
                                        Text(money(s.amount), fontWeight = FontWeight.Bold)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                val msg = "سلام و وقت بخیر ${s.resident.name} عزیز 🌷\nسهم شما از قبض آب این دوره مبلغ ${s.amount} تومان است. لطفاً در صورت امکان نسبت به پرداخت آن اقدام فرمایید. با سپاس از همکاری شما."
                                                val number = s.resident.phone.filter { it.isDigit() || it == '+' }
                                                val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$number")).putExtra("sms_body", msg)
                                                runCatching { context.startActivity(intent) }.onFailure { status = "برنامه پیامک در دسترس نیست." }
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) { Text("پیامک") }
                                        OutlinedButton(
                                            onClick = {
                                                val msg = "سلام و وقت بخیر ${s.resident.name} عزیز 🌷\nسهم شما از قبض آب این دوره مبلغ ${s.amount} تومان است. لطفاً در صورت امکان نسبت به پرداخت آن اقدام فرمایید. با سپاس از همکاری شما."
                                                val digits = s.resident.phone.filter(Char::isDigit)
                                                val uri = Uri.parse("https://wa.me/$digits?text=" + Uri.encode(msg))
                                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                                                    .onFailure { status = "برای ارسال از واتساپ، نصب بودن واتساپ و معتبر بودن شماره را بررسی کنید." }
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) { Text("واتساپ") }
                                    }
                                }
                                HorizontalDivider()
                            }
                            Text("جمع سهم‌ها: ${money(shares.sumOf { it.amount })}", fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Text(status, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Text("نسخه آزمایشی ۱.۰ • پیام‌ها پیش از ارسال در برنامه پیامک یا واتساپ قابل بررسی‌اند.", style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}
