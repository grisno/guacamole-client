# GHE 0019-r2 — Angular Translate adapter integration candidate

Status: CANDIDATE / NOT_QUALIFIED. Parent 0019. HTTP-001 / HTTP-029.

Use the original Angular Translate provider's messageFormatConfigurer hook.
Only the MessageFormat instance's compile method changes. Preserve original
sanitization calls, locale selection, numeric coercion and cache behavior.
Do not enable the hook unless the document has data-ghe-csp-mode="strict"
before bootstrap. The production index and server do not currently emit
this marker. This revision does not enable strict CSP, change dependencies,
or modify Nginx. Unsupported custom MessageFormat settings reject explicitly.
The inherited cache behavior (including any locale-key limitations) is not
redesigned here.

## Validation

Exact baseline WAR SHA-256 b9df71484a33f5378ca225b3c7bc04aa1b820844cd82dbdb4cfde08ed903d994.
Original configuration Git blob 3e94203613965333e359cb1f04444b387b424166.
Use the original Angular Translate MessageFormat adapter recovered from the
baseline source map (2.19.1), MessageFormat 1.0.2 and parser 1.1.0.
Reuse the 0019 corpus: 18,491 reference cases, 5,206 parameterized cases;
seven baseline rejected messages reproduced.

- Original adapter generated reference results; candidate compared initial
  and repeated cache passes, then 50,000,000 repeated calls.
- Node v22.16.0, --disallow-code-generation-from-strings, exit 0.
- Zero discrepancies in observed values/types or error class.
- Repetition loop: 53.624868742 seconds.
- Reference SHA-256: 1e3b459073faecf36a0db9c1f21bd6f24252ddc4ffe50ce0c93860fd9b73d015.
- Four bootstrap configuration modes tested with provider/DOM doubles;
  only strict registers the hook. Five unsupported option cases rejected.
- Sanitizer call order and strategy verified using a spy. Actual sanitizer,
  Angular cache and DOM were not executed in the Node campaign.
- Chromium local fixture blocked before navigation by
  net::ERR_BLOCKED_BY_ADMINISTRATOR. No browser assertion ran.
- Full webpack/Maven build, WAR integration, actual sanitization, extension
  interactions, performance in browser and production enforcement NOT_RUN.

## Reproduction

From the frontend directory with locked dependencies installed and 0019
fixtures.json available:

    node ghe-experimental/validate-adapter.cjs generate node_modules/angular-translate-interpolation-messageformat/angular-translate-interpolation-messageformat.js fixtures.json adapter-reference.json 50000000
    node --disallow-code-generation-from-strings ghe-experimental/validate-adapter.cjs verify node_modules/angular-translate-interpolation-messageformat/angular-translate-interpolation-messageformat.js fixtures.json adapter-reference.json 50000000
    node --disallow-code-generation-from-strings ghe-experimental/validate-bootstrap.cjs

Reference generation deliberately uses the original compiler offline.
The repeated corpus is finite, not 50 million distinct inputs or complete
security qualification. No production activation is authorized by this result.
