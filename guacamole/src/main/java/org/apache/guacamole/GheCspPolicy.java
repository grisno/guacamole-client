/* SPDX-License-Identifier: Apache-2.0 */
package org.apache.guacamole;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.LinkedHashSet;
import java.util.Set;

/** Validated source lists and deterministic CSP serialization. */
final class GheCspPolicy {

    private static final String[] NAMES = {
        "default-src", "script-src", "style-src", "img-src", "font-src",
        "media-src", "object-src", "worker-src", "manifest-src", "connect-src",
        "base-uri", "form-action", "frame-src", "frame-ancestors"
    };
    private static final String[] DEFAULTS = {
        "'none'", "'self'", "'self'", "'self' data: blob:", "'self'",
        "'self' blob:", "'none'", "'self'", "'self'", "'self'",
        "'none'", "'self'", "'none'", "'none'"
    };

    private final String[] sources = new String[NAMES.length];

    interface SourceReader {
        String read(String name, String fallback) throws GuacamoleException;
    }

    GheCspPolicy(SourceReader reader) throws GuacamoleException {
        for (int i = 0; i < NAMES.length; i++)
            sources[i] = validate(NAMES[i], reader.read(NAMES[i], DEFAULTS[i]));
    }

    private static GuacamoleServerException invalid(String directive) {
        return new GuacamoleServerException("Invalid GHE CSP source list: " + directive);
    }

    static String validate(String directive, String value) throws GuacamoleException {
        if (value == null || value.length() > 2048 || value.isEmpty())
            throw invalid(directive);
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (ch < 32 || ch > 126 || ch == ';' || ch == ',')
                throw invalid(directive);
        }
        Set<String> tokens = new LinkedHashSet<>();
        for (String token : value.trim().split(" +")) {
            boolean resource = directive.equals("img-src") || directive.equals("media-src")
                    || directive.equals("font-src") || directive.equals("worker-src");
            if (!token.equals("'self'") && !token.equals("'none'")
                    && !(resource && token.equals("blob:"))
                    && !((directive.equals("img-src") || directive.equals("font-src")) && token.equals("data:"))
                    && !origin(directive, token))
                throw invalid(directive);
            tokens.add(token);
        }
        if (tokens.contains("'none'") && tokens.size() != 1)
            throw invalid(directive);
        return String.join(" ", tokens);
    }

    private static boolean origin(String directive, String token) {
        try {
            URI uri = new URI(token);
            String scheme = uri.getScheme();
            String host = uri.getHost();
            int port = uri.getPort();
            if (scheme == null || host == null || host.contains("%")
                    || uri.getRawUserInfo() != null || uri.getRawQuery() != null
                    || uri.getRawFragment() != null || !"".equals(uri.getRawPath())
                    || port == 0 || port > 65535)
                return false;
            if (!scheme.equals("https") && !scheme.equals("http")
                    && !(directive.equals("connect-src") && (scheme.equals("wss") || scheme.equals("ws"))))
                return false;
            return uri.getRawAuthority().equals(host + (port == -1 ? "" : ":" + port));
        }
        catch (URISyntaxException e) {
            return false;
        }
    }

    String render(boolean eval, boolean wasm, boolean inlineScript,
            boolean inlineStyle, boolean upgrade) throws GuacamoleException {
        if ((sources[1].equals("'none'") && (eval || wasm || inlineScript))
                || (sources[2].equals("'none'") && inlineStyle))
            throw new GuacamoleServerException("Conflicting GHE CSP source list and execution flags.");
        StringBuilder out = new StringBuilder(512);
        for (int i = 0; i < NAMES.length; i++) {
            if (i != 0) out.append("; ");
            out.append(NAMES[i]).append(' ').append(sources[i]);
            if (i == 1) {
                if (eval) out.append(" 'unsafe-eval'");
                if (wasm) out.append(" 'wasm-unsafe-eval'");
                if (inlineScript) out.append(" 'unsafe-inline'");
                out.append("; script-src-attr 'none'");
            }
            if (i == 2) {
                if (inlineStyle) out.append(" 'unsafe-inline'");
                out.append("; style-src-attr ").append(inlineStyle ? "'unsafe-inline'" : "'none'");
            }
        }
        if (upgrade) out.append("; upgrade-insecure-requests");
        if (out.length() > 8192)
            throw new GuacamoleServerException("GHE CSP exceeds the 8192-character limit.");
        return out.toString();
    }
}
