# Explainable recommendation contract

Status: design proposal; not implemented in the current Java prototype.

## Goal

Return a small, deterministic set of catalogue recommendations with a user-readable explanation for each result. The system must explain only signals it actually used. It must not invent community ratings, viewing history, streaming availability, or personal preferences.

## Input contract

A recommendation request may contain an optional authenticated account resolved from the server-side principal, explicitly selected genre and language preferences, an optional supported mood selection, and a bounded result limit.

Do not accept an arbitrary account ID as proof of identity. Anonymous requests use only explicit request filters and catalogue metadata. Missing profile data is a valid cold-start state, not an error.

## Candidate generation and scoring

1. Fetch eligible catalogue titles using explicit filters and exclude titles the authenticated account has marked as watched, when that history exists.
2. Score each candidate using only available normalized metadata: genre overlap, language match, and mood-tag match.
3. Keep weights in one versioned configuration. Normalize each feature to [0, 1] before combining it.
4. Sort by descending score, then stable catalogue title ID ascending to make ties deterministic.
5. Return at most the requested bounded limit.

Proposed baseline:

```text
score = 0.50 * genre_overlap
      + 0.30 * language_match
      + 0.20 * mood_overlap
```

Feature definitions for the baseline:

- Genre overlap is Jaccard similarity between the explicitly selected genre set and the candidate's genre set.
- Language match is 1 only when normalized language codes are equal; otherwise it is 0.
- Mood overlap is Jaccard similarity between the selected supported mood-tag set and the candidate's mood-tag set.
- An empty or unavailable feature set contributes 0. The denominator remains the fixed weight sum; do not renormalize remaining features, because that would make scores incomparable across candidates with different metadata completeness.

These weights and feature definitions are an initial engineering hypothesis, not empirically validated quality claims. Missing metadata contributes no positive evidence; it must not be treated as a match.

## Explanation contract

Each result includes title ID and display title, an internal ranking score clearly distinguished from a public rating, positive matched signals that contributed to the score, and a short explanation assembled from those signals.

Example: “Suggested because its genre and language match your selected filters.”

Do not expose raw profile fields, private watch history, or another account's activity in explanations. If no positive signal is available, omit the recommendation rather than manufacture an explanation.

## Safety and privacy

- Derive account identity from the authenticated principal.
- Read only the minimum profile fields needed for ranking.
- Do not log personal preference payloads or watch history.
- Keep anonymous catalogue recommendations independent of account data.
- Use synthetic profiles and catalogue fixtures in tests.
- Do not claim real-time streaming availability unless a verified provider integration supplies it.

## Acceptance tests

| Case | Expected behaviour |
| --- | --- |
| Genre and language both match | Both signals appear in the explanation |
| Only genre matches | Explanation mentions genre only |
| Candidate metadata is missing | Missing feature adds no score and weights are not renormalized |
| Two candidates have equal scores | Stable title-ID tie-break |
| No positive signal exists | Candidate is omitted |
| Anonymous request includes a forged account ID | ID is ignored or rejected; no profile lookup |
| Account A requests recommendations | Only A's permitted profile signals are read |
| Result limit is invalid or exceeds the configured maximum | Request is rejected or safely bounded according to the API contract |
| No profile exists | Explicit filters still produce valid cold-start results |

## Evaluation before enabling personalization

Evaluate on a held-out, synthetic query-to-relevant-title set. Report precision@k and recall@k, and compare against a deterministic metadata baseline. Keep the split fixed and publish the fixture-generation method. Do not tune weights on the held-out set.

To reduce evaluation leakage, split by query intent or synthetic user group before generating any derived examples; do not let near-duplicate queries or the same synthetic profile appear in both training/tuning and held-out partitions. Freeze the candidate catalogue snapshot and relevance labels for the evaluation run. If there is no separate training step, use a development partition for weight selection and reserve the held-out partition for one final report. Include the number of queries, relevant items, and empty-relevance queries alongside each metric so small denominators are visible. Treat this as a reproducibility protocol, not evidence of recommendation quality until an executable evaluator and results exist.

## Interview notes

Candidate generation narrows the search space; ranking orders those candidates. Jaccard similarity measures set overlap as intersection divided by union. A score is not automatically a probability or a user-facing rating. Keeping the weight denominator fixed avoids rewarding candidates merely for missing metadata. Deterministic tie-breaking makes tests reproducible. A cold-start path prevents missing profile data from becoming a server error. Explanations should be derived from the same feature contributions used by the ranker, avoiding post-hoc rationales that do not reflect the actual decision.
