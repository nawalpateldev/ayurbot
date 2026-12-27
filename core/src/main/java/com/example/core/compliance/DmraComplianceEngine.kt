package com.example.core.compliance

/**
 * Deterministic compliance scanner implementing key guardrails for India's
 * Drugs and Magic Remedies (Objectionable Advertisements) Act, 1954 (DMRA)
 * and Ministry of Ayush ethical communication norms.
 */
enum class DmraSeverity {
    BLOCK,
    WARN
}

enum class DmraStatus(val key: String) {
    SCREENED("screened"),
    FLAGGED("flagged")
}

data class DmraIssue(
    val term: String,
    val severity: DmraSeverity,
    val reason: String,
    val suggestion: String
)

data class DmraReport(
    val status: DmraStatus,
    val issues: List<DmraIssue>
) {
    val hasBlockingViolations: Boolean get() = issues.any { it.severity == DmraSeverity.BLOCK }
    val hasWarnings: Boolean get() = issues.any { it.severity == DmraSeverity.WARN }
    val flaggedTerms: List<String> get() = issues.map { it.term }.distinct()
}

private data class DmraRule(
    val regex: Regex,
    val displayTerm: String,
    val severity: DmraSeverity,
    val reason: String,
    val suggestion: String
)

object DmraComplianceEngine {

    private val rules: List<DmraRule> = listOf(
        // Hard-blocked cure / miracle / DMRA Schedule disease-cure claims (English + Hindi/Hinglish)
        DmraRule(
            regex = Regex("""\b(permanent|guaranteed|100%\s*guaranteed|miracle|sure[\s-]?shot)\s+(cure|remedy|result|fix|relief)\b""", RegexOption.IGNORE_CASE),
            displayTerm = "Guaranteed / miracle cure",
            severity = DmraSeverity.BLOCK,
            reason = "Miracle or guaranteed cure claims are prohibited under DMRA 1954.",
            suggestion = "Use 'traditionally supports wellness' or 'used as part of a balanced routine'."
        ),
        DmraRule(
            regex = Regex("""\b(cures?|reverses?|eradicates?|eliminates?)\s+(diabetes|sugar|cancer|tumou?r|hiv|aids|asthma|hypertension|bp|blood\s*pressure|blindness|cataract|paralysis|epilepsy|heart\s*disease|kidney\s*(?:failure|stone)|obesity|arthritis)\b""", RegexOption.IGNORE_CASE),
            displayTerm = "Disease cure/reversal claim",
            severity = DmraSeverity.BLOCK,
            reason = "Claiming to cure or reverse scheduled chronic diseases violates DMRA 1954.",
            suggestion = "Describe traditional herbal support and advise consulting a licensed Vaidya."
        ),
        DmraRule(
            regex = Regex("""\b(diabetes|cancer|bp|blood\s*pressure|asthma|paralysis|cataract|hiv|aids)\s+(cure|ka\s*pakka\s*ilaj|jad\s*se\s*khatam)\b""", RegexOption.IGNORE_CASE),
            displayTerm = "Scheduled disease cure phrase",
            severity = DmraSeverity.BLOCK,
            reason = "Promising to cure listed diseases (English/Hinglish) is illegal under DMRA 1954.",
            suggestion = "Frame strictly around general well-being and lifestyle support."
        ),
        DmraRule(
            regex = Regex("""(मधुमेह|कैंसर|शुगर|लकवा|मोतियाबिंद|दमा|बीपी)\s*(का\s*)?(पक्का\s*इलाज|जड़\s*से\s*(?:खत्म|इलाज)|गारंटीड\s*इलाज)"""),
            displayTerm = "प्रतिबंधित रोग उपचार दावा",
            severity = DmraSeverity.BLOCK,
            reason = "DMRA 1954 के तहत गंभीर रोगों के पक्के इलाज का दावा प्रतिबंधित है।",
            suggestion = "'पारंपरिक रूप से स्वास्थ्य संतुलन में सहायक' जैसी संतुलित भाषा का उपयोग करें।"
        ),
        DmraRule(
            regex = Regex("""\b(replaces?|stop|quit)\s+(insulin|allopath(?:ic|y)|prescribed\s*medicine|doctor\s*medicine)\b""", RegexOption.IGNORE_CASE),
            displayTerm = "Stop prescribed medicine claim",
            severity = DmraSeverity.BLOCK,
            reason = "Advising shoppers to replace prescribed medication is unsafe and prohibited.",
            suggestion = "State that buyers should consult their physician before altering any medication."
        ),
        DmraRule(
            regex = Regex("""\bno\.?\s*1\b|\bbest\s+(?:in\s+india|ayurvedic\s+cure)\b""", RegexOption.IGNORE_CASE),
            displayTerm = "Unverified superlative (#1 / Best cure)",
            severity = DmraSeverity.BLOCK,
            reason = "Superlatives like '#1' or 'best cure' violate Ayush/ASCI ethical advertising codes.",
            suggestion = "Highlight factual ingredients, GMP certification, and batch purity instead."
        ),
        // Soft warnings with actionable compliant phrasing
        DmraRule(
            regex = Regex("""\b(zero|no)\s+side[\s-]?effects?\b|\b100%\s*safe\b""", RegexOption.IGNORE_CASE),
            displayTerm = "Zero side effects / 100% safe",
            severity = DmraSeverity.WARN,
            reason = "Absolute safety claims are flagged by ASCI and CCPA guidelines.",
            suggestion = "Replace with 'generally well-tolerated; follow suggested dosage'."
        ),
        DmraRule(
            regex = Regex("""\bclinically\s+proven\b""", RegexOption.IGNORE_CASE),
            displayTerm = "Clinically proven",
            severity = DmraSeverity.WARN,
            reason = "Only claim 'clinically proven' if a published trial exists for this exact formulation.",
            suggestion = "Prefer 'traditionally referenced in classical Ayurvedic texts'."
        ),
        DmraRule(
            regex = Regex("""\binstant\s+(weight\s*loss|relief|results?)\b""", RegexOption.IGNORE_CASE),
            displayTerm = "Instant weight loss / results",
            severity = DmraSeverity.WARN,
            reason = "Instant-outcome wording risks DMRA/ASCI scrutiny.",
            suggestion = "Use 'supports gradual wellness alongside diet and exercise'."
        ),
        DmraRule(
            regex = Regex("""\b(cures?|treats?|heals?)\b""", RegexOption.IGNORE_CASE),
            displayTerm = "Cure / treat wording",
            severity = DmraSeverity.WARN,
            reason = "Therapeutic claims should be softened for OTC marketplace listings.",
            suggestion = "Prefer 'supports', 'traditionally used for', or 'helps maintain'."
        )
    )

    fun evaluateMedicineFields(
        name: String,
        description: String,
        symptoms: String,
        diseases: String,
        usageInstructions: String
    ): DmraReport {
        val combined = listOf(name, description, symptoms, diseases, usageInstructions)
            .filter { it.isNotBlank() }
            .joinToString("\n")
        return evaluateText(combined)
    }

    fun evaluateText(text: String): DmraReport {
        if (text.isBlank()) {
            return DmraReport(status = DmraStatus.SCREENED, issues = emptyList())
        }
        val issues = rules.mapNotNull { rule ->
            val match = rule.regex.find(text) ?: return@mapNotNull null
            DmraIssue(
                term = match.value.trim().take(48).ifBlank { rule.displayTerm },
                severity = rule.severity,
                reason = rule.reason,
                suggestion = rule.suggestion
            )
        }.distinctBy { "${it.severity}_${it.reason}" }

        val status = if (issues.any { it.severity == DmraSeverity.BLOCK }) {
            DmraStatus.FLAGGED
        } else {
            DmraStatus.SCREENED
        }
        return DmraReport(status = status, issues = issues)
    }
}
