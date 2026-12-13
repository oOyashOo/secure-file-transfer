package com.yashsomani.secure_file_transfer.storage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Pure JDK {@link HttpClient} + AWS Signature V4 S3-compatible object storage client.
 * Compatible with Cloudflare R2, AWS S3, Backblaze B2, and MinIO using streaming file I/O
 * and {@code UNSIGNED-PAYLOAD} (required for Cloudflare R2 compatibility without streaming chunk bugs).
 *
 * <p>Falls back to local disk for reads if a legacy object exists locally.</p>
 */
public class S3CompatibleObjectStorage implements EncryptedObjectStorage {

    private static final Logger logger = LoggerFactory.getLogger(S3CompatibleObjectStorage.class);
    private static final String UNSIGNED_PAYLOAD = "UNSIGNED-PAYLOAD";
    private static final DateTimeFormatter AMZ_DATE_FMT =
            DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);
    private static final DateTimeFormatter DATE_STAMP_FMT =
            DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneOffset.UTC);

    private final URI endpointUri;
    private final String bucket;
    private final String region;
    private final String accessKey;
    private final String secretKey;
    private final String keyPrefix;
    private final HttpClient httpClient;
    private final LocalFileSystemObjectStorage localFallback;

    public S3CompatibleObjectStorage(
            String endpoint,
            String bucket,
            String region,
            String accessKey,
            String secretKey,
            String keyPrefix) {
        this(endpoint, bucket, region, accessKey, secretKey, keyPrefix, new LocalFileSystemObjectStorage());
    }

    public S3CompatibleObjectStorage(
            String endpoint,
            String bucket,
            String region,
            String accessKey,
            String secretKey,
            String keyPrefix,
            LocalFileSystemObjectStorage localFallback) {

        if (isBlankOrPlaceholder(endpoint) || isBlankOrPlaceholder(bucket)
                || isBlankOrPlaceholder(accessKey) || isBlankOrPlaceholder(secretKey)) {
            throw new IllegalStateException(
                    "S3/R2 storage is enabled, but endpoint, bucket, access-key, or secret-key is missing.");
        }

        String normalizedEndpoint = endpoint.trim();
        while (normalizedEndpoint.endsWith("/")) {
            normalizedEndpoint = normalizedEndpoint.substring(0, normalizedEndpoint.length() - 1);
        }
        this.endpointUri = URI.create(normalizedEndpoint);
        this.bucket = bucket.trim();
        this.region = (region == null || region.isBlank()) ? "auto" : region.trim();
        this.accessKey = accessKey.trim();
        this.secretKey = secretKey.trim();

        String cleanedPrefix = keyPrefix == null ? "" : keyPrefix.trim();
        while (cleanedPrefix.startsWith("/")) {
            cleanedPrefix = cleanedPrefix.substring(1);
        }
        if (!cleanedPrefix.isEmpty() && !cleanedPrefix.endsWith("/")) {
            cleanedPrefix = cleanedPrefix + "/";
        }
        this.keyPrefix = cleanedPrefix;
        this.localFallback = localFallback;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    @Override
    public void putObject(String objectName, Path sourceEncryptedFile) throws IOException {
        String safeName = sanitizeObjectName(objectName);
        HttpRequest req = buildSignedRequest("PUT", safeName, HttpRequest.BodyPublishers.ofFile(sourceEncryptedFile));
        try {
            HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (res.statusCode() < 200 || res.statusCode() >= 300) {
                logger.error("S3 PUT failed for object={} status={} body={}", safeName, res.statusCode(), res.body());
                throw new IOException("Remote object upload failed with HTTP " + res.statusCode());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted during remote object upload", e);
        }
    }

    @Override
    public boolean objectExists(String objectName) throws IOException {
        String safeName = sanitizeObjectName(objectName);
        if (localFallback.objectExists(safeName)) {
            return true;
        }
        HttpRequest req = buildSignedRequest("HEAD", safeName, HttpRequest.BodyPublishers.noBody());
        try {
            HttpResponse<Void> res = httpClient.send(req, HttpResponse.BodyHandlers.discarding());
            if (res.statusCode() == 200) {
                return true;
            }
            if (res.statusCode() == 404) {
                return false;
            }
            logger.warn("Unexpected S3 HEAD status={} for object={}", res.statusCode(), safeName);
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while checking remote object existence", e);
        }
    }

    @Override
    public InputStream openObjectStream(String objectName) throws IOException {
        String safeName = sanitizeObjectName(objectName);
        if (localFallback.objectExists(safeName)) {
            return localFallback.openObjectStream(safeName);
        }
        HttpRequest req = buildSignedRequest("GET", safeName, HttpRequest.BodyPublishers.noBody());
        try {
            HttpResponse<InputStream> res = httpClient.send(req, HttpResponse.BodyHandlers.ofInputStream());
            if (res.statusCode() >= 200 && res.statusCode() < 300) {
                return res.body();
            }
            try (InputStream errStream = res.body()) {
                errStream.readAllBytes();
            } catch (IOException ignored) {
            }
            if (res.statusCode() == 404) {
                throw new IOException("Encrypted file not found!");
            }
            throw new IOException("Remote object download failed with HTTP " + res.statusCode());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted during remote object download", e);
        }
    }

    @Override
    public void deleteObject(String objectName) throws IOException {
        String safeName = sanitizeObjectName(objectName);
        localFallback.deleteObject(safeName);

        HttpRequest req = buildSignedRequest("DELETE", safeName, HttpRequest.BodyPublishers.noBody());
        try {
            HttpResponse<Void> res = httpClient.send(req, HttpResponse.BodyHandlers.discarding());
            if (res.statusCode() != 200 && res.statusCode() != 204 && res.statusCode() != 404) {
                logger.warn("Unexpected S3 DELETE status={} for object={}", res.statusCode(), safeName);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted during remote object deletion", e);
        }
    }

    @Override
    public boolean isRemote() {
        return true;
    }

    private HttpRequest buildSignedRequest(
            String method,
            String safeObjectName,
            HttpRequest.BodyPublisher bodyPublisher) throws IOException {
        try {
            Instant now = Instant.now();
            String amzDate = AMZ_DATE_FMT.format(now);
            String dateStamp = DATE_STAMP_FMT.format(now);

            String canonicalUri = buildCanonicalPath(safeObjectName);
            String targetUrl = endpointUri.toString() + canonicalUri;
            String hostHeader = resolveHostHeader();

            String canonicalHeaders = "host:" + hostHeader + "\n"
                    + "x-amz-content-sha256:" + UNSIGNED_PAYLOAD + "\n"
                    + "x-amz-date:" + amzDate + "\n";
            String signedHeaders = "host;x-amz-content-sha256;x-amz-date";

            String canonicalRequest = method + "\n"
                    + canonicalUri + "\n"
                    + "\n"
                    + canonicalHeaders + "\n"
                    + signedHeaders + "\n"
                    + UNSIGNED_PAYLOAD;

            String credentialScope = dateStamp + "/" + region + "/s3/aws4_request";
            String stringToSign = "AWS4-HMAC-SHA256\n"
                    + amzDate + "\n"
                    + credentialScope + "\n"
                    + sha256Hex(canonicalRequest);

            byte[] signingKey = getSignatureKey(secretKey, dateStamp, region, "s3");
            String signature = HexFormat.of().formatHex(hmacSha256(signingKey, stringToSign));

            String authorization = "AWS4-HMAC-SHA256 Credential=" + accessKey + "/" + credentialScope
                    + ", SignedHeaders=" + signedHeaders
                    + ", Signature=" + signature;

            return HttpRequest.newBuilder(URI.create(targetUrl))
                    .timeout(Duration.ofMinutes(5))
                    .header("x-amz-content-sha256", UNSIGNED_PAYLOAD)
                    .header("x-amz-date", amzDate)
                    .header("Authorization", authorization)
                    .method(method, bodyPublisher)
                    .build();
        } catch (Exception e) {
            throw new IOException("Failed to sign S3 request", e);
        }
    }

    private String resolveHostHeader() {
        String host = endpointUri.getHost().toLowerCase(Locale.ROOT);
        int port = endpointUri.getPort();
        if (port == -1) {
            return host;
        }
        boolean isDefault = ("https".equalsIgnoreCase(endpointUri.getScheme()) && port == 443)
                || ("http".equalsIgnoreCase(endpointUri.getScheme()) && port == 80);
        return isDefault ? host : (host + ":" + port);
    }

    private String buildCanonicalPath(String safeObjectName) {
        String basePath = endpointUri.getRawPath();
        StringBuilder sb = new StringBuilder();
        if (basePath != null && !basePath.isEmpty() && !"/".equals(basePath)) {
            sb.append(basePath.endsWith("/") ? basePath.substring(0, basePath.length() - 1) : basePath);
        }
        sb.append('/').append(encodeUriSegment(bucket));

        String fullKey = keyPrefix + safeObjectName;
        for (String segment : fullKey.split("/")) {
            if (!segment.isEmpty()) {
                sb.append('/').append(encodeUriSegment(segment));
            }
        }
        return sb.toString();
    }

    private static String encodeUriSegment(String input) {
        byte[] bytes = input.getBytes(StandardCharsets.UTF_8);
        StringBuilder out = new StringBuilder(bytes.length);
        for (byte b : bytes) {
            int c = b & 0xFF;
            if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z')
                    || (c >= '0' && c <= '9') || c == '_' || c == '-' || c == '~' || c == '.') {
                out.append((char) c);
            } else {
                out.append('%');
                out.append(Character.toUpperCase(Character.forDigit((c >> 4) & 0xF, 16)));
                out.append(Character.toUpperCase(Character.forDigit(c & 0xF, 16)));
            }
        }
        return out.toString();
    }

    private static String sanitizeObjectName(String objectName) throws IOException {
        if (objectName == null || objectName.isBlank()) {
            throw new IOException("Invalid encrypted file!");
        }
        String safeName = Paths.get(objectName).getFileName().toString();
        if (!safeName.endsWith(".enc")) {
            throw new IOException("Invalid encrypted file!");
        }
        return safeName;
    }

    private static byte[] getSignatureKey(String key, String dateStamp, String regionName, String serviceName)
            throws Exception {
        byte[] kSecret = ("AWS4" + key).getBytes(StandardCharsets.UTF_8);
        byte[] kDate = hmacSha256(kSecret, dateStamp);
        byte[] kRegion = hmacSha256(kDate, regionName);
        byte[] kService = hmacSha256(kRegion, serviceName);
        return hmacSha256(kService, "aws4_request");
    }

    private static byte[] hmacSha256(byte[] key, String data) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
    }

    private static String sha256Hex(String value) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
    }

    private static boolean isBlankOrPlaceholder(String value) {
        return value == null || value.isBlank() || value.trim().startsWith("CHANGE_ME");
    }
}
