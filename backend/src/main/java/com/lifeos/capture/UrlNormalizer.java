package com.lifeos.capture;

import com.lifeos.shared.web.ApiException;
import java.net.URI;
import java.util.Locale;
import org.springframework.http.HttpStatus;

/**
 * Validates and normalizes HTTP(S) URLs for safe storage and duplicate detection.
 */
public final class UrlNormalizer {

    private UrlNormalizer() {
    }

    public static NormalizedUrl validateAndNormalize(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            return null;
        }
        String trimmed = rawUrl.trim();
        URI uri;
        try {
            uri = URI.create(trimmed);
        } catch (IllegalArgumentException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Enter a valid http:// or https:// URL.");
        }

        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!scheme.equals("http") && !scheme.equals("https")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only http:// and https:// URLs are allowed.");
        }
        if (uri.getHost() == null || uri.getHost().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "URL must include a valid host.");
        }

        String host = uri.getHost().toLowerCase(Locale.ROOT);
        int port = uri.getPort();
        boolean isDefaultPort = (scheme.equals("http") && port == 80) || (scheme.equals("https") && port == 443);
        String portSegment = (port == -1 || isDefaultPort) ? "" : ":" + port;

        String path = uri.getRawPath();
        if (path == null || path.isEmpty()) {
            path = "";
        } else if (path.length() > 1 && path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }

        String query = uri.getRawQuery() != null ? "?" + uri.getRawQuery() : "";
        String normalized = scheme + "://" + host + portSegment + path + query;
        return new NormalizedUrl(trimmed, normalized);
    }

    public record NormalizedUrl(String original, String normalized) {
    }
}
