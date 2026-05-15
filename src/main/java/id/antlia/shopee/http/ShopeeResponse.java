package id.bytecorner.shopee.http;

import com.fasterxml.jackson.databind.JsonNode;

public final class ShopeeResponse {
    private final String url;
    private final int httpCode;
    private final String raw;
    private final JsonNode json;

    public ShopeeResponse(String url, int httpCode, String raw, JsonNode json) {
        this.url = url;
        this.httpCode = httpCode;
        this.raw = raw;
        this.json = json;
    }

    public String url() {
        return url;
    }

    public String getUrl() {
        return url;
    }

    public int httpCode() {
        return httpCode;
    }

    public int getHttpCode() {
        return httpCode;
    }

    public String raw() {
        return raw;
    }

    public String getRaw() {
        return raw;
    }

    public JsonNode json() {
        return json;
    }

    public JsonNode getJson() {
        return json;
    }
}
