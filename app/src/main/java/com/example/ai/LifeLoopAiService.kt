package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.InboxCategory
import com.example.data.InboxItem
import com.example.data.LifeMemory
import com.example.data.PromiseDirection
import com.example.data.PromiseItem
import com.example.data.PromisePriority
import com.example.data.PromiseStatus
import com.example.data.TimelineEvent
import com.example.data.WaitingCategory
import com.example.data.WaitingItem
import com.example.data.WaitingStatus
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private const val TAG = "LifeLoopAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

enum class ExtractedTargetType(val wire: String, val label: String) {
    PROMISE("promise", "Promise Tracker"),
    WAITING("waiting", "Waiting For"),
    INBOX("inbox", "Life Inbox"),
    MEMORY("memory", "Life Memory"),
    TIMELINE("timeline", "Timeline Event");

    companion object {
        fun fromWire(raw: String?): ExtractedTargetType =
            entries.firstOrNull { it.wire == raw } ?: INBOX
    }
}

enum class DateConfidence(val wire: String, val label: String) {
    EXACT("exact", "Exact date detected"),
    RELATIVE("relative", "Estimated from phrase"),
    AMBIGUOUS("ambiguous", "Date ambiguous — please verify"),
    MISSING("missing", "No date mentioned — defaulted");

    companion object {
        fun fromWire(raw: String?): DateConfidence =
            entries.firstOrNull { it.wire == raw } ?: MISSING
    }
}

data class ExtractedCaptureDraft(
    val targetType: ExtractedTargetType,
    val title: String,
    val personName: String,
    val direction: PromiseDirection,
    val amountText: String?,
    val expectedDateMillis: Long,
    val dateConfidence: DateConfidence,
    val ambiguityNote: String?,
    val inboxCategory: InboxCategory,
    val waitingCategory: WaitingCategory,
    val priority: PromisePriority,
    val suggestedAction: String?,
    val notes: String?,
    val transcriptOrSummary: String?
)

data class FollowUpDraftSet(
    val english: String,
    val hindi: String,
    val hinglish: String,
    val generatedByAi: Boolean
)

data class MemoryCitation(
    val id: String,
    val sourceKind: String,
    val title: String,
    val dateLabel: String,
    val snippet: String
)

data class MemoryAnswerResult(
    val answer: String,
    val foundMatch: Boolean,
    val citations: List<MemoryCitation>,
    val followUpTip: String?,
    val generatedByAi: Boolean
)

data class GeneratedBriefingResult(
    val headline: String,
    val summary: String,
    val focusItems: List<String>,
    val recommendations: List<String>
)

data class ContextualSuggestion(
    val title: String,
    val detail: String,
    val actionLabel: String,
    val destinationKey: String
)

class LifeLoopAiService {
    private val briefingSchema = Schema.obj(
        properties = mapOf(
            "headline" to Schema.string(description = "Concise editorial headline for today, max 12 words"),
            "summary" to Schema.string(description = "Calm 2-3 sentence editorial summary of the user's day"),
            "focusItems" to Schema.array(
                items = Schema.string(),
                description = "Up to 4 highest-priority items to handle today"
            ),
            "recommendations" to Schema.array(
                items = Schema.string(),
                description = "Up to 3 concrete, actionable recommendations"
            )
        )
    )

    private val suggestionsSchema = Schema.obj(
        properties = mapOf(
            "suggestions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Short 4-7 word suggestion headline"),
                        "detail" to Schema.string(description = "One calm, specific sentence explaining why"),
                        "actionLabel" to Schema.string(description = "2-3 word button label"),
                        "destinationKey" to Schema.enumeration(
                            values = listOf("promises", "waiting", "inbox", "briefing", "timeline", "followup"),
                            description = "Target screen key"
                        )
                    )
                ),
                description = "2 to 3 tailored contextual suggestions"
            )
        )
    )

    private val extractionSchema = Schema.obj(
        properties = mapOf(
            "targetType" to Schema.enumeration(
                values = listOf("promise", "waiting", "inbox", "memory", "timeline"),
                description = "Best destination for this capture"
            ),
            "title" to Schema.string(description = "Short, clean title in English or original user phrasing"),
            "personName" to Schema.string(description = "Person, company, or team involved (empty string if none)"),
            "direction" to Schema.enumeration(
                values = listOf("made_by_me", "made_to_me"),
                description = "If promise: whether made by user or made to user"
            ),
            "amountText" to Schema.string(description = "Monetary or quantity amount if mentioned, e.g., INR 4,500 or empty string"),
            "expectedDateIso" to Schema.string(description = "YYYY-MM-DD resolved against today's date, or empty string if unknown"),
            "dateConfidence" to Schema.enumeration(
                values = listOf("exact", "relative", "ambiguous", "missing"),
                description = "Confidence level of the extracted date"
            ),
            "ambiguityNote" to Schema.string(description = "Short note if date or owner is ambiguous, else empty string"),
            "inboxCategory" to Schema.enumeration(
                values = listOf("task", "promise", "waiting", "memory", "idea")
            ),
            "waitingCategory" to Schema.enumeration(
                values = listOf("delivery", "refund", "bank_complaint", "approval", "document", "repair", "customer_response", "repayment", "other")
            ),
            "priority" to Schema.enumeration(values = listOf("high", "medium", "low")),
            "suggestedAction" to Schema.string(description = "Concise practical next action"),
            "notes" to Schema.string(description = "Relevant details or context"),
            "transcriptOrSummary" to Schema.string(description = "Clean summary or transcript of voice/image/PDF input")
        )
    )

    private val followUpSchema = Schema.obj(
        properties = mapOf(
            "english" to Schema.string(description = "Polite, natural English follow-up message"),
            "hindi" to Schema.string(description = "Polite, natural Hindi follow-up message in Devanagari script"),
            "hinglish" to Schema.string(description = "Polite, natural Hinglish follow-up message in Latin script")
        )
    )

    private val memoryAnswerSchema = Schema.obj(
        properties = mapOf(
            "foundMatch" to Schema.boolean(description = "True ONLY if matching evidence exists in provided records"),
            "answer" to Schema.string(description = "Grounded answer citing dates/people/amounts strictly from provided records, or clear statement that nothing matched"),
            "matchedRecordIds" to Schema.array(
                items = Schema.string(),
                description = "Exact record IDs from the provided context that support the answer"
            ),
            "followUpTip" to Schema.string(description = "Optional short grounded suggestion or empty string")
        )
    )

    private fun jsonConfig(schema: Schema, level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = schema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun modelPair(schema: Schema): Pair<GenerativeModel, GenerativeModel> {
        val primary = Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = jsonConfig(schema, ThinkingLevel.LOW)
        )
        val fallback = Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = jsonConfig(schema, ThinkingLevel.MINIMAL)
        )
        return primary to fallback
    }

    private val briefingModels by lazy { modelPair(briefingSchema) }
    private val suggestionModels by lazy { modelPair(suggestionsSchema) }
    private val extractionModels by lazy { modelPair(extractionSchema) }
    private val followUpModels by lazy { modelPair(followUpSchema) }
    private val memoryModels by lazy { modelPair(memoryAnswerSchema) }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        models: Pair<GenerativeModel, GenerativeModel>,
        block: suspend (GenerativeModel) -> T
    ): T {
        val (primary, fallback) = models
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun buildContextSnapshot(
        promises: List<PromiseItem>,
        waitingItems: List<WaitingItem>,
        inboxItems: List<InboxItem>,
        timelineEvents: List<TimelineEvent>
    ): String {
        val dateFormat = SimpleDateFormat("MMM d, yyyy", Locale.US)
        val now = System.currentTimeMillis()
        val activePromises = promises.filter { !it.isTerminal() }.take(12)
        val pendingWaiting = waitingItems.filter { it.statusEnum != WaitingStatus.RECEIVED }.take(10)
        val unreadInbox = inboxItems.filter { it.statusEnum == com.example.data.InboxStatus.UNREAD }.take(10)
        val upcomingEvents = timelineEvents.filter { !it.completed }.take(8)

        return buildString {
            appendLine("Today's date: ${dateFormat.format(Date(now))}")
            appendLine("Active commitments (${activePromises.size}):")
            if (activePromises.isEmpty()) appendLine("- None")
            activePromises.forEach { p ->
                val overdueTag = if (p.isEffectivelyOverdue(now)) " [OVERDUE]" else ""
                val amtTag = p.amountText?.let { ", amount=$it" }.orEmpty()
                appendLine("- ${p.title} (with ${p.personName}, ${p.directionEnum.label}, priority=${p.priority}$amtTag, due=${dateFormat.format(Date(p.dueDateMillis))})$overdueTag")
            }
            appendLine("Waiting for others (${pendingWaiting.size}):")
            if (pendingWaiting.isEmpty()) appendLine("- None")
            pendingWaiting.forEach { w ->
                val overdueTag = if (w.isEffectivelyOverdue(now)) " [OVERDUE]" else ""
                appendLine("- ${w.title} (from ${w.ownerName}, category=${w.categoryEnum.label}, status=${w.status}, expected=${dateFormat.format(Date(w.expectedDateMillis))})$overdueTag")
            }
            appendLine("Unread inbox items (${unreadInbox.size}):")
            if (unreadInbox.isEmpty()) appendLine("- None")
            unreadInbox.forEach { i ->
                appendLine("- ${i.title} (category=${i.category}, type=${i.attachmentType})")
            }
            appendLine("Upcoming timeline events (${upcomingEvents.size}):")
            if (upcomingEvents.isEmpty()) appendLine("- None")
            upcomingEvents.forEach { e ->
                appendLine("- ${e.title} (${e.eventType}, ${dateFormat.format(Date(e.timestampMillis))})")
            }
        }
    }

    suspend fun generateDailyBriefing(
        userName: String?,
        promises: List<PromiseItem>,
        waitingItems: List<WaitingItem>,
        inboxItems: List<InboxItem>,
        timelineEvents: List<TimelineEvent>
    ): GeneratedBriefingResult {
        val contextText = buildContextSnapshot(promises, waitingItems, inboxItems, timelineEvents)
        val prompt = """
            You are an understated, calm personal chief of staff writing a crisp editorial daily briefing for ${userName?.takeIf { it.isNotBlank() } ?: "the user"}.
            Tone: intelligent, concise, grounded, zero hype, no emojis.
            Synthesize ONLY the workspace items below into a headline, a short summary paragraph, up to 4 focus items, and up to 3 concrete recommendations.
            Do NOT invent tasks, people, amounts, or deadlines not present in the snapshot.
            If there are no open items yet, acknowledge the clear slate and offer practical ways to capture commitments or review priorities.

            Workspace Snapshot:
            $contextText
        """.trimIndent()

        val jsonString = runWithFallback(briefingModels) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI briefing returned an empty response.")
        }

        val json = JSONObject(jsonString)
        val headline = json.optString("headline").ifBlank { "Focused commitments for today" }
        val summary = json.optString("summary").ifBlank { "Review your open commitments and pending follow-ups." }
        val focusArr = json.optJSONArray("focusItems")
        val focusItems = if (focusArr != null) {
            (0 until focusArr.length()).mapNotNull { idx -> focusArr.optString(idx).takeIf { it.isNotBlank() } }
        } else emptyList()
        val recsArr = json.optJSONArray("recommendations")
        val recommendations = if (recsArr != null) {
            (0 until recsArr.length()).mapNotNull { idx -> recsArr.optString(idx).takeIf { it.isNotBlank() } }
        } else emptyList()

        return GeneratedBriefingResult(
            headline = headline.take(200),
            summary = summary.take(2000),
            focusItems = focusItems.take(4),
            recommendations = recommendations.take(3)
        )
    }

    suspend fun generateContextualSuggestions(
        promises: List<PromiseItem>,
        waitingItems: List<WaitingItem>,
        inboxItems: List<InboxItem>,
        timelineEvents: List<TimelineEvent>
    ): List<ContextualSuggestion> {
        val contextText = buildContextSnapshot(promises, waitingItems, inboxItems, timelineEvents)
        val prompt = """
            Review this personal productivity workspace and provide 2 to 3 concise, calm, high-leverage suggestions.
            Reference ONLY actual commitments, people, or inbox items present in the snapshot. Never invent records.
            Do not use emojis.

            Workspace Snapshot:
            $contextText
        """.trimIndent()

        val jsonString = runWithFallback(suggestionModels) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI suggestions returned an empty response.")
        }

        val json = JSONObject(jsonString)
        val arr = json.optJSONArray("suggestions") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            val title = obj.optString("title").trim()
            val detail = obj.optString("detail").trim()
            val actionLabel = obj.optString("actionLabel").trim().ifBlank { "Review" }
            val dest = obj.optString("destinationKey").trim().ifBlank { "promises" }
            if (title.isEmpty() || detail.isEmpty()) null
            else ContextualSuggestion(title, detail, actionLabel, dest)
        }.take(3)
    }

    suspend fun extractCaptureFromInput(
        rawText: String,
        imageBitmap: Bitmap? = null,
        pdfBytes: ByteArray? = null,
        audioBytes: ByteArray? = null,
        attachmentLabel: String? = null
    ): ExtractedCaptureDraft {
        val todayIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val promptText = """
            You are LifeLoop's structured extraction engine. Understand English, Hindi (Devanagari), and Hinglish naturally.
            Today's ISO date is $todayIso.
            Analyze the user's text, voice recording, image/screenshot, or PDF document and extract one structured record.
            Rules:
            - Identify whether this is a 'promise' (commitment made by me or to me), 'waiting' (expecting delivery, refund, bank complaint, approval, document, repair, customer response, repayment from someone), 'memory' (past receipt, car service date, key fact/decision to remember), 'timeline' (scheduled date/milestone), or 'inbox' (general task/idea).
            - Extract person or company name cleanly.
            - Extract any monetary or quantity amount into amountText (e.g. "INR 2,500", "$120"), or "" if none.
            - Resolve relative dates like "tomorrow", "kal", "next Monday", "agla hafte", "in 3 days" against $todayIso.
            - If the date is ambiguous (e.g. "soon", "baad mein", "next week") set dateConfidence="ambiguous" and explain briefly in ambiguityNote.
            - If no date is mentioned set expectedDateIso="" and dateConfidence="missing".
            - Never invent facts not in the input.
            User text / caption: ${rawText.ifBlank { "(Analyze attached media: ${attachmentLabel ?: "attachment"})" }}
        """.trimIndent()

        val inputContent = content {
            if (imageBitmap != null) {
                image(imageBitmap)
            }
            if (pdfBytes != null) {
                inlineData(bytes = pdfBytes, mimeType = "application/pdf")
            }
            if (audioBytes != null) {
                inlineData(bytes = audioBytes, mimeType = "audio/mp4")
            }
            text(promptText)
        }

        val responseText = runWithFallback(extractionModels) { model ->
            val response = model.generateContent(inputContent)
            response.text.orEmpty()
        }

        if (responseText.isBlank()) {
            throw IllegalStateException("AI extraction returned an empty response.")
        }

        val json = JSONObject(responseText)
        val targetType = ExtractedTargetType.fromWire(json.optString("targetType"))
        val dateConfidence = DateConfidence.fromWire(json.optString("dateConfidence"))
        val isoDate = json.optString("expectedDateIso").trim()
        val parsedMillis = parseIsoDateOrDefault(isoDate)
        val defaultDelay = System.currentTimeMillis() + 3L * 86_400_000L

        return ExtractedCaptureDraft(
            targetType = targetType,
            title = json.optString("title").trim().ifBlank { rawText.trim().take(120).ifBlank { attachmentLabel ?: "Captured Item" } }.take(160),
            personName = json.optString("personName").trim().take(80),
            direction = PromiseDirection.fromWire(json.optString("direction")),
            amountText = json.optString("amountText").trim().take(60).takeIf { it.isNotEmpty() },
            expectedDateMillis = parsedMillis ?: defaultDelay,
            dateConfidence = if (parsedMillis == null && dateConfidence == DateConfidence.EXACT) DateConfidence.MISSING else dateConfidence,
            ambiguityNote = json.optString("ambiguityNote").trim().take(200).takeIf { it.isNotEmpty() },
            inboxCategory = InboxCategory.fromWire(json.optString("inboxCategory")),
            waitingCategory = WaitingCategory.fromWire(json.optString("waitingCategory")),
            priority = PromisePriority.fromWire(json.optString("priority")),
            suggestedAction = json.optString("suggestedAction").trim().take(240).takeIf { it.isNotEmpty() },
            notes = json.optString("notes").trim().take(1000).takeIf { it.isNotEmpty() },
            transcriptOrSummary = json.optString("transcriptOrSummary").trim().take(1000).takeIf { it.isNotEmpty() }
        )
    }

    suspend fun generateFollowUpTemplates(
        subjectTitle: String,
        personName: String,
        itemTypeLabel: String,
        amountText: String?,
        contextNotes: String?,
        isOverdue: Boolean
    ): FollowUpDraftSet {
        val prompt = """
            Generate 3 polite, concise follow-up messages for the user to send manually (never exaggerated or rude, no emojis).
            Provide:
            1) english: Clear, respectful English
            2) hindi: Natural respectful Hindi in Devanagari script
            3) hinglish: Natural everyday Hinglish in Latin script
            Details:
            - Person: $personName
            - Item ($itemTypeLabel): $subjectTitle
            - Amount: ${amountText ?: "None"}
            - Status: ${if (isOverdue) "Overdue / past expected date" else "Pending"}
            - Context: ${contextNotes ?: "None"}
        """.trimIndent()

        val jsonString = runWithFallback(followUpModels) { model ->
            val response = model.generateContent(prompt)
            response.text.orEmpty()
        }
        if (jsonString.isBlank()) {
            return buildOfflineFollowUpDrafts(subjectTitle, personName, amountText, isOverdue)
        }
        val json = JSONObject(jsonString)
        val en = json.optString("english").trim()
        val hi = json.optString("hindi").trim()
        val hg = json.optString("hinglish").trim()
        val fallback = buildOfflineFollowUpDrafts(subjectTitle, personName, amountText, isOverdue)
        return FollowUpDraftSet(
            english = en.ifBlank { fallback.english },
            hindi = hi.ifBlank { fallback.hindi },
            hinglish = hg.ifBlank { fallback.hinglish },
            generatedByAi = true
        )
    }

    suspend fun answerLifeMemoryQuestion(
        question: String,
        memories: List<LifeMemory>,
        promises: List<PromiseItem>,
        waitingItems: List<WaitingItem>,
        inboxItems: List<InboxItem>,
        timelineEvents: List<TimelineEvent>
    ): MemoryAnswerResult {
        val cleanQuestion = question.trim()
        require(cleanQuestion.isNotEmpty()) { "Enter a question first." }

        val dateFormat = SimpleDateFormat("MMM d, yyyy", Locale.US)
        val recordLookup = mutableMapOf<String, MemoryCitation>()
        val contextBuilder = StringBuilder()
        contextBuilder.appendLine("Today's date: ${dateFormat.format(Date())}")
        contextBuilder.appendLine("=== SAVED USER RECORDS ===")

        memories.take(40).forEach { m ->
            val id = "mem:${m.id}"
            val dateStr = dateFormat.format(Date(m.recordedDateMillis.coerceAtLeast(1L)))
            recordLookup[id] = MemoryCitation(id, "Life Memory", m.title, dateStr, m.content.take(140))
            contextBuilder.appendLine("[$id] Date=$dateStr | Title=${m.title} | Source=${m.sourceLabel} | Tags=${m.tags.joinToString(",")} | Detail=${m.content.take(360)}")
        }
        promises.take(40).forEach { p ->
            val id = "promise:${p.id}"
            val dateStr = dateFormat.format(Date(p.dueDateMillis.coerceAtLeast(1L)))
            val amt = p.amountText?.let { " | Amount=$it" }.orEmpty()
            recordLookup[id] = MemoryCitation(id, "Promise", p.title, dateStr, "${p.directionEnum.label} · ${p.personName} (${p.statusEnum.label})")
            contextBuilder.appendLine("[$id] Due=$dateStr | Status=${p.status} | Direction=${p.directionEnum.label} | Person=${p.personName}$amt | Title=${p.title} | Context=${p.context.orEmpty().take(200)}")
        }
        waitingItems.take(40).forEach { w ->
            val id = "waiting:${w.id}"
            val dateStr = dateFormat.format(Date(w.expectedDateMillis.coerceAtLeast(1L)))
            recordLookup[id] = MemoryCitation(id, "Waiting For", w.title, dateStr, "Owner: ${w.ownerName} (${w.statusEnum.label})")
            contextBuilder.appendLine("[$id] Expected=$dateStr | Status=${w.status} | Category=${w.categoryEnum.label} | Owner=${w.ownerName} | Title=${w.title} | Notes=${w.notes.orEmpty().take(200)}")
        }
        inboxItems.take(30).forEach { i ->
            val id = "inbox:${i.id}"
            val dateStr = i.createdAt?.toDate()?.let { dateFormat.format(it) } ?: "Recent"
            recordLookup[id] = MemoryCitation(id, "Life Inbox", i.title, dateStr, i.notes?.take(120) ?: i.extractedSummary.orEmpty())
            contextBuilder.appendLine("[$id] Captured=$dateStr | Category=${i.category} | Status=${i.status} | Title=${i.title} | Notes=${i.notes.orEmpty().take(200)}")
        }
        timelineEvents.take(30).forEach { e ->
            val id = "timeline:${e.id}"
            val dateStr = dateFormat.format(Date(e.timestampMillis.coerceAtLeast(1L)))
            recordLookup[id] = MemoryCitation(id, "Timeline", e.title, dateStr, e.summary?.take(120) ?: e.relatedPerson.orEmpty())
            contextBuilder.appendLine("[$id] Date=$dateStr | Type=${e.eventType} | Completed=${e.completed} | Person=${e.relatedPerson.orEmpty()} | Title=${e.title} | Summary=${e.summary.orEmpty().take(200)}")
        }

        if (recordLookup.isEmpty()) {
            return MemoryAnswerResult(
                answer = "Your workspace has no saved memories, commitments, waiting items, or timeline events yet.",
                foundMatch = false,
                citations = emptyList(),
                followUpTip = "Capture a note or add a commitment first, then ask Life Memory anytime.",
                generatedByAi = false
            )
        }

        val prompt = """
            You are Life Memory Q&A. The user may ask in English, Hindi, or Hinglish.
            STRICT GROUNDING RULE:
            - Answer ONLY using the SAVED USER RECORDS provided below.
            - NEVER invent or assume any date, amount, person, event, or fact not explicitly in those records.
            - If the records do not contain an answer to the question, set foundMatch=false, return matchedRecordIds=[], and say: "No matching saved record was found in your LifeLoop history for this question."
            - If matching records exist, set foundMatch=true, list their exact bracketed IDs (e.g. "mem:abc", "promise:xyz") in matchedRecordIds, and summarize clearly with exact dates and amounts from the records.

            User Question: $cleanQuestion

            ${contextBuilder}
        """.trimIndent()

        val jsonString = runWithFallback(memoryModels) { model ->
            val response = model.generateContent(prompt)
            response.text.orEmpty()
        }

        if (jsonString.isBlank()) {
            return searchRecordsOfflineFallback(cleanQuestion, memories, promises, waitingItems, inboxItems, timelineEvents)
        }

        val json = JSONObject(jsonString)
        val found = json.optBoolean("foundMatch", false)
        val answer = json.optString("answer").trim().ifBlank {
            "No matching saved record was found in your LifeLoop history."
        }
        val idsArr = json.optJSONArray("matchedRecordIds")
        val citations = if (idsArr != null) {
            (0 until idsArr.length()).mapNotNull { idx ->
                val rawId = idsArr.optString(idx).trim().removePrefix("[").removeSuffix("]")
                recordLookup[rawId]
            }.distinctBy { it.id }
        } else emptyList()
        val tip = json.optString("followUpTip").trim().takeIf { it.isNotEmpty() }

        return MemoryAnswerResult(
            answer = answer,
            foundMatch = found && citations.isNotEmpty(),
            citations = citations,
            followUpTip = tip,
            generatedByAi = true
        )
    }

    private fun parseIsoDateOrDefault(iso: String): Long? {
        if (iso.isBlank()) return null
        return runCatching {
            val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(iso)
            parsed?.let {
                val cal = Calendar.getInstance().apply {
                    time = it
                    set(Calendar.HOUR_OF_DAY, 10)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                cal.timeInMillis
            }
        }.getOrNull()
    }

    companion object {
        fun buildOfflineFollowUpDrafts(
            subjectTitle: String,
            personName: String,
            amountText: String?,
            isOverdue: Boolean
        ): FollowUpDraftSet {
            val who = personName.ifBlank { "there" }
            val amtClause = amountText?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            val timingEn = if (isOverdue) "when you get a moment, since it is past the expected date" else "when convenient"
            val en = "Hi $who, following up on \"$subjectTitle\"$amtClause. Could you share a quick update $timingEn? Thank you."
            val hi = "नमस्ते $who, \"$subjectTitle\"$amtClause के बारे में एक छोटा सा फॉलो-अप है। कृपया जब समय मिले, इसका अपडेट साझा कर दें। धन्यवाद।"
            val hg = "Hi $who, \"$subjectTitle\"$amtClause ke baare mein ek gentle follow-up tha. Jab convenient ho please ek update share kar dijiye. Thanks!"
            return FollowUpDraftSet(
                english = en,
                hindi = hi,
                hinglish = hg,
                generatedByAi = false
            )
        }

        fun searchRecordsOfflineFallback(
            question: String,
            memories: List<LifeMemory>,
            promises: List<PromiseItem>,
            waitingItems: List<WaitingItem>,
            inboxItems: List<InboxItem>,
            timelineEvents: List<TimelineEvent>
        ): MemoryAnswerResult {
            val qLower = question.lowercase(Locale.US)
            val dateFormat = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
            val stopWords = setOf(
                "when", "what", "who", "whom", "which", "where", "why", "how",
                "did", "does", "done", "was", "were", "are", "the", "for", "and",
                "last", "month", "week", "year", "about", "from", "with", "have",
                "has", "had", "can", "could", "would", "should", "will", "any",
                "all", "your", "our", "you", "they", "them", "this", "that",
                "happened", "important", "things", "record", "records", "saved",
                "maine", "mere", "meri", "kya", "kab", "kis", "kisko", "kaun",
                "hai", "tha", "thi", "the", "mein", "aur", "par", "nahi"
            )
            val keywords = qLower.split(Regex("[^a-z0-9\\u0900-\\u097F]+"))
                .filter { it.length >= 3 && it !in stopWords }
                .distinct()

            val citations = mutableListOf<MemoryCitation>()
            val asksOverdue = "overdue" in qLower || "late" in qLower || "pending" in qLower
            val asksWaiting = "waiting" in qLower || "wait" in qLower || "ruka" in qLower
            val asksOwes = "owe" in qLower || "owes" in qLower || "money" in qLower || "paisa" in qLower || "udhar" in qLower

            val now = System.currentTimeMillis()
            memories.forEach { m ->
                val hay = "${m.title} ${m.content} ${m.sourceLabel} ${m.tags.joinToString(" ")}".lowercase(Locale.US)
                if (keywords.any { it in hay }) {
                    citations += MemoryCitation("mem:${m.id}", "Life Memory", m.title, dateFormat.format(Date(m.recordedDateMillis.coerceAtLeast(1L))), m.content.take(140))
                }
            }
            promises.forEach { p ->
                val hay = "${p.title} ${p.personName} ${p.context.orEmpty()} ${p.amountText.orEmpty()}".lowercase(Locale.US)
                val matchOverdue = asksOverdue && p.isEffectivelyOverdue(now)
                val matchOwes = asksOwes && (!p.amountText.isNullOrBlank() || p.directionEnum == PromiseDirection.MADE_TO_ME)
                if (matchOverdue || matchOwes || keywords.any { it in hay }) {
                    val amt = p.amountText?.let { " · $it" }.orEmpty()
                    citations += MemoryCitation("promise:${p.id}", "Promise", p.title, dateFormat.format(Date(p.dueDateMillis.coerceAtLeast(1L))), "${p.directionEnum.label} · ${p.personName}$amt (${p.statusEnum.label})")
                }
            }
            waitingItems.forEach { w ->
                val hay = "${w.title} ${w.ownerName} ${w.notes.orEmpty()} ${w.categoryEnum.label}".lowercase(Locale.US)
                val matchWaiting = asksWaiting && w.statusEnum != WaitingStatus.RECEIVED
                val matchOverdue = asksOverdue && w.isEffectivelyOverdue(now)
                if (matchWaiting || matchOverdue || keywords.any { it in hay }) {
                    citations += MemoryCitation("waiting:${w.id}", "Waiting For", w.title, dateFormat.format(Date(w.expectedDateMillis.coerceAtLeast(1L))), "${w.ownerName} · ${w.statusEnum.label}")
                }
            }
            inboxItems.forEach { i ->
                val hay = "${i.title} ${i.notes.orEmpty()} ${i.extractedSummary.orEmpty()}".lowercase(Locale.US)
                if (keywords.any { it in hay }) {
                    val d = i.createdAt?.toDate()?.let { dateFormat.format(it) } ?: "Recent"
                    citations += MemoryCitation("inbox:${i.id}", "Life Inbox", i.title, d, i.notes?.take(120) ?: i.categoryEnum.label)
                }
            }
            timelineEvents.forEach { e ->
                val hay = "${e.title} ${e.summary.orEmpty()} ${e.relatedPerson.orEmpty()}".lowercase(Locale.US)
                if (keywords.any { it in hay }) {
                    citations += MemoryCitation("timeline:${e.id}", "Timeline", e.title, dateFormat.format(Date(e.timestampMillis.coerceAtLeast(1L))), e.summary?.take(120) ?: e.eventTypeEnum.label)
                }
            }

            val topCitations = citations.distinctBy { it.id }.take(6)
            return if (topCitations.isEmpty()) {
                MemoryAnswerResult(
                    answer = "No matching saved record was found in your LifeLoop history for \"$question\".",
                    foundMatch = false,
                    citations = emptyList(),
                    followUpTip = "Try searching by person name, category, or saving a note in Life Memory first.",
                    generatedByAi = false
                )
            } else {
                val summaryLines = topCitations.joinToString("\n") { "• ${it.sourceKind}: ${it.title} (${it.dateLabel}) — ${it.snippet}" }
                MemoryAnswerResult(
                    answer = "Found ${topCitations.size} matching saved record(s) in your workspace:\n$summaryLines",
                    foundMatch = true,
                    citations = topCitations,
                    followUpTip = "Enable AI processing in Settings for synthesized natural-language summaries.",
                    generatedByAi = false
                )
            }
        }
    }
}
