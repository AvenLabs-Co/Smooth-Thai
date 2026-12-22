package com.smooththai.client;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Tiny HTTP download helper shared by the font repository and the Caxton installer. Downloads
 * are size-limited, checksum-verified, and written atomically so a failed transfer can never
 * leave a half-written font or mod jar behind.
 */
final class DownloadUtil {

    private static final int MAX_DOWNLOAD_BYTES = 8 * 1024 * 1024;

    static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(2, runnable -> {
        AtomicInteger counter = new AtomicInteger();
        Thread thread = new Thread(runnable, "SmoothThai-Downloader-" + counter.incrementAndGet());
        thread.setDaemon(true);
        return thread;
    });

    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(15))
            .build();

    private DownloadUtil() {
    }

    static byte[] fetch(String url, long expectedSize, String expectedSha256) throws IOException {
        URI uri;
        try {
            uri = URI.create(url);
        } catch (IllegalArgumentException e) {
            throw new IOException("Invalid download URL: " + url, e);
        }

        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(60))
                .header("User-Agent", "SmoothThai/1.21.1 (AvenLabs-Co)")
                .GET()
                .build();

        HttpResponse<InputStream> response;
        try {
            response = CLIENT.send(request, HttpResponse.BodyHandlers.ofInputStream());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Download interrupted: " + url, e);
        }

        if (response.statusCode() != 200) {
            try (InputStream ignored = response.body()) {
                // Drain/close the body so the connection can be reused.
            }
            throw new IOException("HTTP " + response.statusCode() + " while downloading " + url);
        }

        byte[] data;
        try (InputStream body = response.body()) {
            data = body.readNBytes(MAX_DOWNLOAD_BYTES + 1);
        }
        if (data.length > MAX_DOWNLOAD_BYTES) {
            throw new IOException("Download exceeds size limit: " + url);
        }
        if (expectedSize >= 0 && data.length != expectedSize) {
            throw new IOException("Unexpected size for " + url + ": expected " + expectedSize
                    + " bytes, got " + data.length);
        }
        if (expectedSha256 != null && !expectedSha256.isEmpty()) {
            String actual = sha256(data);
            if (!actual.equalsIgnoreCase(expectedSha256)) {
                throw new IOException("Checksum mismatch for " + url + ": expected " + expectedSha256
                        + ", got " + actual);
            }
        }
        return data;
    }

    static void writeAtomic(Path target, byte[] data) throws IOException {
        Path parent = target.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Path temp = target.resolveSibling(target.getFileName().toString() + ".tmp");
        try {
            Files.write(temp, data);
            try {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    static String sha256(byte[] data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    static String sha256(Path file) throws IOException {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
