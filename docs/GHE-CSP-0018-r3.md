# GHE 0018-r3: inactive configuration correction

Candidate revision of 0018-r2. Parent: 05eff5faee5e9a3d79dcebe6e2970416b3bc268c.
Contract: HTTP-001. NOT_QUALIFIED.

The module switch is parsed first. Disabled CSP ignores inactive subordinate
settings; a malformed module switch is still rejected. Enabled CSP validates
subordinate settings and rejects unavailable enforcement as before.

Local isolated Java 21 verification (not a Maven or servlet test):
- Original production class Git blob 5cc77690bd4aaf4c2990223a2175e9a568125e1d.
- Revised production class Git blob f0258e4a4829573f5997820bf66ffe117bd3e7a3.
- Upstream BooleanGuacamoleProperty Git blob 8fd51e702383f7ff7d4346a21e916da43469cf82.
- Original and revised class each executed 50,000,000 configuration loads
  covering all 24 permitted boolean combinations; zero output discrepancies.
- Eight unsupported enforcement combinations rejected for each revision.
- Malformed subordinate setting: original rejected even with module disabled;
  revised ignores it when disabled and rejects it when enabled.
- Environment, GuacamoleProperty interface and exception classes were minimal
  local test doubles; this does not establish integration with the full WAR.
- Full Maven, JUnit, servlet and browser qualification remains NOT_RUN.

Added JUnit regressions and repeatable configuration loading test. For a
Maven validation run, set -Dghe.validation.iterations=50000000 and confirm
that the test JVM receives the property. Default unit-test count is 2400.

Do not infer 50 million distinct inputs or complete HTTP/XSS coverage from
these repeated configuration tests. No application deployment authorized by
this result. CSP remains observation-only; MessageFormat compatibility is
still required before enforcement.
