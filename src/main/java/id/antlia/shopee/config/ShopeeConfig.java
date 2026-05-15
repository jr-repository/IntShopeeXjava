package id.bytecorner.shopee.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.Properties;

public final class ShopeeConfig {
    private final String host;
    private final long partnerId;
    private final String partnerKey;
    private final String redirectUrl;
    private final Path tokenFile;
    private final int serverPort;

    private ShopeeConfig(String host, long partnerId, String partnerKey, String redirectUrl, Path tokenFile, int serverPort) {
        this.host = host;
        this.partnerId = partnerId;
        this.partnerKey = partnerKey;
        this.redirectUrl = redirectUrl;
        this.tokenFile = tokenFile;
        this.serverPort = serverPort;
    }

    public static ShopeeConfig load() {
        Properties properties = new Properties();

        try (InputStream input = ShopeeConfig.class.getClassLoader().getResourceAsStream("application.properties")) {
            if (input != null) {
                properties.load(input);
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to load application.properties", exception);
        }

        String host = value(properties, "shopee.host", "SHOPEE_HOST", "https://openplatform.sandbox.test-stable.shopee.sg");
        long partnerId = Long.parseLong(value(properties, "shopee.partner-id", "SHOPEE_PARTNER_ID", "0"));
        String partnerKey = value(properties, "shopee.partner-key", "SHOPEE_PARTNER_KEY", "YOUR_PARTNER_KEY_HERE");
        String redirectUrl = value(properties, "shopee.redirect-url", "SHOPEE_REDIRECT_URL", "https://YOUR_DOMAIN_HERE/shopee/callback");
        Path tokenFile = Path.of(value(properties, "shopee.token-file", "SHOPEE_TOKEN_FILE", "shopee_tokens.json"));
        int serverPort = Integer.parseInt(value(properties, "server.port", "SERVER_PORT", "8080"));

        return new ShopeeConfig(host, partnerId, partnerKey, redirectUrl, tokenFile, serverPort);
    }

    private static String value(Properties properties, String propertyKey, String envKey, String defaultValue) {
        String envValue = System.getenv(envKey);
        if (envValue != null && !envValue.isBlank()) {
            return envValue;
        }

        return properties.getProperty(propertyKey, defaultValue);
    }

    public String host() {
        return host;
    }

    public long partnerId() {
        return partnerId;
    }

    public String partnerKey() {
        return partnerKey;
    }

    public String redirectUrl() {
        return redirectUrl;
    }

    public Path tokenFile() {
        return tokenFile;
    }

    public int serverPort() {
        return serverPort;
    }
}
