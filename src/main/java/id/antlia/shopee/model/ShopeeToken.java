package id.bytecorner.shopee.model;

import com.fasterxml.jackson.databind.JsonNode;

public final class ShopeeToken {
    private final JsonNode raw;

    public ShopeeToken(JsonNode raw) {
        this.raw = raw;
    }

    public String accessToken() {
        return raw.path("access_token").asText("");
    }

    public long shopId() {
        return raw.path("shop_id").asLong(0);
    }

    public boolean isConnected() {
        return !accessToken().isBlank() && shopId() > 0;
    }

    public JsonNode raw() {
        return raw;
    }
}
