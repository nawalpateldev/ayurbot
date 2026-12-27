export interface DmraIssue {
  term: string;
  severity: 'block' | 'warn';
  label: string;
  suggestion: string;
}

export interface DmraReport {
  status: 'screened' | 'flagged';
  hasBlocking: boolean;
  issues: DmraIssue[];
}

const RULES: Array<{ regex: RegExp; label: string; severity: 'block' | 'warn'; suggestion: string }> = [
  {
    regex: /\b(permanent|guaranteed|100%\s*guaranteed|miracle|sure[\s-]?shot)\s+(cure|remedy|result|fix|relief)\b/i,
    label: 'Guaranteed / miracle cure',
    severity: 'block',
    suggestion: "Use 'traditionally supports wellness' or 'used as part of a balanced routine'.",
  },
  {
    regex: /\b(cures?|reverses?|eradicates?|eliminates?)\s+(diabetes|sugar|cancer|tumou?r|hiv|aids|asthma|hypertension|bp|blood\s*pressure|blindness|cataract|paralysis|epilepsy|heart\s*disease|kidney\s*(?:failure|stone)|obesity|arthritis)\b/i,
    label: 'Disease cure/reversal claim',
    severity: 'block',
    suggestion: 'Describe traditional herbal support and advise consulting a licensed Vaidya.',
  },
  {
    regex: /\b(diabetes|cancer|bp|blood\s*pressure|asthma|paralysis|cataract|hiv|aids)\s+(cure|ka\s*pakka\s*ilaj|jad\s*se\s*khatam)\b/i,
    label: 'Scheduled disease cure phrase',
    severity: 'block',
    suggestion: 'Frame strictly around general well-being and lifestyle support.',
  },
  {
    regex: /(मधुमेह|कैंसर|शुगर|लकवा|मोतियाबिंद|दमा|बीपी)\s*(का\s*)?(पक्का\s*इलाज|जड़\s*से\s*(?:खत्म|इलाज)|गारंटीड\s*इलाज)/u,
    label: 'Prohibited Hindi disease cure claim',
    severity: 'block',
    suggestion: "'पारंपरिक रूप से स्वास्थ्य संतुलन में सहायक' जैसी संतुलित भाषा का उपयोग करें।",
  },
  {
    regex: /\b(replaces?|stop|quit)\s+(insulin|allopath(?:ic|y)|prescribed\s*medicine|doctor\s*medicine)\b/i,
    label: 'Stop prescribed medicine claim',
    severity: 'block',
    suggestion: 'Advise buyers to consult their physician before altering any medication.',
  },
  {
    regex: /\bno\.?\s*1\b|\bbest\s+(?:in\s+india|ayurvedic\s+cure)\b/i,
    label: 'Unverified superlative (#1 / Best cure)',
    severity: 'block',
    suggestion: 'Highlight factual ingredients, GMP certification, and batch purity instead.',
  },
  {
    regex: /\b(zero|no)\s+side[\s-]?effects?\b|\b100%\s*safe\b/i,
    label: 'Zero side effects / 100% safe',
    severity: 'warn',
    suggestion: "Replace with 'generally well-tolerated; follow suggested dosage'.",
  },
  {
    regex: /\bclinically\s+proven\b/i,
    label: 'Clinically proven',
    severity: 'warn',
    suggestion: "Prefer 'traditionally referenced in classical Ayurvedic texts'.",
  },
  {
    regex: /\binstant\s+(weight\s*loss|relief|results?)\b/i,
    label: 'Instant weight loss / results',
    severity: 'warn',
    suggestion: "Use 'supports gradual wellness alongside diet and exercise'.",
  },
];

export function evaluateDmraFields(fields: Array<string | null | undefined>): DmraReport {
  const combined = fields.map((v) => (v ?? '').trim()).filter(Boolean).join('\n');
  if (!combined) return { status: 'screened', hasBlocking: false, issues: [] };

  const issues: DmraIssue[] = [];
  let hasBlocking = false;

  for (const rule of RULES) {
    const match = rule.regex.exec(combined);
    if (match) {
      issues.push({
        term: match[0].trim().slice(0, 48) || rule.label,
        severity: rule.severity,
        label: rule.label,
        suggestion: rule.suggestion,
      });
      if (rule.severity === 'block') hasBlocking = true;
    }
  }

  return { status: hasBlocking ? 'flagged' : 'screened', hasBlocking, issues };
}
