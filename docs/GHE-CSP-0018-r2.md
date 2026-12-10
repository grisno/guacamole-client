# GHE 0018-r2: CSP configuration and observation

Contract: grisno/ghe-distribution@12081f20a7f5e602be1d57fd59f11fa2d147530b,
HTTP-001. Candidate, not qualified.

This increment reads the five initial boolean properties through Apache's
existing Environment and BooleanGuacamoleProperty, freezes the configuration
at startup and attaches a script/style Report-Only policy to the existing
index.html cache revalidation filter. It does not modify frontend JavaScript.

```properties
ghe-csp-enabled: true
ghe-csp-report-only: true
ghe-csp-unsafe-eval: false
ghe-csp-unsafe-inline-scripts: false
ghe-csp-unsafe-inline-styles: true
```

All GHE CSP behavior is disabled by default. Enabling enforcement
(report-only false) is rejected explicitly until AngularJS and MessageFormat
are compatible. This is observation of script/style directives only, not a
complete CSP. No reporting endpoint is included. Existing proxy CSP is unchanged.
The policy is added, not substituted for any other CSP header.
Other contract properties are not implemented in this increment.

Required before qualification: Maven build/tests, deployed root and index.html
response checks including conditional requests, disabled-mode comparison,
browser observation with extensions and locale fallback, and startup rejection
for invalid settings. The added unit tests do not establish servlet mapping,
header preservation or production browser compatibility.
