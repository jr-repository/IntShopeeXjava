package id.bytecorner.shopee.http;

import id.bytecorner.shopee.config.ShopeeConfig;
import id.bytecorner.shopee.core.ShopeeSigner;
import id.bytecorner.shopee.util.Json;
import id.bytecorner.shopee.util.QueryString;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public final class ShopeeHttpClient {
    private final ShopeeConfig config;
    private final ShopeeSigner signer;
    private final HttpClient httpClient;

    public ShopeeHttpClient(ShopeeConfig config, ShopeeSigner signer) {
        this.config = config;
        this.signer = signer;
        this.httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(30))
            .build();
    }

    public String authUrl() {
        String path = "/api/v2/shop/auth_partner";
        long timestamp = System.currentTimeMillis() / 1000;
        Map<String, Object> query = new LinkedHashMap<>();
        query.put("partner_id", config.partnerId());
        query.put("timestamp", timestamp);
        query.put("sign", signer.sign(path, timestamp));
        query.put("redirect", config.redirectUrl());

        return config.host() + path + "?" + QueryString.build(query);
    }

    public Map<String, Object> signedQuery(String path, String accessToken, long shopId, Map<String, ?> extraParams) {
        long timestamp = System.currentTimeMillis() / 1000;
        Map<String, Object> query = new LinkedHashMap<>();
        query.put("partner_id", config.partnerId());
        query.put("timestamp", timestamp);
        query.put("access_token", accessToken);
        query.put("shop_id", shopId);
        query.put("sign", signer.sign(path, timestamp, accessToken, shopId));
        query.putAll(extraParams);
        return query;
    }

    public ShopeeResponse getWithToken(String path, String accessToken, long shopId, Map<String, ?> extraParams) {
        return request("GET", path, signedQuery(path, accessToken, shopId, extraParams), null);
    }

    public ShopeeResponse postJsonWithToken(String path, String accessToken, long shopId, Object body) {
        return request("POST", path, signedQuery(path, accessToken, shopId, Map.of()), Json.stringify(body));
    }

    public ShopeeResponse request(String method, String path, Map<String, ?> query, String jsonBody) {
        try {
            String url = config.host() + path + (query.isEmpty() ? "" : "?" + QueryString.build(query));
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(60))
                .header("Content-Type", "application/json");

            if ("POST".equalsIgnoreCase(method)) {
                builder.POST(HttpRequest.BodyPublishers.ofString(jsonBody == null ? "{}" : jsonBody));
            } else {
                builder.GET();
            }

            HttpResponse<String> response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            return new ShopeeResponse(url, response.statusCode(), response.body(), Json.parse(response.body()));
        } catch (IOException exception) {
            throw new IllegalStateException("Shopee HTTP request failed", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Shopee HTTP request interrupted", exception);
        }
    }

    public ShopeeResponse uploadImage(String accessToken, long shopId, Path imagePath) {
        try {
            String path = "/api/v2/media_space/upload_image";
            String url = config.host() + path + "?" + QueryString.build(signedQuery(path, accessToken, shopId, Map.of()));
            String boundary = "----bytecornerShopee" + UUID.randomUUID();
            String fileName = imagePath.getFileName().toString();
            String mime = Files.probeContentType(imagePath);

            if (mime == null || mime.isBlank()) {
                mime = "application/octet-stream";
            }

            byte[] body = multipartImageBody(boundary, fileName, mime, Files.readAllBytes(imagePath));
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(60))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            return new ShopeeResponse(url, response.statusCode(), response.body(), Json.parse(response.body()));
        } catch (IOException exception) {
            throw new IllegalStateException("Shopee image upload failed", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Shopee image upload interrupted", exception);
        }
    }

    private byte[] multipartImageBody(String boundary, String fileName, String mime, byte[] fileBytes) {
        String prefix = "--" + boundary + "\r\n"
            + "Content-Disposition: form-data; name=\"image\"; filename=\"" + fileName + "\"\r\n"
            + "Content-Type: " + mime + "\r\n\r\n";
        String suffix = "\r\n--" + boundary + "--\r\n";

        byte[] prefixBytes = prefix.getBytes(StandardCharsets.UTF_8);
        byte[] suffixBytes = suffix.getBytes(StandardCharsets.UTF_8);
        byte[] body = new byte[prefixBytes.length + fileBytes.length + suffixBytes.length];

        System.arraycopy(prefixBytes, 0, body, 0, prefixBytes.length);
        System.arraycopy(fileBytes, 0, body, prefixBytes.length, fileBytes.length);
        System.arraycopy(suffixBytes, 0, body, prefixBytes.length + fileBytes.length, suffixBytes.length);

        return body;
    }
}
