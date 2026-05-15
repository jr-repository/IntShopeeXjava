package id.bytecorner.shopee.core;

import id.bytecorner.shopee.config.ShopeeConfig;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

public final class ShopeeSigner {
    private final ShopeeConfig config;

    public ShopeeSigner(ShopeeConfig config) {
        this.config = config;
    }

    public String sign(String path, long timestamp) {
        return hmac(config.partnerId() + path + timestamp);
    }

    public String sign(String path, long timestamp, String accessToken, long shopId) {
        return hmac(config.partnerId() + path + timestamp + accessToken + shopId);
    }

    private String hmac(String baseString) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            SecretKeySpec keySpec = new SecretKeySpec(config.partnerKey().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
            mac.init(keySpec);
            return HexFormat.of().formatHex(mac.doFinal(baseString.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException("Failed to create Shopee signature", exception);
        }
    }
}
