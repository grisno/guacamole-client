/* SPDX-License-Identifier: Apache-2.0 */
package org.apache.guacamole;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import org.apache.guacamole.environment.Environment;
import org.apache.guacamole.properties.GuacamoleProperty;

/** Standalone checks using the actual Guacamole API and property classes. */
public final class GheCspPolicyChecks {

    private static Environment environment(Map<String, String> values) {
        return (Environment) Proxy.newProxyInstance(Environment.class.getClassLoader(),
                new Class<?>[] {Environment.class}, (proxy, method, args) -> {
                    if (!method.getName().equals("getProperty") || args.length != 2)
                        throw new UnsupportedOperationException(method.getName());
                    GuacamoleProperty<?> property = (GuacamoleProperty<?>) args[0];
                    Object parsed = property.parseValue(values.get(property.getName()));
                    return parsed == null ? args[1] : parsed;
                });
    }

    private static void equal(Object expected, Object actual) {
        if (!Objects.equals(expected, actual))
            throw new AssertionError("Expected: " + expected + "; actual: " + actual);
    }

    private interface Checked { void run() throws GuacamoleException; }
    private static void reject(Checked check) throws GuacamoleException {
        try { check.run(); }
        catch (GuacamoleServerException expected) { return; }
        throw new AssertionError("Expected configuration rejection");
    }

    private static String expected(int flags, String connect) {
        return "default-src 'none'; script-src 'self'"
            + ((flags & 1) != 0 ? " 'unsafe-eval'" : "")
            + ((flags & 2) != 0 ? " 'wasm-unsafe-eval'" : "")
            + ((flags & 4) != 0 ? " 'unsafe-inline'" : "")
            + "; script-src-attr 'none'; style-src 'self'"
            + ((flags & 8) != 0 ? " 'unsafe-inline'; style-src-attr 'unsafe-inline'" : "; style-src-attr 'none'")
            + "; img-src 'self' data: blob:; font-src 'self'; media-src 'self' blob:; object-src 'none'"
            + "; worker-src 'self'; manifest-src 'self'; connect-src " + connect
            + "; base-uri 'none'; form-action 'self'; frame-src 'none'; frame-ancestors 'none'"
            + ((flags & 16) != 0 ? "; upgrade-insecure-requests" : "");
    }

    public static void regressions() throws GuacamoleException {
        Map<String, String> values = new HashMap<>();
        Environment env = environment(values);
        values.put("ghe-csp-img-src", "invalid");
        equal(null, GheCspConfiguration.load(env).getPolicy());
        values.put("ghe-csp-enabled", "invalid");
        reject(() -> GheCspConfiguration.load(env));
        values.put("ghe-csp-enabled", "true");
        reject(() -> GheCspConfiguration.load(env));
        values.put("ghe-csp-report-only", "true");
        reject(() -> GheCspConfiguration.load(env));
        values.remove("ghe-csp-img-src");
        equal(expected(24, "'self'"), GheCspConfiguration.load(env).getPolicy());
        for (String feature : new String[] {"script-nonce-enabled", "strict-dynamic", "trusted-types-enabled", "reporting-enabled"}) {
            values.put("ghe-csp-" + feature, "true");
            reject(() -> GheCspConfiguration.load(env));
            values.remove("ghe-csp-" + feature);
        }
        values.put("ghe-csp-script-src-attr", "'self'");
        reject(() -> GheCspConfiguration.load(env));
        values.remove("ghe-csp-script-src-attr");
        values.put("ghe-csp-unsafe-eval", "invalid");
        reject(() -> GheCspConfiguration.load(env));
        values.remove("ghe-csp-unsafe-eval");
        String[] directives = {"default-src", "script-src", "style-src", "img-src", "font-src", "media-src", "object-src", "worker-src", "manifest-src", "connect-src", "base-uri", "form-action", "frame-src", "frame-ancestors"};
        for (String directive : directives) {
            values.put("ghe-csp-" + directive, "invalid");
            reject(() -> GheCspConfiguration.load(env));
            values.put("ghe-csp-" + directive, "https://example.test:8443");
            if (!GheCspConfiguration.load(env).getPolicy().contains(directive + " https://example.test:8443"))
                throw new AssertionError(directive);
            values.remove("ghe-csp-" + directive);
        }
        for (String invalid : new String[] {"", " ", "'none' 'self'", "'unsafe-inline'", "*", "https:", "https://example.test/path", "https://example.test:0", "https://example.test:65536", "https://example.test:", "https://example.test?x=1", "https://example.test#x", "'self';", "'self',", "'self'\n", "'self'\t", "data:", "blob:", "wss://example.test", "https://example.test/", "https://[fe80::1%25eth0]"})
            reject(() -> GheCspPolicy.validate("script-src", invalid));
        equal("'self' https://example.test", GheCspPolicy.validate("connect-src", " 'self'  https://example.test 'self' "));
        equal("wss://[2001:db8::1]:8443", GheCspPolicy.validate("connect-src", "wss://[2001:db8::1]:8443"));
        values.put("ghe-csp-script-src", "'none'");
        values.put("ghe-csp-unsafe-eval", "true");
        reject(() -> GheCspConfiguration.load(env));
        values.remove("ghe-csp-unsafe-eval");
        values.remove("ghe-csp-script-src");
        values.put("ghe-csp-style-src", "'none'");
        reject(() -> GheCspConfiguration.load(env));
        values.remove("ghe-csp-style-src");
        reject(() -> GheCspPolicy.validate("connect-src", "x".repeat(2049)));
        String large = java.util.stream.IntStream.range(0, 60)
                .mapToObj(i -> "https://host" + i + ".example.test")
                .collect(java.util.stream.Collectors.joining(" "));
        GheCspPolicy oversized = new GheCspPolicy((name, fallback) -> large);
        reject(() -> oversized.render(false, false, false, false, false));
    }

    public static void repeat(long iterations) throws GuacamoleException {
        if (iterations <= 0) throw new IllegalArgumentException("iterations");
        String[] connects = {"'self'", "'self' wss://example.test", "https://example.test:8443", "'self' wss://[2001:db8::1]:8443"};
        GheCspPolicy[] builders = new GheCspPolicy[connects.length];
        String[] expected = new String[128];
        for (int i = 0; i < connects.length; i++) {
            final String connect = connects[i];
            builders[i] = new GheCspPolicy((name, fallback) -> name.equals("connect-src") ? connect : fallback);
            for (int flags = 0; flags < 32; flags++)
                expected[i * 32 + flags] = expected(flags, connect);
        }
        for (long i = 0; i < iterations; i++) {
            int index = (int) (i % 128);
            int f = index & 31;
            equal(expected[index], builders[index / 32].render((f & 1) != 0, (f & 2) != 0,
                    (f & 4) != 0, (f & 8) != 0, (f & 16) != 0));
        }
    }

    public static void main(String[] args) throws GuacamoleException {
        long iterations = Long.parseLong(args[0]);
        regressions();
        long start = System.nanoTime();
        repeat(iterations);
        System.out.printf(java.util.Locale.ROOT,
                "iterations=%d cases=128 mismatches=0 regressions=PASS seconds=%.3f java=%s%n",
                iterations, (System.nanoTime() - start) / 1e9, System.getProperty("java.version"));
    }
}
