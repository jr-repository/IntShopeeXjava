package id.bytecorner.shopee.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import id.bytecorner.shopee.http.ShopeeHttpClient;
import id.bytecorner.shopee.http.ShopeeResponse;
import id.bytecorner.shopee.util.Json;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

public final class OrderService {
    private static final String[] ALLOWED_STATUSES = {
        "ALL",
        "UNPAID",
        "READY_TO_SHIP",
        "PROCESSED",
        "SHIPPED",
        "COMPLETED",
        "IN_CANCEL",
        "CANCELLED",
        "INVOICE_PENDING"
    };

    private final ShopeeHttpClient client;
    private final LogisticsService logisticsService;

    public OrderService(ShopeeHttpClient client, LogisticsService logisticsService) {
        this.client = client;
        this.logisticsService = logisticsService;
    }

    public ObjectNode listOrders(String accessToken, long shopId, String status) {
        String selectedStatus = allowed(status) ? status : "ALL";
        long timeTo = System.currentTimeMillis() / 1000;
        long timeFrom = timeTo - (15L * 24 * 60 * 60);

        Map<String, Object> params = new LinkedHashMap<>();
        params.put("time_range_field", "create_time");
        params.put("time_from", timeFrom);
        params.put("time_to", timeTo);
        params.put("page_size", 50);
        params.put("response_optional_fields", "order_status");

        if (!"ALL".equals(selectedStatus)) {
            params.put("order_status", selectedStatus);
        }

        ShopeeResponse orderList = client.getWithToken("/api/v2/order/get_order_list", accessToken, shopId, params);
        String orderSnList = orderSnList(orderList.json().path("response").path("order_list"));
        ShopeeResponse orderDetail = null;

        if (!orderSnList.isBlank()) {
            orderDetail = client.getWithToken("/api/v2/order/get_order_detail", accessToken, shopId, Map.of(
                "order_sn_list", orderSnList,
                "response_optional_fields", optionalFields()
            ));
        }

        ObjectNode result = Json.object();
        result.put("selected_status", selectedStatus);
        result.put("time_from", timeFrom);
        result.put("time_to", timeTo);
        result.set("order_list_response", Json.mapper().valueToTree(orderList));
        result.set("order_detail_response", Json.mapper().valueToTree(orderDetail));
        result.set("orders", orderDetail == null ? Json.mapper().createArrayNode() : orderDetail.json().path("response").path("order_list"));
        return result;
    }

    public JsonNode handleAction(String accessToken, long shopId, String action, String orderSn, String packageNumber, String trackingNumber) {
        if (orderSn == null || orderSn.isBlank()) {
            ObjectNode failed = Json.object();
            failed.put("success", false);
            failed.put("message", "order_sn kosong.");
            return failed;
        }

        return switch (action) {
            case "get_shipping_parameter" -> wrap("Shipping Parameter", logisticsService.shippingParameter(accessToken, shopId, orderSn, packageNumber));
            case "ship_auto" -> logisticsService.shipAuto(accessToken, shopId, orderSn, packageNumber, trackingNumber);
            case "get_tracking_number" -> trackingNumberResult(accessToken, shopId, orderSn, packageNumber);
            case "get_tracking_info" -> wrap("Tracking Info / Delivery Status", logisticsService.trackingInfo(accessToken, shopId, orderSn, packageNumber));
            default -> {
                ObjectNode failed = Json.object();
                failed.put("success", false);
                failed.put("message", "Action tidak dikenali.");
                yield failed;
            }
        };
    }

    public String apiPackageNumber(JsonNode order) {
        if (order.path("split_up").asBoolean(false)) {
            return order.path("package_list").path(0).path("package_number").asText("");
        }

        return "";
    }

    private ObjectNode trackingNumberResult(String accessToken, long shopId, String orderSn, String packageNumber) {
        ShopeeResponse response = logisticsService.trackingNumber(accessToken, shopId, orderSn, packageNumber);
        ObjectNode result = wrap("Tracking Number / AWB / Resi", response);
        result.put("tracking_number", response.json().path("response").path("tracking_number").asText("Belum muncul. Shopee/logistik masih memproses."));
        return result;
    }

    private ObjectNode wrap(String title, ShopeeResponse response) {
        ObjectNode result = Json.object();
        result.put("title", title);
        result.set("response", Json.mapper().valueToTree(response));
        return result;
    }

    private boolean allowed(String status) {
        return Arrays.asList(ALLOWED_STATUSES).contains(status);
    }

    private String orderSnList(JsonNode orders) {
        if (!orders.isArray()) {
            return "";
        }

        return ((ArrayNode) orders)
            .findValues("order_sn")
            .stream()
            .map(JsonNode::asText)
            .collect(Collectors.joining(","));
    }

    private String optionalFields() {
        return String.join(",", new String[]{
            "buyer_user_id",
            "buyer_username",
            "estimated_shipping_fee",
            "recipient_address",
            "actual_shipping_fee",
            "goods_to_declare",
            "note",
            "note_update_time",
            "item_list",
            "pay_time",
            "dropshipper",
            "dropshipper_phone",
            "split_up",
            "buyer_cancel_reason",
            "cancel_by",
            "cancel_reason",
            "actual_shipping_fee_confirmed",
            "buyer_cpf_id",
            "fulfillment_flag",
            "pickup_done_time",
            "package_list",
            "shipping_carrier",
            "payment_method",
            "total_amount",
            "invoice_data",
            "checkout_shipping_carrier",
            "reverse_shipping_fee",
            "order_chargeable_weight_gram"
        });
    }
}
