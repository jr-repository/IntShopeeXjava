package id.bytecorner.shopee.service;

import com.fasterxml.jackson.databind.node.ObjectNode;
import id.bytecorner.shopee.config.ShopeeConfig;
import id.bytecorner.shopee.core.ShopeeSigner;
import id.bytecorner.shopee.http.ShopeeHttpClient;
import id.bytecorner.shopee.http.ShopeeResponse;
import id.bytecorner.shopee.storage.TokenStorage;
import id.bytecorner.shopee.util.Json;

import java.util.LinkedHashMap;
import java.util.Map;

public final class AuthService {
    private final ShopeeConfig config;
    private final ShopeeSigner signer;
    private final ShopeeHttpClient client;
    private final TokenStorage tokenStorage;

    public AuthService(ShopeeConfig config, ShopeeSigner signer, ShopeeHttpClient client, TokenStorage tokenStorage) {
        this.config = config;
        this.signer = signer;
        this.client = client;
        this.tokenStorage = tokenStorage;
    }

    public String authUrl() {
        return client.authUrl();
    }

    public ShopeeResponse exchangeToken(String code, long shopId) {
        String path = "/api/v2/auth/token/get";
        long timestamp = System.currentTimeMillis() / 1000;
        Map<String, Object> query = new LinkedHashMap<>();
        query.put("partner_id", config.partnerId());
        query.put("timestamp", timestamp);
        query.put("sign", signer.sign(path, timestamp));

        ObjectNode body = Json.object();
        body.put("code", code);
        body.put("shop_id", shopId);
        body.put("partner_id", config.partnerId());

        ShopeeResponse response = client.request("POST", path, query, Json.stringify(body));

        if (!response.json().path("access_token").asText("").isBlank()) {
            tokenStorage.save(response.json(), shopId);
        }

        return response;
    }
}
