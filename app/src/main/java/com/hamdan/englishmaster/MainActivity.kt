package com.hamdan.englishmaster

import android.os.Bundle
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.Locale

class MainActivity : ComponentActivity() {
    private var tts: TextToSpeech? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) tts?.language = Locale.US
        }
        setContent { EnglishMasterScreen(onSpeak = { speak(it) }) }
    }
    private fun speak(text: String) {
        tts?.language = Locale.US
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "english_master")
    }
    override fun onDestroy() {
        tts?.stop(); tts?.shutdown(); super.onDestroy()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EnglishMasterScreen(onSpeak: (String) -> Unit) {
    val context = LocalContext.current
    var passage by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("اختر صورة لقراءة النص الإنجليزي، أو اكتب النص بنفسك.") }
    var busy by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            busy = true
            status = "جارٍ استخراج الكلمات من الصورة..."
            try {
                val image = InputImage.fromFilePath(context, uri)
                TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).process(image)
                    .addOnSuccessListener { result ->
                        passage = result.text
                        status = if (passage.isBlank()) "لم أجد نصاً واضحاً. جرّب صورة أوضح." else "تم استخراج النص. راجعه لأن جودة الصورة تؤثر في الدقة."
                        busy = false
                    }
                    .addOnFailureListener { status = "تعذر قراءة الصورة: ${it.localizedMessage}"; busy = false }
            } catch (e: Exception) {
                status = "تعذر فتح الصورة: ${e.localizedMessage}"; busy = false
            }
        }
    }
    val analysis = remember(passage) { analyzeGrammar(passage) }
    MaterialTheme(colorScheme = darkColorScheme(primary = androidx.compose.ui.graphics.Color(0xFFB9A15A), background = androidx.compose.ui.graphics.Color(0xFF101713), surface = androidx.compose.ui.graphics.Color(0xFF1A251F))) {
        Scaffold(containerColor = MaterialTheme.colorScheme.background, topBar = {
            TopAppBar(title = { Text("English Master", fontWeight = FontWeight.Bold) }, colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface, titleContentColor = MaterialTheme.colorScheme.primary))
        }) { padding ->
            Column(Modifier.padding(padding).padding(16.dp).fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("معلّمك للغة الإنجليزية", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Text("صوّر صفحة أو اختر صورة، واستخرج النص ثم استمع إليه وافهم قواعده.")
                Button(onClick = { picker.launch("image/*") }, modifier = Modifier.fillMaxWidth(), enabled = !busy) { Text(if (busy) "جارٍ التحليل..." else "اختيار صورة من الجهاز") }
                Text(status, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(value = passage, onValueChange = { passage = it }, modifier = Modifier.fillMaxWidth().heightIn(min = 150.dp), label = { Text("النص الإنجليزي") }, placeholder = { Text("Paste or type English here...") })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { if (passage.isNotBlank()) onSpeak(passage) }, modifier = Modifier.weight(1f)) { Text("اقرأ النص كاملاً") }
                    OutlinedButton(onClick = { passage = "" }, modifier = Modifier.weight(1f)) { Text("مسح") }
                }
                Text("القواعد الموجودة في النص", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                if (analysis.isEmpty()) Text("اكتب نصاً إنجليزياً أو استخرج نصاً من صورة لعرض القواعد المحتملة.")
                analysis.forEach { item ->
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(item.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Text(item.explanation)
                            Text("التركيب: ${item.form}", fontWeight = FontWeight.SemiBold)
                            Text("النفي: ${item.negative}")
                            Text("السؤال: ${item.question}")
                            Text("مثال: ${item.example}")
                            Text("كيف تميّزها؟ ${item.clue}")
                            Text("المعنى: ${item.translation}")
                            Text("ملاحظة: التحليل آلي مبدئي؛ قد يخطئ إذا كان السياق غير واضح.", style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { onSpeak(item.example) }) { Text("استمع للمثال") }
                        }
                    }
                }
                Text("تنبيه: قراءة الصور وتحليل القواعد يعملان على الجهاز بعد تثبيت التطبيق، وقد تحتاج ميزة التعرف على النص إلى اتصال أول مرة لتنزيل مكوّن Google ML Kit.")
            }
        }
    }
}

data class GrammarRule(
    val name: String, val explanation: String, val form: String,
    val negative: String, val question: String, val example: String,
    val translation: String, val clue: String
)

fun analyzeGrammar(text: String): List<GrammarRule> {
    val s = text.lowercase()
    val found = mutableListOf<GrammarRule>()
    fun add(r: GrammarRule) { if (found.none { it.name == r.name }) found.add(r) }

    if (Regex("\\b(am|is|are)\\s+\\w+ing\\b").containsMatchIn(s)) add(GrammarRule(
        "Present Continuous — المضارع المستمر",
        "لحدث يحدث الآن أو لفترة مؤقتة. من علاماته now وat the moment.",
        "فاعل + am/is/are + فعل-ing",
        "فاعل + am/is/are + not + فعل-ing",
        "Am/Is/Are + الفاعل + فعل-ing؟",
        "She is reading now.", "هي تقرأ الآن.",
        "ابحث عن am/is/are وبعدها فعل ينتهي بـ ing."
    ))
    if (Regex("\\b(did|yesterday|ago|last)\\b").containsMatchIn(s) || Regex("\\b\\w+ed\\b").containsMatchIn(s)) add(GrammarRule(
        "Past Simple — الماضي البسيط",
        "لحدث بدأ وانتهى في الماضي. من علاماته yesterday وlast week وago.",
        "فاعل + التصريف الثاني للفعل",
        "فاعل + did not + المصدر",
        "Did + الفاعل + المصدر؟",
        "They visited the park yesterday.", "زاروا الحديقة أمس.",
        "وجود did أو كلمة زمن ماضٍ علامة محتملة."
    ))
    if (Regex("\\b(will|shall)\\s+\\w+\\b").containsMatchIn(s) || "going to" in s) add(GrammarRule(
        "Future — المستقبل",
        "للتحدث عن المستقبل والتوقعات والقرارات.",
        "فاعل + will + المصدر",
        "فاعل + will not + المصدر",
        "Will + الفاعل + المصدر؟",
        "I will study tomorrow.", "سأدرس غداً.",
        "انتبه إلى will أو تركيب be going to."
    ))
    if (Regex("\\b(do|does|don't|doesn't|always|usually|often)\\b").containsMatchIn(s) || "every day" in s) add(GrammarRule(
        "Present Simple — المضارع البسيط",
        "للعادات والحقائق والأمور المتكررة.",
        "فاعل + المصدر؛ ونضيف s/es مع he/she/it",
        "فاعل + do/does not + المصدر",
        "Do/Does + الفاعل + المصدر؟",
        "He plays football every day.", "هو يلعب كرة القدم كل يوم.",
        "لاحظ do/does أو كلمات التكرار، ولا تضف s بعد does."
    ))
    if (Regex("\\b(has|have)\\s+\\w+(ed|en)\\b").containsMatchIn(s)) add(GrammarRule(
        "Present Perfect — المضارع التام",
        "لحدث ماضٍ له صلة بالحاضر أو تجربة دون تحديد وقت ماضٍ منتهٍ.",
        "فاعل + have/has + التصريف الثالث",
        "فاعل + have/has not + التصريف الثالث",
        "Have/Has + الفاعل + التصريف الثالث؟",
        "She has finished her homework.", "لقد أنهت واجبها.",
        "ابحث عن have/has متبوعة بالتصريف الثالث."
    ))
    if (Regex("\\b(can|could|should|must|may|might)\\s+\\w+\\b").containsMatchIn(s)) add(GrammarRule(
        "Modal Verbs — الأفعال الناقصة",
        "تعبّر عن القدرة أو النصيحة أو الإلزام أو الاحتمال.",
        "فاعل + can/could/should/must + المصدر",
        "فاعل + modal + not + المصدر",
        "Modal + الفاعل + المصدر؟",
        "You should study carefully.", "ينبغي أن تدرس بعناية.",
        "يأتي بعدها الفعل بصيغته الأساسية دون s أو to."
    ))
    if (Regex("\\b(am|is|are|was|were)\\s+\\w+ed\\b").containsMatchIn(s)) add(GrammarRule(
        "Passive Voice — المبني للمجهول",
        "نستخدمه عندما نهتم بالفعل أو بالشيء الذي وقع عليه الفعل أكثر من الفاعل.",
        "المفعول به + be + التصريف الثالث",
        "المفعول به + be + not + التصريف الثالث",
        "Be + المفعول به + التصريف الثالث؟",
        "The room was cleaned.", "تم تنظيف الغرفة.",
        "ابحث عن be متبوعة بالتصريف الثالث؛ وقد يتغير الزمن."
    ))
    if (found.isEmpty() && text.isNotBlank()) add(GrammarRule(
        "لم أحدد قاعدة بوضوح",
        "قد يحتاج النص إلى جملة أطول أو سياق أوضح. التحليل هنا مبدئي ولا يفهم كل المعاني.",
        "أرسل جملة كاملة مع سياقها.",
        "مثال نفي: I do not play.",
        "مثال سؤال: Do you play?",
        "The sun is bright.", "الشمس ساطعة.",
        "لا تعتمد على نتيجة آلية واحدة للحكم على القاعدة."
    ))
    return found
}
