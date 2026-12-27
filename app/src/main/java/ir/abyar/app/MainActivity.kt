package ir.abyar.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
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

data class Resident(
    val name: String,
    val floor: String,
    val phone: String,
    val people: Int = 1
)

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
    val prefs = remember {
        context.getSharedPreferences("abyar_data", 0)
    }

    fun loadResidents(): List<Resident> {
        val arr = runCatching {
            JSONArray(prefs.getString("residents", "[]"))
        }.getOrNull() ?: JSONArray()

        return (0 until arr.length()).mapNotNull { i ->
            runCatching {
                val o = arr.getJSONObject(i)
                Resident(
                    o.optString("name"),
                    o.optString("floor"),
                    o.optString("phone"),
                    o.optInt("people", 1).coerceAtLeast(1)
                )
            }.getOrNull()
        }
    }

    var residents by remember { mutableStateOf(loadResidents()) }
    var name by remember { mutableStateOf("") }
    var floor by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var peopleText by remember { mutableStateOf("1") }
    var billText by remember { mutableStateOf("") }
    var shares by remember { mutableStateOf<List<Share>>(emptyList()) }
    var perPersonAmount by remember { mutableLongStateOf(0L) }
    var status by remember {
        mutableStateOf("اطلاعات واحدها را ثبت کنید؛ سپس هزینه هر نفر را وارد کنید.")
    }

    fun saveResidents(list: List<Resident>) {
        val arr = JSONArray()
        list.forEach { r ->
            arr.put(
                JSONObject()
                    .put("name", r.name)
                    .put("floor", r.floor)
                    .put("phone", r.phone)
                    .put("people", r.people)
            )
        }
        prefs.edit().putString("residents", arr.toString()).apply()
    }

    fun money(value: Long): String {
        return NumberFormat.getNumberInstance(Locale("fa", "IR"))
            .format(value) + " تومان"
    }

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
                    title = {
                        Text("آب‌یار", fontWeight = FontWeight.Bold)
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = androidx.compose.ui.graphics.Color(0xFF07545D),
                        titleContentColor = androidx.compose.ui.graphics.Color.White
                    )
                )
            }
        ) { padding ->

            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = androidx.compose.ui.graphics.Color(0xFFE2F3F1)
                    )
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(16.dp)
                    ) {
                        Text(
                            "مدیریت و تقسیم قبض آب",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "هزینه هر واحد بر اساس تعداد ساکنان محاسبه می‌شود."
                        )
                    }
                }

                Text(
                    "۱. ثبت اطلاعات واحد",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("نام و نام خانوادگی سرپرست") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = floor,
                    onValueChange = { floor = it },
                    label = { Text("طبقه / شماره واحد") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("شماره موبایل با کد کشور") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone
                    )
                )

                OutlinedTextField(
                    value = peopleText,
                    onValueChange = {
                        peopleText = it.filter(Char::isDigit)
                    },
                    label = { Text("تعداد افراد ساکن در واحد") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number
                    )
                )

                Button(
                    onClick = {
                        val people = peopleText.toIntOrNull()

                        if (
                            name.isBlank() ||
                            floor.isBlank() ||
                            phone.isBlank() ||
                            people == null ||
                            people <= 0
                        ) {
                            status = "لطفاً تمام اطلاعات را صحیح وارد کنید."
                        } else {
                            val updated = residents + Resident(
                                name.trim(),
                                floor.trim(),
                                phone.trim(),
                                people
                            )

                            residents = updated
                            saveResidents(updated)

                            name = ""
                            floor = ""
                            phone = ""
                            peopleText = "1"
                            shares = emptyList()

                            status = "واحد با موفقیت ثبت شد."
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("افزودن واحد")
                }

                if (residents.isNotEmpty()) {
                    Text(
                        "فهرست واحدها (${residents.size} واحد)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    residents.forEachIndexed { index, r ->
                        Card {
                            Row(
                                Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        r.name,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        "طبقه ${r.floor} • ${r.people} نفر",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        r.phone,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }

                                TextButton(
                                    onClick = {
                                        val updated = residents.toMutableList()
                                        updated.removeAt(index)
                                        residents = updated
                                        saveResidents(updated)
                                        shares = emptyList()
                                    }
                                ) {
                                    Text("حذف")
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()

                Text(
                    "۲. محاسبه هزینه آب",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                OutlinedTextField(
                    value = billText,
                    onValueChange = {
                        billText = it.filter(Char::isDigit)
                    },
                    label = {
                        Text("هزینه به‌ازای هر نفر (تومان)")
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number
                    )
                )

                Button(
                    onClick = {
                        val amount = billText.toLongOrNull()

                        when {
                            residents.isEmpty() -> {
                                status = "ابتدا واحدها را ثبت کنید."
                            }

                            amount == null || amount <= 0 -> {
                                status = "هزینه هر نفر را صحیح وارد کنید."
                            }

                            residents.any {
                                it.people.toLong() > Long.MAX_VALUE / amount
                            } -> {
                                status = "مبلغ واردشده بیش از حد مجاز است."
                            }

                            else -> {
                                shares = residents.map { r ->
                                    Share(
                                        r,
                                        amount * r.people.toLong()
                                    )
                                }

                                perPersonAmount = amount
                                status = "محاسبه با موفقیت انجام شد."
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("محاسبه سهم واحدها")
                }

                if (shares.isNotEmpty()) {
                    Card(
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                "نتیجه محاسبات",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )

                            Text(
                                "هزینه هر نفر: ${money(perPersonAmount)}"
                            )

                            Text(
                                "تعداد کل ساکنان: ${shares.sumOf { it.resident.people }}"
                            )

                            HorizontalDivider()

                            shares.forEach { s ->

                                Column(
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        s.resident.name,
                                        fontWeight = FontWeight.Bold
                                    )

                                    Text("طبقه / واحد: ${s.resident.floor}")
                                    Text("تعداد ساکنان: ${s.resident.people} نفر")
                                    Text("هزینه هر نفر: ${money(perPersonAmount)}")

                                    Text(
                                        "مبلغ کل این واحد: ${money(s.amount)}",
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )

                                    val msg =
                                        "سلام و وقت بخیر ${s.resident.name} عزیز 🌷\n" +
                                        "اطلاع‌رسانی سهم قبض آب\n" +
                                        "طبقه / واحد: ${s.resident.floor}\n" +
                                        "تعداد ساکنان: ${s.resident.people} نفر\n" +
                                        "هزینه هر نفر: ${money(perPersonAmount)}\n" +
                                        "مبلغ کل سهم واحد شما: ${money(s.amount)}\n" +
                                        "لطفاً در صورت امکان نسبت به پرداخت آن اقدام فرمایید.\n" +
                                        "با سپاس از همکاری شما."

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                val number = s.resident.phone
                                                    .filter {
                                                        it.isDigit() || it == '+'
                                                    }

                                                val intent = Intent(
                                                    Intent.ACTION_SENDTO,
                                                    Uri.parse("smsto:$number")
                                                ).putExtra("sms_body", msg)

                                                runCatching {
                                                    context.startActivity(intent)
                                                }.onFailure {
                                                    status = "برنامه پیامک در دسترس نیست."
                                                }
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("پیامک")
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                val digits = s.resident.phone
                                                    .filter(Char::isDigit)

                                                val uri = Uri.parse(
                                                    "https://wa.me/$digits?text=" +
                                                        Uri.encode(msg)
                                                )

                                                runCatching {
                                                    context.startActivity(
                                                        Intent(Intent.ACTION_VIEW, uri)
                                                    )
                                                }.onFailure {
                                                    status = "ارسال واتساپ ممکن نیست."
                                                }
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("واتساپ")
                                        }
                                    }
                                }

                                HorizontalDivider()
                            }

                            Text(
                                "جمع کل هزینه‌ها: ${money(shares.sumOf { it.amount })}",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Text(
                    status,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    "نسخه آب‌یار • اطلاعات روی همین گوشی ذخیره می‌شود.",
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
