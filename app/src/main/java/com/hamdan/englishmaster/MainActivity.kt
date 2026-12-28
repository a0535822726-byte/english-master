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
                            Text("مثال: ${item.example}")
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

data class GrammarRule(val name: String, val explanation: String, val form: String, val example: String, val translation: String)

fun analyzeGrammar(text: String): List<GrammarRule> {
    val s = text.lowercase()
    val found = mutableListOf<GrammarRule>()
    fun add(rule: GrammarRule) { if (found.none { it.name == rule.name }) found.add(rule) }
    if (Regex("\\b(am|is|are)\\s+\\w+ing\\b").containsMatchIn(s))
        add(GrammarRule("Present Continuous — المضارع المستمر", "يُستخدم لحدث يحدث الآن أو خلال هذه الفترة.", "Subject + am/is/are + verb-ing", "She is reading now.", "هي تقرأ الآن."))
    if (Regex("\\b(did|was|were|yesterday|last)\\b").containsMatchIn(s) || Regex("\\b\\w+ed\\b").containsMatchIn(s))
        add(GrammarRule("Past Simple — الماضي البسيط", "يُستخدم لحدث انتهى في الماضي.", "Subject + verb 2 / verb-ed", "They visited the park yesterday.", "زاروا الحديقة أمس."))
    if (Regex("\\b(will|shall)\\s+\\w+\\b").containsMatchIn(s) || Regex("\\b(going to)\\b").containsMatchIn(s))
        add(GrammarRule("Future — المستقبل", "يُستخدم للتحدث عن أحداث مستقبلية أو قرارات وتوقعات.", "Subject + will + base verb", "I will study tomorrow.", "سأدرس غداً."))
    if (Regex("\\b(do|does|don't|doesn't)\\b").containsMatchIn(s) || Regex("\\b(always|usually|often|every day)\\b").containsMatchIn(s))
        add(GrammarRule("Present Simple — المضارع البسيط", "يُستخدم للعادات والحقائق والأمور المتكررة.", "Subject + base verb (مع s/es للغائب المفرد)", "He plays football every day.", "هو يلعب كرة القدم كل يوم."))
    if (Regex("\\b(has|have)\\s+\\w+(ed|en)\\b").containsMatchIn(s))
        add(GrammarRule("Present Perfect — المضارع التام", "يربط حدثاً ماضياً بالحاضر أو يصف تجربة.", "Subject + have/has + past participle", "She has finished her homework.", "لقد أنهت واجبها."))
    if (found.isEmpty() && text.isNotBlank())
        add(GrammarRule("لم أحدد قاعدة مؤكدة", "قد لا يحتوي النص على مؤشرات كافية، أو يحتاج إلى سياق أطول.", "أرسل جملة كاملة وواضحة.", "The sun is bright.", "الشمس ساطعة."))
    return found
}
