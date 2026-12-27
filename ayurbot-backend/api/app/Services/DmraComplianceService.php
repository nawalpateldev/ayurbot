<?php

namespace App\Services;

/**
 * Deterministic compliance scanner for India's Drugs and Magic Remedies
 * (Objectionable Advertisements) Act, 1954 (DMRA) and Ayush/ASCI norms.
 * Mirrors the shared Android DmraComplianceEngine rules.
 */
class DmraComplianceService
{
    /**
     * @var array<int, array{pattern: string, label: string, severity: string, suggestion: string}>
     */
    private const RULES = [
        [
            'pattern' => '/\b(permanent|guaranteed|100%\s*guaranteed|miracle|sure[\s-]?shot)\s+(cure|remedy|result|fix|relief)\b/i',
            'label' => 'Guaranteed / miracle cure',
            'severity' => 'block',
            'suggestion' => "Use 'traditionally supports wellness' or 'used as part of a balanced routine'.",
        ],
        [
            'pattern' => '/\b(cures?|reverses?|eradicates?|eliminates?)\s+(diabetes|sugar|cancer|tumou?r|hiv|aids|asthma|hypertension|bp|blood\s*pressure|blindness|cataract|paralysis|epilepsy|heart\s*disease|kidney\s*(?:failure|stone)|obesity|arthritis)\b/i',
            'label' => 'Disease cure/reversal claim',
            'severity' => 'block',
            'suggestion' => 'Describe traditional herbal support and advise consulting a licensed Vaidya.',
        ],
        [
            'pattern' => '/\b(diabetes|cancer|bp|blood\s*pressure|asthma|paralysis|cataract|hiv|aids)\s+(cure|ka\s*pakka\s*ilaj|jad\s*se\s*khatam)\b/i',
            'label' => 'Scheduled disease cure phrase',
            'severity' => 'block',
            'suggestion' => 'Frame strictly around general well-being and lifestyle support.',
        ],
        [
            'pattern' => '/(मधुमेह|कैंसर|शुगर|लकवा|मोतियाबिंद|दमा|बीपी)\s*(का\s*)?(पक्का\s*इलाज|जड़\s*से\s*(?:खत्म|इलाज)|गारंटीड\s*इलाज)/u',
            'label' => 'Prohibited Hindi disease cure claim',
            'severity' => 'block',
            'suggestion' => "'पारंपरिक रूप से स्वास्थ्य संतुलन में सहायक' जैसी संतुलित भाषा का उपयोग करें।",
        ],
        [
            'pattern' => '/\b(replaces?|stop|quit)\s+(insulin|allopath(?:ic|y)|prescribed\s*medicine|doctor\s*medicine)\b/i',
            'label' => 'Stop prescribed medicine claim',
            'severity' => 'block',
            'suggestion' => 'Advise buyers to consult their physician before altering any medication.',
        ],
        [
            'pattern' => '/\bno\.?\s*1\b|\bbest\s+(?:in\s+india|ayurvedic\s+cure)\b/i',
            'label' => 'Unverified superlative (#1 / Best cure)',
            'severity' => 'block',
            'suggestion' => 'Highlight factual ingredients, GMP certification, and batch purity instead.',
        ],
        [
            'pattern' => '/\b(zero|no)\s+side[\s-]?effects?\b|\b100%\s*safe\b/i',
            'label' => 'Zero side effects / 100% safe',
            'severity' => 'warn',
            'suggestion' => "Replace with 'generally well-tolerated; follow suggested dosage'.",
        ],
        [
            'pattern' => '/\bclinically\s+proven\b/i',
            'label' => 'Clinically proven',
            'severity' => 'warn',
            'suggestion' => "Prefer 'traditionally referenced in classical Ayurvedic texts'.",
        ],
        [
            'pattern' => '/\binstant\s+(weight\s*loss|relief|results?)\b/i',
            'label' => 'Instant weight loss / results',
            'severity' => 'warn',
            'suggestion' => "Use 'supports gradual wellness alongside diet and exercise'.",
        ],
    ];

    /**
     * @param  array<string, string|null>  $fields
     * @return array{status: string, has_blocking: bool, issues: array<int, array{term: string, severity: string, label: string, suggestion: string}>}
     */
    public function evaluateFields(array $fields): array
    {
        $combined = implode("\n", array_filter(array_map(
            fn ($v) => trim((string) ($v ?? '')),
            $fields
        )));

        if ($combined === '') {
            return ['status' => 'screened', 'has_blocking' => false, 'issues' => []];
        }

        $issues = [];
        $hasBlocking = false;

        foreach (self::RULES as $rule) {
            if (preg_match($rule['pattern'], $combined, $matches) === 1) {
                $issues[] = [
                    'term' => mb_substr(trim($matches[0]), 0, 48) ?: $rule['label'],
                    'severity' => $rule['severity'],
                    'label' => $rule['label'],
                    'suggestion' => $rule['suggestion'],
                ];
                if ($rule['severity'] === 'block') {
                    $hasBlocking = true;
                }
            }
        }

        return [
            'status' => $hasBlocking ? 'flagged' : 'screened',
            'has_blocking' => $hasBlocking,
            'issues' => $issues,
        ];
    }
}
