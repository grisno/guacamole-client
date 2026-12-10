# GHE 0019 — MessageFormat compatibility experiment

Status: CANDIDATE / NOT_QUALIFIED. Parent client patch 0018-r3.
HTTP-001 / HTTP-029. Experimental files outside the frontend src tree; no
webpack import, AngularJS configuration change, CSP enforcement, dependency
change or runtime activation.

The evaluator reuses the already pinned MessageFormat 1.0.2 parser, locale
rules and number/select/plural runtime. It builds closures from the parsed
message rather than generating executable strings. Only default interpolation
semantics are considered; formatter tokens are rejected explicitly.
Prototype parameters are restricted to own properties. No claim is made
about arbitrary extension formatters or full legacy error-message equivalence.

## Evidence

Baseline artifact: distribution run 48293457066, attempt 1, candidate,
client commit 8b203bcb9c0afcab3c9488fbc4a93c0c7daddca8.
WAR SHA-256 b9df71484a33f5378ca225b3c7bc04aa1b820844cd82dbdb4cfde08ed903d994
matched the local evidence manifest. Recovered original dependencies from
the WAR JavaScript source map for isolated offline verification. Thirteen
extension JARs with translation resources were also checked against their
manifest hashes. This is local artifact integrity, not a new attestation.

- 12,368 core strings, 16 languages; 1,226 extension strings, 88 JSON files.
- 13,587 accepted messages; 7 original compiler/parser rejections reproduced.
- 18,491 reference parameter/message cases, including 5,206 parameterized cases.
- 50,000,000 repeated evaluations (25,000,000 scheduled from parameterized pool),
  zero mismatches; Node v22.16.0 with --disallow-code-generation-from-strings.
- Fixture SHA-256: 44490cfa65ca5648b73ee90364b52f3e9b62bdc44acd31e3ab38dbcc6efb6b30.
- Elapsed time 31.013219545 seconds for the repeated loop, not a browser benchmark.
- Evaluator blob d91338403f901c9a7fe1f017ec31f0a63d779a84.
- Harness blob 09faa93c7da424f3ee84ed2aab6d2db69ffb5aa9.

## Reproduction

Run from the frontend directory after installing its locked dependencies.
Supply directories of locale JSON files extracted from the verified WAR
and extension JARs (each filename must be its locale identifier).

    node ghe-experimental/validate.cjs generate fixtures.json 50000000 translations extension-translations
    node --disallow-code-generation-from-strings ghe-experimental/validate.cjs verify fixtures.json 50000000

The reference generation uses the original compiler offline. Verification
uses only the experimental evaluator, compares values/types or error class,
and fails on the first mismatch. Iterations repeat a finite corpus; they
are not unique inputs or independent security tests.

## Remaining acceptance gates

The seven pre-existing malformed or locale-invalid strings remain unresolved;
the prototype must not silently bypass them. The real Angular Translate
adapter performs sanitization, numeric coercion, caching and locale selection.
Those behaviors, merged translation resources, custom branding, unsupported
formatters, ordinal/offset/nesting outside the corpus, browser compatibility,
runtime performance/memory, Maven build and strict CSP end-to-end testing
remain NOT_RUN or unqualified. No activation or promotion is implied.
