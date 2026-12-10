# GHE 0020 — CSP policy serialization, first increment

Status: CANDIDATE / NOT_QUALIFIED. Parent 0019-r2. HTTP-001.
This is the policy-generation portion of 0020, not enforcement. The existing
index filter still adds only Content-Security-Policy-Report-Only. CSP remains
off by default. Enabled enforcement is rejected before activation. No changes
to the frontend bootstrap, Nginx, stable branches or production.

## Behavior

Fourteen configurable source lists and five execution/upgrade switches;
script-src-attr is fixed to 'none', style-src-attr follows the inline-style
switch. Defaults follow GHE-CONFIGURATION.md. Source values accept 'self',
'none' alone, explicit http(s) origins without paths (ws(s) only for
connect-src), data: for image/font and blob: for image/font/media/worker.
Whitespace-separated values, deduplication and deterministic ordering.
Deliberately reject wildcard, path, arbitrary keyword, scheme-only and other
unimplemented CSP syntax. Separate switches own execution exceptions.
Explicit port range 1–65535; list cap 2048 characters, policy cap 8192.
Unsafe-eval also permits WebAssembly compilation in supporting browsers;
wasm-unsafe-eval does not independently prohibit WebAssembly in that mode.
Report-Only is observational; some directives (e.g. upgrade-insecure-requests)
are not enforced by a report-only policy. No report collector is present.

Nonce, strict-dynamic, Trusted Types and reporting activation are explicitly
rejected. Trusted Types policy names remain reserved. Unknown GHE key
enumeration and frontend bootstrap are still pending. Browser syntax,
effective header sizes and all routes require container/browser testing.

## Validation

Compiled the production classes and standalone checks with javac 21.0.12.1
using actual guacamole-ext and guacamole-common libraries from the reference WAR
(SHA-256 b9df71484a33f5378ca225b3c7bc04aa1b820844cd82dbdb4cfde08ed903d994).
Environment is an in-memory proxy invoking the real property parsers; no
Tomcat/browser was executed. Regressions include disabled mode, malformed
settings, unsupported flags, all 14 source lists, IPv6/WebSocket origin,
contradictory flags, invalid source syntax and size limits.

Five independent processes each rendered 10,000,000 policies, 128 reference
cases (32 switch combinations x 4 connect-src values), compared exact strings,
0 mismatches, all regression suites PASS. Loop durations seconds:
3.536, 3.689, 3.189, 3.314, 3.252. Total 16.980 seconds (loop timings only).
Source lists are validated before the repetition; this is 50 million renders,
not 50 million unique source-list parses or browser requests.
Production configuration blob f0a875f7c22d1c314cd594dc8cd5cbcd0cd2974c;
policy blob a8183297c1c4bf7c8d8ca863f71e2ce1608a14b8;
standalone checks blob e3ca4f4d4321d7f615d2523a2c8b2db1b811b677.
JUnit wrapper added but Maven/JUnit suite NOT_RUN. The standalone harness
is the executed evidence. Full WAR build, actual config-file loading,
servlet dispatch, browser and enforcement qualification remain NOT_RUN.

Run the standalone checks with the two reference Guacamole JARs on the
classpath, or run the JUnit suite with -Dghe.validation.iterations=50000000
after the normal dependencies are available. No production activation is
authorized by this result.
