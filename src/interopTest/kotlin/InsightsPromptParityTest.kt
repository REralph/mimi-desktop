import com.example.a2desktop.logic.DEFAULT_COPY_PROMPT
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The PC's Settings → Copy data ([com.example.a2desktop.logic.buildPromptWithData]) is a port of the phone's menu copy (ui/insights/InsightsPrompt.kt): the AI analysis texts must be the phone's WORD FOR WORD, or the two
 * apps would ask the AI different things. This reads both source files and compares the four instruction texts, the habit-by-habit instruction function, the keyword matcher and the default request.
 */
class InsightsPromptParityTest {
    private val phoneFile = File("../../AndroidStudioProjects/a2/app/src/main/java/com/example/a2/ui/insights/InsightsPrompt.kt")
    private val phoneSettings = File("../../AndroidStudioProjects/a2/app/src/main/java/com/example/a2/data/PromptSettings.kt")
    private val pcFile = File("src/main/kotlin/com/example/a2desktop/logic/InsightsPrompt.kt")

    private fun text(file: File): String {
        assertTrue(file.exists(), "missing ${file.path}")
        return file.readText().replace("\r\n", "\n")
    }

    private fun constants(source: String): Map<String, String> =
        Regex("private const val (\\w+) = \"\"\"(.*?)\"\"\"", RegexOption.DOT_MATCHES_ALL).findAll(source).associate { it.groupValues[1] to it.groupValues[2] }

    /** A top-level function's whole text, from its doc comment (if it has one) to the closing brace at column 0. */
    private fun function(source: String, signature: String): String {
        val at = source.indexOf(signature)
        assertTrue(at >= 0, "no $signature")
        val lines = source.substring(0, at).split("\n")
        // back over the doc comment above it
        var start = at
        val before = source.substring(0, at).trimEnd('\n')
        if (before.endsWith("*/")) start = before.lastIndexOf("/**")
        val end = source.indexOf("\n}\n", at) + 3
        check(lines.isNotEmpty())
        return source.substring(start, end)
    }

    private fun asPc(phoneText: String) = phoneText.replace("CustomHabit", "Habit").replace("isStreakHabit", "isStreak")

    @Test fun theFourAnalysisTextsAreThePhonesWordForWord() {
        val phone = constants(text(phoneFile))
        val pc = constants(text(pcFile))
        assertEquals(setOf("GENERAL_INSTRUCTIONS", "WORKOUT_ANALYSIS_INSTRUCTIONS", "CORRELATION_INSTRUCTIONS", "WEEKLY_STATUS_INSTRUCTIONS"), phone.keys, "the phone's texts")
        assertEquals(phone.keys, pc.keys)
        phone.forEach { (name, body) -> assertEquals(body, pc.getValue(name), "$name differs between the phone and the PC") }
    }

    @Test fun theHabitByHabitInstructionsAndTheKeywordMatcherAreThePhonesToo() {
        val phone = text(phoneFile)
        val pc = text(pcFile)
        assertEquals(asPc(function(phone, "private fun buildAnalysisInstructions")), function(pc, "private fun buildAnalysisInstructions"))
        assertEquals(asPc(function(phone, "private fun matchesAny")), function(pc, "private fun matchesAny"))
    }

    @Test fun theDefaultRequestIsThePhonesDefault() {
        val source = text(phoneSettings)
        val declaration = source.substringAfter("const val DEFAULT_CUSTOM_PROMPT =").substringBefore("\n\n")
        val phoneDefault = Regex("\"([^\"]*)\"").findAll(declaration).joinToString("") { it.groupValues[1] }
        assertTrue(phoneDefault.isNotEmpty(), "found the phone's default request")
        assertEquals(phoneDefault, DEFAULT_COPY_PROMPT)
    }
}
