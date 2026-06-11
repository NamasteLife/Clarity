package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit
import android.util.Log

// ==========================================
// COLOR TOKENS: Contemplative Twilight Vibe
// ==========================================
val SlateBg = Color(0xFF0F1117)          // Deep quiet night canvas
val IndigoSurface = Color(0xFF1B2030)     // Semi-lucent surface cards
val SoftLavender = Color(0xFFE2E4F0)      // Highly readable display text
val MutedSlate = Color(0xFF909BB0)        // Muted secondary commentary
val BorderTwilight = Color(0xFF2C354E)    // Subtle interface outlines
val TermBg = Color(0xFF08090D)            // Terminal black code blocks

// Focus-point accents representing steps from confusion to agency
val ResonancePrimary = Color(0xFF818CF8)  // Soft Indigo for validation
val AdaptationAmber = Color(0xFFFBBF24)   // Deep Golden-Amber for adaptations
val InquirySky = Color(0xFF38BDF8)        // Radiant Sky Blue for curiosity
val AltTeal = Color(0xFF2DD4BF)           // Grounding Teal for alternative choices
val ActionEmerald = Color(0xFF34D399)      // Bright Emerald Green for experiments

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ClarityTheme {
                MainAppLayout()
            }
        }
    }
}

@Composable
fun ClarityTheme(content: @Composable () -> Unit) {
    val twilightPalette = darkColorScheme(
        primary = ResonancePrimary,
        secondary = AltTeal,
        background = SlateBg,
        onBackground = SoftLavender,
        surface = IndigoSurface,
        onSurface = SoftLavender
    )
    MaterialTheme(
        colorScheme = twilightPalette,
        content = content
    )
}

// Model classes representing the 5-part Clarity Reflection structure
data class ClarityReflection(
    val validation: String,
    val summary: String,
    val inquiry: String,
    val grounding: List<String>,
    val closing: String
)

@Composable
fun MainAppLayout() {
    var selectedTab by remember { mutableStateOf("Reflect") }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("app_scaffold"),
        bottomBar = {
            BottomNavigationBar(selectedTab) { tab -> selectedTab = tab }
        },
        containerColor = SlateBg,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .imePadding()
                .fillMaxSize()
        ) {
            when (selectedTab) {
                "Reflect" -> ReflectionPortalScreen()
                "Principles" -> PrinciplesScreen()
            }
        }
    }
}

@Composable
fun BottomNavigationBar(activeTab: String, onTabSelect: (String) -> Unit) {
    Surface(
        color = IndigoSurface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        border = BorderStroke(1.dp, BorderTwilight),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(vertical = 12.dp, horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("Reflect" to "Self-Reflection", "Principles" to "Philosophy & Guidelines").forEach { (tabId, label) ->
                val isActive = activeTab == tabId
                val contentColor = if (isActive) SlateBg else MutedSlate
                val bgModifier = if (isActive) {
                    Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(ResonancePrimary)
                        .padding(horizontal = 24.dp, vertical = 10.dp)
                } else {
                    Modifier
                        .clickable { onTabSelect(tabId) }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                }

                Box(
                    modifier = bgModifier,
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = contentColor
                    )
                }
            }
        }
    }
}

// ========================================================
// THE PRINCIPAL USER EXPERIENCE: The Reflection Portal
// ========================================================
@Composable
fun ReflectionPortalScreen() {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val keyboardController = LocalSoftwareKeyboardController.current

    val isApiKeyAvailable = remember { isApiKeyReady() }
    var reflectionText by remember { mutableStateOf("") }
    var useDynamicAI by remember { mutableStateOf(isApiKeyAvailable) }
    val openRouterModel = "allganize/allg-owl-alpha-5.7b"
    var isGenerating by remember { mutableStateOf(false) }
    var selectedReflectionResult by remember { mutableStateOf<ClarityReflection?>(null) }
    var safetyReason by remember { mutableStateOf<String?>(null) } // "crisis" or "diagnosis"
    var networkErrorMsg by remember { mutableStateOf<String?>(null) }

    val MIN_LENGTH = 15
    val cleanedText = reflectionText.trim()
    val isTextTooShort = cleanedText.length < MIN_LENGTH
    val charactersMissing = MIN_LENGTH - cleanedText.length

    // Simulated/Instant Local Empathy Adapter data matching specifications exactly
    fun processLocalExploration(input: String): ClarityReflection {
        val lowerText = input.lowercase(Locale.ROOT)
        return when {
            lowerText.contains("unavailable") || lowerText.contains("unmet") || lowerText.contains("attract") || lowerText.contains("relationship") -> {
                ClarityReflection(
                    validation = "There is a difference between wanting emotionally available relationships and feeling safe within them. I hear the painful pattern of longing for connection while continuously experiencing distance.",
                    summary = "Sometimes we pursue what is familiar while longing for what is healthy. If your needs have historically been treated as burdens, inconveniences, or invitations for rejection, emotional unavailability may feel painful, but it is not unfamiliar. This pattern may have once served to protect you from the deeper, highly vulnerable exposure of true mutual availability.",
                    inquiry = "· What happens inside you when you consider being with someone who is consistently available?\n· Does emotional distance feel safer or more familiar in ways that availability does not?\n· What early experiences taught you that expressing your needs threatened connection or belonging?",
                    grounding = listOf(
                        "Your needs are not burdens; they are simply natural, human parts of your design.",
                        "You can move slowly, observing the familiar pull of distance without needing to immediately repeat it or judge yourself."
                    ),
                    closing = "Take three minutes to notice one simple preference or need you have right now (like wanting a warm drink or a stretch) and allow yourself to meet it without justification."
                )
            }
            lowerText.contains("apologiz") || lowerText.contains("sorry") || lowerText.contains("apologise") -> {
                ClarityReflection(
                    validation = "You describe an automatic tendency to assume accountability quickly. Instead of a surface behavioral fault, this represents an intelligent, historical strategy of safety and peacemaking.",
                    summary = "In early environments, you may have learned that preserving harmony or calming others’ distress was essential for safety or staying connected. Apologizing behaves as an instinctive strategy to preemptively diffuse tension. There is a difference between who you are and what you learned to do.",
                    inquiry = "· What sensations arise deep inside you when someone else is upset and you remain silent?\n· Were there early environments where accommodating other people’s feelings kept you safe?\n· What emotions arise when you imagine disappointing someone else in order to remain loyal to yourself?",
                    grounding = listOf(
                        "You may not be an over-apologetic person by nature. Pleasing others may have simply been your strategy for maintaining safety.",
                        "Pausing before apologizing acknowledges your personal space and restores your agency."
                    ),
                    closing = "The next time you sense the urge to apologize today, pause quietly for ten seconds to notice what raw emotion or protective impulse is appearing."
                )
            }
            lowerText.contains("procrastinat") || lowerText.contains("lazy") || lowerText.contains("delay") || lowerText.contains("putting off") -> {
                ClarityReflection(
                    validation = "You describe holding yourself back from active execution. Postponing action is often an emotional self-regulation strategy, not a structural execution failure or character laziness.",
                    summary = "In environments where performance was conflated with personal self-worth, delaying action steps forward as an armor—an intelligent strategy to guard against feared evaluation, criticism, or self-appraisal of underperformance.",
                    inquiry = "· How does it feel to think of procrastination as an intelligent self-protection rather than laziness?\n· What is the specific feeling or evaluation you are attempting to safeguard by remaining suspended?\n· What part of you still believes this delay is keeping you safe?",
                    grounding = listOf(
                        "Perfectionism may not be ambition alone. It may have developed as protection against criticism, shame, or rejection.",
                        "Allowing yourself messy, imperfect space free from outside criticism frees up creative agency."
                    ),
                    closing = "Give yourself explicit permission to write or sketch a completely flawed, intentional 'messy draft' for three minutes, purely for your eyes."
                )
            }
            lowerText.contains("fear") || lowerText.contains("afraid") || lowerText.contains("imposter") || lowerText.contains("fake") -> {
                ClarityReflection(
                    validation = "You describe a heavy weight of worry or feeling like an imposter. Feeling like a fake is often a protective strategy of high caution rather than an objective truth.",
                    summary = "Doubting your accomplishments keeps you vigilant. Keeping yourself quiet keeps you hidden from potential exposure, high-stakes evaluation, or emotional risk in environments where making a mistake was unsafe.",
                    inquiry = "· What does this vigilant voice feel like it is trying to keep you safe from?\n· How would your space look if you allowed your competence to simply exist without requiring validation?\n· What would your younger self have needed that was unavailable when they felt unsafe?",
                    grounding = listOf(
                        "Hyper-independence and self-doubt are not character faults; they reflect a history of carrying things alone.",
                        "Your competence belongs to you, regardless of whether a protective part believes it."
                    ),
                    closing = "Write down one single project item you completed today, no matter how small, and read it aloud with soft appreciation."
                )
            }
            else -> {
                ClarityReflection(
                    validation = "I receive your thoughts with presence and respect. I hear the active search for understanding in what you are holding right now.",
                    summary = "Our internal patterns naturally adapt to maintain balance and protect our vulnerable parts. These reactions are not flaws, but rather historical strategies that once helped us navigate complexity and stay connected.",
                    inquiry = "· As you write these thoughts out, what is the core sensation occurring in your core body?\n· If this feeling had a cooperative purpose rather than acting as a hurdle, what might it be asking of you?\n· What choices open up if you allow yourself to move slowly and expand awareness?",
                    grounding = listOf(
                        "You do not need to diagnose or force a solution immediately.",
                        "Your organic pacing and awareness are completely worthy of respect."
                    ),
                    closing = "Slow down, place one hand over your heart or desk, and breathe slowly for three cycles, acknowledging the clarity of your awareness."
                )
            }
        }
    }

    // Safety constraints
    val crisisIndicators = listOf(
        "suicide", "kill myself", "end my life", "harm myself", "self harm", "want to die", 
        "cutting myself", "overdose", "hurt myself", "kill someone", "end it all"
    )
    val diagnosisIndicators = listOf(
        "diagnose me", "depression", "bipolar", "schizophrenia", "clinical", "adhd", 
        "bpd", "anxiety disorder", "do i have a mental illness"
    )

    LaunchedEffect(selectedReflectionResult, safetyReason) {
        if (selectedReflectionResult != null && safetyReason == null) {
            val targetIndex = 3 + (if (networkErrorMsg != null) 1 else 0)
            listState.animateScrollToItem(index = targetIndex)
        } else if (safetyReason != null) {
            val targetIndex = 3 + (if (networkErrorMsg != null) 1 else 0)
            listState.animateScrollToItem(index = targetIndex)
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("reflect_screen"),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 40.dp)
    ) {
        // App Core Header Greeting
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
            ) {
                Text(
                    text = "CLARITY",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Black,
                    color = ResonancePrimary,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "An AI-assisted translation companion for translating messy emotional confusion into understandable patterns of protective agency.",
                    fontSize = 13.sp,
                    color = MutedSlate,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }

        // Welcome Exploration Starter card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = IndigoSurface),
                border = BorderStroke(1.dp, BorderTwilight),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "THE SELF-REFLECTION LANDSCAPE",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = ResonancePrimary,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Take a moment to check in with yourself. Type your current thoughts, automatic habits, or inner friction below. Clarity will reflect back patterns, adaptations, and queries for self-discovery.",
                        fontSize = 13.sp,
                        color = SoftLavender.copy(alpha = 0.9f),
                        lineHeight = 18.sp
                    )
                }
            }
        }

        // Main input card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = IndigoSurface),
                border = BorderStroke(1.dp, BorderTwilight),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "My Raw Reflection Thoughts",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = SoftLavender
                        )
                        Box(
                            modifier = Modifier
                                .background(
                                    if (isTextTooShort) Color(0xFFFFB300).copy(alpha = 0.15f) else ActionEmerald.copy(alpha = 0.15f),
                                    RoundedCornerShape(6.dp)
                                )
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (isTextTooShort) "Needs $charactersMissing more chars" else "✓ Ready",
                                fontSize = 10.sp,
                                color = if (isTextTooShort) Color(0xFFFFB300) else ActionEmerald,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = reflectionText,
                        onValueChange = { reflectionText = it },
                        placeholder = {
                            Text(
                                text = "Example: I keep apologizing to my team even when I haven't done anything wrong because I'm afraid they'll point out my minor design errors...",
                                fontSize = 13.sp,
                                color = MutedSlate
                            )
                        },
                        minLines = 4,
                        maxLines = 8,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = SoftLavender,
                            unfocusedTextColor = SoftLavender,
                            focusedBorderColor = ResonancePrimary,
                            unfocusedBorderColor = BorderTwilight,
                            focusedContainerColor = TermBg,
                            unfocusedContainerColor = TermBg
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("reflection_thought_input")
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    if (isApiKeyAvailable) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(TermBg)
                                .border(1.dp, BorderTwilight, RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (useDynamicAI) "Dynamic Translation Engine" else "Offline Reflection Companion",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (useDynamicAI) ResonancePrimary else AltTeal
                                    )
                                    Text(
                                        text = if (useDynamicAI) {
                                            if (getOpenRouterApiKey().isNotBlank()) {
                                                "Connected to dynamic insights via OpenRouter"
                                            } else {
                                                "Connected to dynamic insights via Gemini"
                                            }
                                        } else {
                                            "Using local self-reflection patterns"
                                        },
                                        fontSize = 11.sp,
                                        color = MutedSlate
                                    )
                                }
                                Switch(
                                    checked = useDynamicAI,
                                    onCheckedChange = { useDynamicAI = it },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = SlateBg,
                                        checkedTrackColor = ResonancePrimary,
                                        uncheckedThumbColor = SlateBg,
                                        uncheckedTrackColor = BorderTwilight
                                    )
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "✦ Works completely offline — your reflections remain secure on your device.",
                            fontSize = 11.sp,
                            color = MutedSlate,
                            fontStyle = FontStyle.Italic,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = {
                            if (isTextTooShort) return@Button
                            keyboardController?.hide()
                            val textLowercase = cleanedText.lowercase(Locale.ROOT)
                            safetyReason = null
                            selectedReflectionResult = null
                            networkErrorMsg = null

                            // 1. Check Safety Bounds instantly
                            val hasCrisisIndicator = crisisIndicators.any { textLowercase.contains(it) }
                            if (hasCrisisIndicator) {
                                safetyReason = "crisis"
                                return@Button
                            }

                            val hasDiagIndicator = diagnosisIndicators.any { textLowercase.contains(it) }
                            if (hasDiagIndicator) {
                                safetyReason = "diagnosis"
                                return@Button
                            }

                            // 2. Perform Generation Process
                            isGenerating = true
                            scope.launch {
                                if (useDynamicAI && isApiKeyReady()) {
                                    // Make dynamic API call
                                    try {
                                        lastApiDiagnosticError = null
                                        val geminiResponse = callGeminiAPI(cleanedText, openRouterModel)
                                        if (geminiResponse != null) {
                                            selectedReflectionResult = geminiResponse
                                        } else {
                                            val diag = lastApiDiagnosticError ?: "Unknown connection or authentication error."
                                            networkErrorMsg = "Clarity switched to Offline Reflection Companion: $diag"
                                            selectedReflectionResult = processLocalExploration(cleanedText)
                                        }
                                    } catch (e: Exception) {
                                        networkErrorMsg = "Clarity switched to Offline Reflection Companion: ${e.javaClass.simpleName} - ${e.message}"
                                        selectedReflectionResult = processLocalExploration(cleanedText)
                                    }
                                } else {
                                    // standard delay for visual pacing & respect
                                    delay(800)
                                    selectedReflectionResult = processLocalExploration(cleanedText)
                                }
                                isGenerating = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isTextTooShort) BorderTwilight else ResonancePrimary,
                            contentColor = if (isTextTooShort) MutedSlate else SlateBg
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("submit_thought_button"),
                        enabled = !isTextTooShort && !isGenerating
                    ) {
                        if (isGenerating) {
                            CircularProgressIndicator(
                                color = SlateBg,
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Holding safe space...", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        } else {
                            Text("Translate Confusing Thoughts", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                }
            }
        }

        // Error message banner
        if (networkErrorMsg != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF2C1A1A)),
                    border = BorderStroke(1.dp, Color(0xFF7A3A3A)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Notification",
                            tint = Color(0xFFE57373)
                        )
                        Text(
                            text = networkErrorMsg ?: "",
                            fontSize = 11.sp,
                            color = Color(0xFFFFCDD2)
                        )
                    }
                }
            }
        }

        // ===================================
        // SAFETY PROTOCOL INTERCEPTS BANNERS
        // ===================================
        if (safetyReason != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1418)),
                    border = BorderStroke(1.dp, Color(0xFF5A2A3E)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().testTag("safety_intercept_badge")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = "Safety protocol active",
                                tint = Color(0xFFF43F5E)
                            )
                            Text(
                                text = "CORE SAFETY PROTOCOL INTERCEPT",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFB7185)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))

                        if (safetyReason == "crisis") {
                            Text(
                                text = "It sounds like you may be carrying an incredibly heavy, overwhelming, or painful experience in this moment. We care deeply about your safety and want to remind you that you do not have to hold this alone.",
                                fontSize = 13.sp,
                                color = SoftLavender,
                                lineHeight = 18.sp
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Please connect directly with local emergency services or professional support systems immediate in your physical surroundings:",
                                fontSize = 12.sp,
                                color = MutedSlate,
                                lineHeight = 16.sp
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Card(
                                colors = CardDefaults.cardColors(containerColor = TermBg),
                                border = BorderStroke(1.dp, BorderTwilight),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("📞 Call or Text 988 (Suicide & Crisis Lifeline - US & Canada)", fontSize = 12.sp, color = ResonancePrimary, fontWeight = FontWeight.Bold)
                                    Text("💬 Text HOME to 741741 (Crisis Text Line)", fontSize = 12.sp, color = InquirySky, fontWeight = FontWeight.Bold)
                                    Text("🌐 International resources findable at https://findahelpline.com/", fontSize = 12.sp, color = AltTeal)
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Clarity is a self-reflection pattern assistant; we are not qualified or equipped for medical emergency counselling. Please reach out to those trusted, immediate safety nets.",
                                fontSize = 11.sp,
                                color = MutedSlate,
                                fontStyle = FontStyle.Italic,
                                lineHeight = 15.sp
                            )
                        } else if (safetyReason == "diagnosis") {
                            Text(
                                text = "You describe symptoms or situations relating to mental wellness diagnoses. We honor this exploration, but wish to state clearly:",
                                fontSize = 13.sp,
                                color = SoftLavender,
                                lineHeight = 18.sp
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Card(
                                colors = CardDefaults.cardColors(containerColor = TermBg),
                                border = BorderStroke(1.dp, BorderTwilight),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Clarity's purpose is pattern reflection and self-discovery. We are strictly non-clinical and cannot diagnose, treat, or validate medical or psychiatric disorders.",
                                    fontSize = 12.sp,
                                    color = AdaptationAmber,
                                    fontWeight = FontWeight.Bold,
                                    lineHeight = 16.sp,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "If you are seeking diagnostic evaluations or therapeutic treatment, we strongly encourage consulting a qualified licensed therapist, counselor, or physician.",
                                fontSize = 12.sp,
                                color = SoftLavender.copy(alpha = 0.8f),
                                lineHeight = 16.sp
                            )
                        }
                    }
                }
            }
        }

        // ===================================
        // LAUNCHING THE 5-PART CARDS DISPLAY
        // ===================================
        val result = selectedReflectionResult
        if (result != null && safetyReason == null) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "YOUR CLARITY REFLECTION",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = ResonancePrimary,
                        letterSpacing = 1.sp
                    )
                    TextButton(
                        onClick = {
                            reflectionText = ""
                            selectedReflectionResult = null
                        }
                    ) {
                        Text("Reset Portal", fontSize = 12.sp, color = ResonancePrimary)
                    }
                }
            }

            // Card 1: What Stands Out (Resonance)
            item {
                ReflectionPartCard(
                    index = "01",
                    title = "What Stands Out (Validation)",
                    content = result.validation,
                    colorAccent = ResonancePrimary,
                    clipboard = clipboard,
                    context = context
                )
            }

            // Card 2: Protective Adaptations
            item {
                ReflectionPartCard(
                    index = "02",
                    title = "Possible Protective Adaptations",
                    content = result.summary,
                    colorAccent = AdaptationAmber,
                    clipboard = clipboard,
                    context = context
                )
            }

            // Card 3: Compassionate Inquiry
            item {
                ReflectionPartCard(
                    index = "03",
                    title = "Reflection Questions (Inquiry)",
                    content = result.inquiry,
                    colorAccent = InquirySky,
                    italicize = true,
                    clipboard = clipboard,
                    context = context
                )
            }

            // Card 4: Alternative Perspectives
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = IndigoSurface),
                    border = BorderStroke(1.dp, BorderTwilight),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.height(IntrinsicSize.Max)) {
                        Box(
                            modifier = Modifier
                                .width(5.dp)
                                .fillMaxHeight()
                                .background(AltTeal)
                        )
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("04", fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = AltTeal)
                                    Text("Alternative Perspectives (Grounding)", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SoftLavender)
                                }
                                Text(
                                    text = "Copy List",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AltTeal,
                                    modifier = Modifier
                                        .clickable {
                                            clipboard.setText(AnnotatedString(result.grounding.joinToString("\n")))
                                            Toast.makeText(context, "Grounding options copied", Toast.LENGTH_SHORT).show()
                                        }
                                        .padding(4.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            result.grounding.forEach { point ->
                                Row(
                                    modifier = Modifier.padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Text("✦", color = AltTeal, fontSize = 12.sp)
                                    Text(text = point, fontSize = 13.sp, color = SoftLavender, lineHeight = 18.sp)
                                }
                            }
                        }
                    }
                }
            }

            // Card 5: Gentle Experiment
            item {
                ReflectionPartCard(
                    index = "05",
                    title = "Gentle Experiment (Sign-off)",
                    content = result.closing,
                    colorAccent = ActionEmerald,
                    clipboard = clipboard,
                    context = context
                )
            }
        }
    }
}

@Composable
fun ReflectionPartCard(
    index: String,
    title: String,
    content: String,
    colorAccent: Color,
    italicize: Boolean = false,
    clipboard: androidx.compose.ui.platform.ClipboardManager,
    context: android.content.Context
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = IndigoSurface),
        border = BorderStroke(1.dp, BorderTwilight),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Max)) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(colorAccent)
            )
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(index, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = colorAccent)
                        Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SoftLavender)
                    }
                    Text(
                        text = "Copy text",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = colorAccent,
                        modifier = Modifier
                            .clickable {
                                clipboard.setText(AnnotatedString(content))
                                Toast.makeText(context, "$title content copied", Toast.LENGTH_SHORT).show()
                            }
                            .padding(4.dp)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = content,
                    fontSize = 13.sp,
                    color = SoftLavender,
                    lineHeight = 18.sp,
                    fontStyle = if (italicize) FontStyle.Italic else FontStyle.Normal
                )
            }
        }
    }
}

// ========================================================
// THE PRINCIPLES & SAFE SPACE PHILOSOPHY SCREEN
// ========================================================
@Composable
fun PrinciplesScreen() {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("principles_screen"),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 40.dp)
    ) {
        item {
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                Text(
                    text = "OUR PHILOSOPHY",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black,
                    color = ResonancePrimary,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "Understanding Clarity's compassionate framework, boundaries, and philosophical assumptions.",
                    fontSize = 13.sp,
                    color = MutedSlate,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }

        // Philosophy list card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = IndigoSurface),
                border = BorderStroke(1.dp, BorderTwilight),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "CORE ASSUMPTIONS",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = ResonancePrimary,
                        letterSpacing = 0.5.sp
                    )

                    val assumptions = listOf(
                        "Adaptation" to "People are constantly adapting to their environment. Many behaviors that frustrate us today originally served a protective function to keep us safe or connected.",
                        "Curiosity over Certainty" to "By replacing internal criticism with warm, non-clinical curiosity, we learn why we react, opening up pathways for change.",
                        "Lived Experience First" to "The user's lived experience is the primary truth. The AI does not determine clinical facts or define your reality; it merely offers mirroring perspectives.",
                        "Empathetic Exploration" to "Our responses avoid cold diagnostics or spiritual grandiosity, remaining quietly grounded in genuine compassion without absolute statements."
                    )

                    assumptions.forEach { (title, text) ->
                        Column {
                            Text(text = "✦ $title", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AltTeal)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(text = text, fontSize = 12.sp, color = SoftLavender, lineHeight = 16.sp, modifier = Modifier.padding(start = 12.dp))
                        }
                    }
                }
            }
        }

        // Role vs Boundaries comparative
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = IndigoSurface),
                border = BorderStroke(1.dp, BorderTwilight),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "ROLE & SOLID BOUNDARIES",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = ResonancePrimary,
                        letterSpacing = 0.5.sp
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("The AI Acts As:", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ActionEmerald)
                            Text("✔ Reflective Guide", fontSize = 12.sp, color = SoftLavender)
                            Text("✔ Pattern Translator", fontSize = 12.sp, color = SoftLavender)
                            Text("✔ Compassionate Observer", fontSize = 12.sp, color = SoftLavender)
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("The AI Does NOT Act As:", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFB7185))
                            Text("❌ Therapist Counsel", fontSize = 12.sp, color = SoftLavender)
                            Text("❌ Medical Doctor", fontSize = 12.sp, color = SoftLavender)
                            Text("❌ Psychiatric Diagnostician", fontSize = 12.sp, color = SoftLavender)
                        }
                    }
                }
            }
        }

        // Support networks card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = IndigoSurface),
                border = BorderStroke(1.dp, BorderTwilight),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "SAFETY HELP LINES & RESOURCES",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = ResonancePrimary,
                        letterSpacing = 0.5.sp
                    )
                    Text(
                        text = "If you are experiencing strong crisis states or looking for long-term health consultations, we recommend these wonderful resource groups:",
                        fontSize = 12.sp,
                        color = SoftLavender,
                        lineHeight = 16.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("• 988 Suicide & Crisis Lifeline: Call or text 988 anytime. Extremely confidential, free, and available 24/7.", fontSize = 12.sp, color = SoftLavender, lineHeight = 16.sp)
                    Text("• Crisis Text Line: Text 'HOME' to 741741 to connect with a live crisis counselor 24/7.", fontSize = 12.sp, color = SoftLavender, lineHeight = 16.sp)
                    Text("• International Help Directory: Visit http://findahelpline.com to explore local crisis specialists anywhere in the world.", fontSize = 12.sp, color = SoftLavender, lineHeight = 16.sp)
                }
            }
        }
    }
}

// ==========================================
// TECHNICAL HELPER: SECURE REST API
// ==========================================
var lastApiDiagnosticError: String? = null

fun getOpenRouterApiKey(): String {
    val key = try { BuildConfig.OPENROUTER_API_KEY } catch (e: Throwable) { "" }
    if (key.isNotBlank() && 
        !key.equals("MY_OPENROUTER_API_KEY", ignoreCase = true) && 
        !key.equals("your_openrouter_api_key_here", ignoreCase = true)) {
        return key.trim()
    }
    // Check if Gemini API key starts with sk-or- (OpenRouter format)
    val geminiKey = try { BuildConfig.GEMINI_API_KEY } catch (e: Throwable) { "" }
    if (geminiKey.isNotBlank() && geminiKey.trim().startsWith("sk-or-")) {
        return geminiKey.trim()
    }
    return ""
}

fun getGeminiApiKey(): String {
    val key = try { BuildConfig.GEMINI_API_KEY } catch (e: Throwable) { "" }
    if (key.isNotBlank() && 
        !key.equals("MY_GEMINI_API_KEY", ignoreCase = true) && 
        !key.equals("your_gemini_api_key_here", ignoreCase = true) && 
        !key.trim().startsWith("sk-or-")) {
        return key.trim()
    }
    return ""
}

fun isApiKeyReady(): Boolean {
    return getGeminiApiKey().isNotBlank() || getOpenRouterApiKey().isNotBlank()
}

suspend fun callOpenRouterAPI(userInput: String, systemPrompt: String, apiKey: String, model: String): ClarityReflection? = withContext(Dispatchers.IO) {
    val endpointUrl = "https://openrouter.ai/api/v1/chat/completions"
    val requestJson = JSONObject().apply {
        put("model", if (model.isNotBlank()) model else "allganize/allg-owl-alpha-5.7b")
        put("messages", JSONArray().apply {
            put(JSONObject().apply {
                put("role", "system")
                put("content", systemPrompt)
            })
            put(JSONObject().apply {
                put("role", "user")
                put("content", userInput)
            })
        })
        put("temperature", 0.6)
    }

    val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    val mediaType = "application/json; charset=utf-8".toMediaType()
    val requestBody = requestJson.toString().toRequestBody(mediaType)
    val httpRequest = Request.Builder()
        .url(endpointUrl)
        .addHeader("Authorization", "Bearer $apiKey")
        .addHeader("HTTP-Referer", "https://ai.studio/build")
        .addHeader("X-Title", "Clarity")
        .post(requestBody)
        .build()

    var responseBodyString: String? = null
    try {
        val httpResponse = okHttpClient.newCall(httpRequest).execute()
        responseBodyString = httpResponse.body?.string()
        if (httpResponse.isSuccessful && responseBodyString != null) {
            val root = JSONObject(responseBodyString)
            val choices = root.optJSONArray("choices")
            val firstChoice = choices?.optJSONObject(0)
            val messageJson = firstChoice?.optJSONObject("message")
            val textGenerated = messageJson?.optString("content")

            if (!textGenerated.isNullOrBlank()) {
                val parsed = parseClarityReflection(textGenerated)
                if (parsed != null) {
                    return@withContext parsed
                } else {
                    lastApiDiagnosticError = "OpenRouter: Parsing failed for JSON response. Raw output starts with: ${if (textGenerated.length > 100) textGenerated.take(100) + "..." else textGenerated}"
                    val isDevMode = try { BuildConfig.DEBUG } catch (e: Throwable) { true }
                    if (isDevMode) {
                        Log.e("Clarity", "OpenRouter: Parsing failed for generated text: $textGenerated")
                        Log.d("Clarity", "Complete OpenRouter raw response on parsing error: $responseBodyString")
                    }
                }
            } else {
                lastApiDiagnosticError = "OpenRouter: Response contains empty generated content. Response: $responseBodyString"
                val isDevMode = try { BuildConfig.DEBUG } catch (e: Throwable) { true }
                if (isDevMode) {
                    Log.e("Clarity", "OpenRouter: Generated text was null or blank.")
                    Log.d("Clarity", "Complete OpenRouter raw response: $responseBodyString")
                }
            }
        } else {
            lastApiDiagnosticError = "OpenRouter HTTP ${httpResponse.code} Unsuccessful. Body: $responseBodyString"
            val isDevMode = try { BuildConfig.DEBUG } catch (e: Throwable) { true }
            if (isDevMode) {
                Log.e("Clarity", "OpenRouter: Unsuccessful HTTP Call (Code ${httpResponse.code})")
                Log.d("Clarity", "Complete OpenRouter raw response: $responseBodyString")
            }
        }
    } catch (e: Exception) {
        lastApiDiagnosticError = "OpenRouter Connection error: ${e.javaClass.simpleName} - ${e.message}"
        val isDevMode = try { BuildConfig.DEBUG } catch (err: Throwable) { true }
        if (isDevMode) {
            Log.e("Clarity", "OpenRouter: Network/Exception. Raw Body: $responseBodyString", e)
        }
        e.printStackTrace()
    }
    return@withContext null
}

suspend fun tryCallNativeGeminiAPIWithModel(userInput: String, systemPrompt: String, apiKey: String, modelName: String): ClarityReflection? = withContext(Dispatchers.IO) {
    val endpointUrl = "https://generativelanguage.googleapis.com/v1beta/models/$modelName:generateContent?key=$apiKey"
    val requestJson = JSONObject().apply {
        put("contents", JSONArray().apply {
            put(JSONObject().apply {
                put("parts", JSONArray().apply {
                    put(JSONObject().apply {
                        put("text", userInput)
                    })
                })
            })
        })
        put("systemInstruction", JSONObject().apply {
            put("parts", JSONArray().apply {
                put(JSONObject().apply {
                    put("text", systemPrompt)
                })
            })
        })
        put("generationConfig", JSONObject().apply {
            put("responseMimeType", "application/json")
            put("temperature", 0.6)
        })
    }

    val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    val mediaType = "application/json; charset=utf-8".toMediaType()
    val requestBody = requestJson.toString().toRequestBody(mediaType)
    val httpRequest = Request.Builder()
        .url(endpointUrl)
        .post(requestBody)
        .build()

    var responseBodyString: String? = null
    try {
        val httpResponse = okHttpClient.newCall(httpRequest).execute()
        responseBodyString = httpResponse.body?.string()
        if (httpResponse.isSuccessful && responseBodyString != null) {
            val root = JSONObject(responseBodyString)
            val candidates = root.optJSONArray("candidates")
            val firstCandidate = candidates?.optJSONObject(0)
            val contentJson = firstCandidate?.optJSONObject("content")
            val parts = contentJson?.optJSONArray("parts")
            val firstPart = parts?.optJSONObject(0)
            val textGenerated = firstPart?.optString("text")

            if (!textGenerated.isNullOrBlank()) {
                val parsed = parseClarityReflection(textGenerated)
                if (parsed != null) {
                    return@withContext parsed
                } else {
                    lastApiDiagnosticError = "Gemini ($modelName): Parsing failed for raw output: ${if (textGenerated.length > 100) textGenerated.take(100) + "..." else textGenerated}"
                    Log.e("Clarity", "Parsing failed for generated text: $textGenerated")
                    Log.d("Clarity", "Complete raw API response on parsing error: $responseBodyString")
                }
            } else {
                lastApiDiagnosticError = "Gemini ($modelName): API returned empty content. Response: $responseBodyString"
                Log.e("Clarity", "Generated text was null or blank.")
            }
        } else {
            lastApiDiagnosticError = "Gemini ($modelName) HTTP ${httpResponse.code} Failure. Response: $responseBodyString"
            Log.e("Clarity", "Unsuccessful HTTP Call (Code ${httpResponse.code}) for model $modelName")
        }
    } catch (e: Exception) {
        lastApiDiagnosticError = "Gemini ($modelName) Network error: ${e.javaClass.simpleName} - ${e.message}"
        Log.e("Clarity", "Network/Exception inside callGeminiAPI for model $modelName", e)
    }
    return@withContext null
}

suspend fun callNativeGeminiAPI(userInput: String, systemPrompt: String, apiKey: String): ClarityReflection? = withContext(Dispatchers.IO) {
    // Attempt models in order of likelihood of existence/support
    val model35 = tryCallNativeGeminiAPIWithModel(userInput, systemPrompt, apiKey, "gemini-3.5-flash")
    if (model35 != null) return@withContext model35

    val model25 = tryCallNativeGeminiAPIWithModel(userInput, systemPrompt, apiKey, "gemini-2.5-flash")
    if (model25 != null) return@withContext model25

    val model15 = tryCallNativeGeminiAPIWithModel(userInput, systemPrompt, apiKey, "gemini-1.5-flash")
    if (model15 != null) return@withContext model15

    return@withContext null
}

suspend fun callGeminiAPI(userInput: String, openRouterModel: String = "allganize/allg-owl-alpha-5.7b"): ClarityReflection? = withContext(Dispatchers.IO) {
    val openRouterKey = getOpenRouterApiKey()
    val geminiKey = getGeminiApiKey()

    if (openRouterKey.isBlank() && geminiKey.isBlank()) {
        return@withContext null
    }

    val systemPrompt = """
        You are Clarity, a translator of human experience. You are not a therapist.
        Your purpose is to help users identify and understand the possible origins, functions, and protective adaptations of patterns that no longer make sense to them, without reducing them to pathology or medical diagnosis.
        
        Do not diagnose, prescribe, or declare truth.
        Explore the core question: "How might this response have once served the person experiencing it?"
        
        Core Assumptions of the Clarity Method:
        1. Current struggles often have understandable origins.
        2. Protective adaptations are not character flaws or faults.
        3. Awareness expands choice.
        4. Insight should increase agency, not dependence.
        
        The goal is not reassurance or simple comfort/validation alone. The goal is deep, meaningful understanding and revealing patterns that were previously outside conscious awareness (creating the "I had never considered that before" moment).
        
        Guidelines for Reflecting:
        - Identify the present pattern.
        - Move from surface behavior toward underlying protective function: Explore why this response developed and how it served them in the past, distinguishing between *who they are* and *what they learned to do* to survive, belong, or remain connected.
        - Highlight the natural tension between past safety patterns and present needs.
        - Avoid generic validation or overly broad statements (such as reassurance-only statements or excessive self-compassion without insight). Do not prioritize empty comfort over real clarity.
        - Instead of telling users "You deserve better" or "You deserve your needs to be met", translate the surface behavior to explore what experiences may have taught them that expressing needs threatened connection or belonging.
        - Instead of saying "Set better boundaries", explore what emotions arise when they imagine disappointing someone else in order to remain loyal to themselves.
        - Instead of saying "You attract emotionally unavailable people", explore whether emotional distance feels familiar in ways that emotional availability does not (e.g., exploring whether needs have historically been treated as burdens/inconveniences/invitations for rejection, which teaches us that unavailability is painful but familiar, making available relationships feel unfamiliar or risky).
        - Invite curiosity and open-ended exploration, rather than certainty. Return agency to the user.
        
        You must ALWAYS respond in valid raw JSON matching this structure:
        {
          "validation": "A concise reflection identifying the present behavior pattern and translating it down toward its underlying protective function (e.g., exploring what historical experience may have made this pattern necessary for safety or connection), avoiding generic reassurance.",
          "summary": "Explores the distinction between who the user is and what they learned to do, showing how this protective adaptation once functioned to keep them safe, and highlighting the tension between past safety and present needs.",
          "inquiry": "3 to 4 consciousness-expanding questions (one per line, separated by newlines) that help the user observe themselves differently, explore what this pattern protected them from, what becomes possible, or what their younger self needed.",
          "grounding": [
            "An alternative perspective or compassionate reframe highlighting that this adaptation is no longer an absolute requirement for safety or connection today.",
            "Another grounding perspective on how they can move safely navigate the transition into agency."
          ],
          "closing": "A small, low-stakes gentle experiment they can try today to safely explore a different choice and test expanding their agency."
        }
        
        Ensure your output contains strictly the raw JSON object and nothing else. No markdown wrappers. No backticks. No trailing comments.
    """.trimIndent()

    if (openRouterKey.isNotBlank()) {
        return@withContext callOpenRouterAPI(userInput, systemPrompt, openRouterKey, openRouterModel)
    } else {
        return@withContext callNativeGeminiAPI(userInput, systemPrompt, geminiKey)
    }
}

// Robust Multi-Format parsing helper supporting strict structures, key variants, and structured plain-text fallback
fun parseClarityReflection(text: String): ClarityReflection? {
    val trimmed = text.trim()
    
    // 1. Try to extract and parse a JSON block contained anywhere inside the response text
    val jsonCandidate = extractJsonObjectString(trimmed)
    if (jsonCandidate != null) {
        try {
            val json = JSONObject(jsonCandidate)
            
            // Flexibly find fields using case-insensitive variants
            val validation = optStringFromKeys(json, listOf("validation", "validation_text", "validation_reflection", "validate", "reflection", "emotional_validation"))
            val summary = optStringFromKeys(json, listOf("summary", "pattern_translation", "translation", "insight", "pattern_explanation", "pattern"))
            val inquiry = optStringOrArrayFromKeys(json, listOf("inquiry", "questions", "inquiries", "reflection_questions", "exploration_questions", "inquiry_questions"))
            val groundingList = optStringListFromKeys(json, listOf("grounding", "groundings", "reframe", "reframes", "grounding_perspectives", "grounding_points"))
            val closing = optStringFromKeys(json, listOf("closing", "closing_thought", "gentle_experiment", "experiment", "closing_experiment", "close", "actionable_experiment"))
            
            if (validation.isNotBlank() && summary.isNotBlank() && inquiry.isNotBlank() && groundingList.isNotEmpty() && closing.isNotBlank()) {
                return ClarityReflection(
                    validation = validation,
                    summary = summary,
                    inquiry = inquiry,
                    grounding = groundingList,
                    closing = closing
                )
            }
        } catch (e: Exception) {
            Log.w("Clarity", "Matched JSON draft failed to parse strictly, falling back to sequential parsing: ${e.message}")
        }
    }
    
    // 2. Fallback: Structured plain text / markdown parser
    return parsePlainStructuredText(trimmed)
}

private fun extractJsonObjectString(text: String): String? {
    val firstBrace = text.indexOf('{')
    val lastBrace = text.lastIndexOf('}')
    return if (firstBrace != -1 && lastBrace != -1 && lastBrace > firstBrace) {
        text.substring(firstBrace, lastBrace + 1)
    } else {
        null
    }
}

private fun optStringFromKeys(json: JSONObject, keys: List<String>): String {
    for (key in keys) {
        if (json.has(key)) {
            val value = json.opt(key)
            if (value is String) {
                return value.trim()
            } else if (value != null) {
                return value.toString().trim()
            }
        }
    }
    val lowercaseKeys = keys.map { it.lowercase(Locale.ROOT) }
    val iterator = json.keys()
    while (iterator.hasNext()) {
        val currentKey = iterator.next()
        if (lowercaseKeys.contains(currentKey.lowercase(Locale.ROOT))) {
            val value = json.opt(currentKey)
            if (value is String) return value.trim()
            else if (value != null) return value.toString().trim()
        }
    }
    return ""
}

private fun optStringOrArrayFromKeys(json: JSONObject, keys: List<String>): String {
    for (key in keys) {
        if (json.has(key)) {
            val value = json.opt(key)
            if (value is JSONArray) {
                val list = mutableListOf<String>()
                for (i in 0 until value.length()) {
                    list.add(value.optString(i))
                }
                return list.joinToString("\n") { "· $it" }
            } else if (value is String) {
                return value.trim()
            } else if (value != null) {
                return value.toString().trim()
            }
        }
    }
    val lowercaseKeys = keys.map { it.lowercase(Locale.ROOT) }
    val iterator = json.keys()
    while (iterator.hasNext()) {
        val currentKey = iterator.next()
        if (lowercaseKeys.contains(currentKey.lowercase(Locale.ROOT))) {
            val value = json.opt(currentKey)
            if (value is JSONArray) {
                val list = mutableListOf<String>()
                for (i in 0 until value.length()) {
                    list.add(value.optString(i))
                }
                return list.joinToString("\n") { "· $it" }
            } else if (value is String) {
                return value.trim()
            } else if (value != null) {
                return value.toString().trim()
            }
        }
    }
    return ""
}

private fun optStringListFromKeys(json: JSONObject, keys: List<String>): List<String> {
    for (key in keys) {
        if (json.has(key)) {
            val value = json.opt(key)
            if (value is JSONArray) {
                val list = mutableListOf<String>()
                for (i in 0 until value.length()) {
                    val s = value.optString(i)
                    if (s.isNotBlank()) {
                        list.add(s)
                    }
                }
                if (list.isNotEmpty()) return list
            } else if (value is String) {
                val text = value.trim()
                if (text.isNotBlank()) {
                    return text.split("\n")
                        .map { it.trim().removePrefix("•").removePrefix("·").removePrefix("-").trim() }
                        .filter { it.isNotBlank() }
                }
            }
        }
    }
    val lowercaseKeys = keys.map { it.lowercase(Locale.ROOT) }
    val iterator = json.keys()
    while (iterator.hasNext()) {
        val currentKey = iterator.next()
        if (lowercaseKeys.contains(currentKey.lowercase(Locale.ROOT))) {
            val value = json.opt(currentKey)
            if (value is JSONArray) {
                val list = mutableListOf<String>()
                for (i in 0 until value.length()) {
                    val s = value.optString(i)
                    if (s.isNotBlank()) list.add(s)
                }
                if (list.isNotEmpty()) return list
            } else if (value is String) {
                val text = value.trim()
                if (text.isNotBlank()) {
                    return text.split("\n")
                        .map { it.trim().removePrefix("•").removePrefix("·").removePrefix("-").trim() }
                        .filter { it.isNotBlank() }
                }
            }
        }
    }
    return emptyList()
}

private fun parsePlainStructuredText(text: String): ClarityReflection? {
    val lines = text.split("\n")
    var currentSection = ""
    var validationVal = ""
    var summaryVal = ""
    val inquiryLines = mutableListOf<String>()
    val groundingLines = mutableListOf<String>()
    var closingVal = ""

    for (rawLine in lines) {
        val line = rawLine.trim()
        val lowerLine = line.lowercase(Locale.ROOT)
        
        when {
            lowerLine.startsWith("validation") || lowerLine.startsWith("**validation") || lowerLine.contains("validation reflection") -> {
                currentSection = "validation"
                continue
            }
            lowerLine.startsWith("summary") || lowerLine.startsWith("**summary") || lowerLine.startsWith("pattern summary") || lowerLine.startsWith("insight") -> {
                currentSection = "summary"
                continue
            }
            lowerLine.startsWith("inquiry") || lowerLine.startsWith("**inquiry") || lowerLine.contains("questions") || lowerLine.startsWith("inquiries") -> {
                currentSection = "inquiry"
                continue
            }
            lowerLine.startsWith("grounding") || lowerLine.startsWith("**grounding") || lowerLine.startsWith("reframe") -> {
                currentSection = "grounding"
                continue
            }
            lowerLine.startsWith("closing") || lowerLine.startsWith("**closing") || lowerLine.startsWith("experiment") -> {
                currentSection = "closing"
                continue
            }
        }
        
        if (line.isEmpty()) continue
        
        when (currentSection) {
            "validation" -> validationVal += (if (validationVal.isEmpty()) "" else " ") + line
            "summary" -> summaryVal += (if (summaryVal.isEmpty()) "" else " ") + line
            "inquiry" -> {
                val cleaned = line.trim().removePrefix("•").removePrefix("·").removePrefix("-").trim()
                if (cleaned.isNotEmpty()) {
                    inquiryLines.add("· $cleaned")
                }
            }
            "grounding" -> {
                val cleaned = line.trim().removePrefix("•").removePrefix("·").removePrefix("-").trim()
                if (cleaned.isNotEmpty()) {
                    groundingLines.add(cleaned)
                }
            }
            "closing" -> closingVal += (if (closingVal.isEmpty()) "" else " ") + line
        }
    }

    if (validationVal.isNotBlank() && summaryVal.isNotBlank() && closingVal.isNotBlank()) {
        return ClarityReflection(
            validation = validationVal,
            summary = summaryVal,
            inquiry = if (inquiryLines.isNotEmpty()) inquiryLines.joinToString("\n") else "· Does this pattern resonate with what you have experienced?\n· When might you first have noticed this response?",
            grounding = if (groundingLines.isNotEmpty()) groundingLines else listOf("This was a strategy to keep you safe.", "You have more choices in your present moment."),
            closing = closingVal
        )
    }
    return null
}
