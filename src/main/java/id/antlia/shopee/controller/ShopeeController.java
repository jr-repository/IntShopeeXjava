package id.bytecorner.shopee.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpExchange;
import id.bytecorner.shopee.model.ShopeeToken;
import id.bytecorner.shopee.service.AuthService;
import id.bytecorner.shopee.service.LogisticsService;
import id.bytecorner.shopee.service.OrderService;
import id.bytecorner.shopee.service.ProductService;
import id.bytecorner.shopee.storage.TokenStorage;
import id.bytecorner.shopee.util.Json;

import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

public final class ShopeeController {
    private final AuthService authService;
    private final TokenStorage tokenStorage;
    private final ProductService productService;
    private final OrderService orderService;
    private final LogisticsService logisticsService;

    public ShopeeController(
        AuthService authService,
        TokenStorage tokenStorage,
        ProductService productService,
        OrderService orderService,
        LogisticsService logisticsService
    ) {
        this.authService = authService;
        this.tokenStorage = tokenStorage;
        this.productService = productService;
        this.orderService = orderService;
        this.logisticsService = logisticsService;
    }

    public void home(HttpExchange exchange) throws IOException {
        ObjectNode payload = Json.object();
        payload.put("app", "IntShopeeXjava");
        payload.put("connected", tokenStorage.read().isPresent());
        payload.put("auth_url", authService.authUrl());
        payload.put("routes", "GET /auth-url, /callback, /token, /clear-token, /products, /orders, /product/categories, /product/brands, /product/attributes, /logistics/channels");
        HttpExchangeUtil.json(exchange, payload);
    }

    public void authUrl(HttpExchange exchange) throws IOException {
        ObjectNode payload = Json.object();
        payload.put("auth_url", authService.authUrl());
        HttpExchangeUtil.json(exchange, payload);
    }

    public void callback(HttpExchange exchange) throws IOException {
        Map<String, String> query = HttpExchangeUtil.query(exchange);
        String code = query.getOrDefault("code", "");
        long shopId = Long.parseLong(query.getOrDefault("shop_id", "0"));

        if (code.isBlank() || shopId <= 0) {
            ObjectNode failed = Json.object();
            failed.put("success", false);
            failed.put("message", "Callback gagal: code atau shop_id tidak ditemukan.");
            HttpExchangeUtil.json(exchange, failed);
            return;
        }

        HttpExchangeUtil.json(exchange, authService.exchangeToken(code, shopId));
    }

    public void token(HttpExchange exchange) throws IOException {
        HttpExchangeUtil.json(exchange, tokenStorage.read().map(ShopeeToken::raw).orElse(Json.object()));
    }

    public void clearToken(HttpExchange exchange) throws IOException {
        tokenStorage.clear();
        ObjectNode payload = Json.object();
        payload.put("success", true);
        payload.put("message", "Token cleared.");
        HttpExchangeUtil.json(exchange, payload);
    }

    public void products(HttpExchange exchange) throws IOException {
        ShopeeToken token = requireToken();
        HttpExchangeUtil.json(exchange, productService.getCompleteProducts(token.accessToken(), token.shopId()));
    }

    public void createProduct(HttpExchange exchange) throws IOException {
        ShopeeToken token = requireToken();
        JsonNode body = Json.parse(HttpExchangeUtil.body(exchange));
        Map<Long, String> attributes = new LinkedHashMap<>();

        body.path("attributes").fields().forEachRemaining(entry -> attributes.put(Long.parseLong(entry.getKey()), entry.getValue().asText()));

        ProductService.ProductCreateRequest request = new ProductService.ProductCreateRequest(
            body.path("item_name").asText(),
            body.path("description").asText(),
            body.path("category_id").asLong(),
            body.path("brand_id").asLong(0),
            body.path("brand_name").asText("No Brand"),
            body.path("condition").asText("NEW"),
            body.path("item_sku").asText(""),
            body.path("price").asDouble(),
            body.path("stock").asInt(),
            body.path("weight").asDouble(),
            body.path("package_length").asInt(),
            body.path("package_width").asInt(),
            body.path("package_height").asInt(),
            longArray(body.path("logistic_ids")),
            attributes,
            Path.of(body.path("image_path").asText())
        );

        HttpExchangeUtil.json(exchange, productService.createProduct(token.accessToken(), token.shopId(), request));
    }

    public void categories(HttpExchange exchange) throws IOException {
        ShopeeToken token = requireToken();
        HttpExchangeUtil.json(exchange, productService.categories(token.accessToken(), token.shopId()));
    }

    public void brands(HttpExchange exchange) throws IOException {
        ShopeeToken token = requireToken();
        long categoryId = Long.parseLong(HttpExchangeUtil.query(exchange).getOrDefault("category_id", "0"));
        HttpExchangeUtil.json(exchange, productService.brands(token.accessToken(), token.shopId(), categoryId));
    }

    public void attributes(HttpExchange exchange) throws IOException {
        ShopeeToken token = requireToken();
        long categoryId = Long.parseLong(HttpExchangeUtil.query(exchange).getOrDefault("category_id", "0"));
        HttpExchangeUtil.json(exchange, productService.attributes(token.accessToken(), token.shopId(), categoryId));
    }

    public void logisticsChannels(HttpExchange exchange) throws IOException {
        ShopeeToken token = requireToken();
        HttpExchangeUtil.json(exchange, logisticsService.channels(token.accessToken(), token.shopId()));
    }

    public void orders(HttpExchange exchange) throws IOException {
        ShopeeToken token = requireToken();
        String status = HttpExchangeUtil.query(exchange).getOrDefault("status", "ALL");
        HttpExchangeUtil.json(exchange, orderService.listOrders(token.accessToken(), token.shopId(), status));
    }

    public void orderAction(HttpExchange exchange) throws IOException {
        ShopeeToken token = requireToken();
        Map<String, String> query = HttpExchangeUtil.query(exchange);
        HttpExchangeUtil.json(exchange, orderService.handleAction(
            token.accessToken(),
            token.shopId(),
            query.getOrDefault("action", ""),
            query.getOrDefault("order_sn", ""),
            query.getOrDefault("package_number", ""),
            query.getOrDefault("tracking_number", "")
        ));
    }

    private ShopeeToken requireToken() {
        return tokenStorage.read().orElseThrow(() -> new IllegalStateException("Belum connected. Silakan connect seller dulu."));
    }

    private long[] longArray(JsonNode node) {
        if (!node.isArray()) {
            return new long[0];
        }

        long[] values = new long[node.size()];
        for (int index = 0; index < node.size(); index++) {
            values[index] = node.get(index).asLong();
        }

        return values;
    }
}
