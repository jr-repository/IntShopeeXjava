package id.bytecorner.shopee.app;

import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import id.bytecorner.shopee.config.ShopeeConfig;
import id.bytecorner.shopee.controller.HttpExchangeUtil;
import id.bytecorner.shopee.controller.ShopeeController;
import id.bytecorner.shopee.core.ShopeeSigner;
import id.bytecorner.shopee.http.ShopeeHttpClient;
import id.bytecorner.shopee.service.AuthService;
import id.bytecorner.shopee.service.LogisticsService;
import id.bytecorner.shopee.service.OrderService;
import id.bytecorner.shopee.service.ProductService;
import id.bytecorner.shopee.storage.TokenStorage;
import id.bytecorner.shopee.util.Json;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;

public final class ShopeeApplication {
    private ShopeeApplication() {
    }

    public static void main(String[] args) throws IOException {
        ShopeeConfig config = ShopeeConfig.load();
        ShopeeSigner signer = new ShopeeSigner(config);
        ShopeeHttpClient client = new ShopeeHttpClient(config, signer);
        TokenStorage tokenStorage = new TokenStorage(config);
        AuthService authService = new AuthService(config, signer, client, tokenStorage);
        ProductService productService = new ProductService(client);
        LogisticsService logisticsService = new LogisticsService(client);
        OrderService orderService = new OrderService(client, logisticsService);
        ShopeeController controller = new ShopeeController(authService, tokenStorage, productService, orderService, logisticsService);

        HttpServer server = HttpServer.create(new InetSocketAddress(config.serverPort()), 0);
        server.createContext("/", safe(controller::home));
        server.createContext("/auth-url", safe(controller::authUrl));
        server.createContext("/callback", safe(controller::callback));
        server.createContext("/token", safe(controller::token));
        server.createContext("/clear-token", safe(controller::clearToken));
        server.createContext("/products", safe(controller::products));
        server.createContext("/products/create", safe(controller::createProduct));
        server.createContext("/product/categories", safe(controller::categories));
        server.createContext("/product/brands", safe(controller::brands));
        server.createContext("/product/attributes", safe(controller::attributes));
        server.createContext("/logistics/channels", safe(controller::logisticsChannels));
        server.createContext("/orders", safe(controller::orders));
        server.createContext("/order/action", safe(controller::orderAction));
        server.setExecutor(Executors.newFixedThreadPool(8));
        server.start();

        System.out.println("IntShopeeXjava running at http://localhost:" + config.serverPort());
    }

    private static HttpHandler safe(ThrowingHandler handler) {
        return exchange -> {
            try {
                handler.handle(exchange);
            } catch (Exception exception) {
                var payload = Json.object();
                payload.put("success", false);
                payload.put("message", exception.getMessage());
                HttpExchangeUtil.json(exchange, payload);
            }
        };
    }

    @FunctionalInterface
    private interface ThrowingHandler {
        void handle(com.sun.net.httpserver.HttpExchange exchange) throws Exception;
    }
}
