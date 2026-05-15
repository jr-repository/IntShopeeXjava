package id.bytecorner.shopee.storage;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import id.bytecorner.shopee.config.ShopeeConfig;
import id.bytecorner.shopee.model.ShopeeToken;
import id.bytecorner.shopee.util.Json;

import java.io.IOException;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

public final class TokenStorage {
    private final ShopeeConfig config;

    public TokenStorage(ShopeeConfig config) {
        this.config = config;
    }

    public Optional<ShopeeToken> read() {
        if (!Files.exists(config.tokenFile())) {
            return Optional.empty();
        }

        try {
            JsonNode node = Json.mapper().readTree(config.tokenFile().toFile());
            ShopeeToken token = new ShopeeToken(node);
            return token.isConnected() ? Optional.of(token) : Optional.empty();
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to read token file", exception);
        }
    }

    public void save(JsonNode tokenResponse, long shopId) {
        try {
            ObjectNode token = tokenResponse.deepCopy();
            token.put("connected_at", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
            token.put("shop_id", shopId);
            Json.mapper().writeValue(config.tokenFile().toFile(), token);
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to save token file", exception);
        }
    }

    public void clear() {
        try {
            Files.deleteIfExists(config.tokenFile());
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to clear token file", exception);
        }
    }
}
