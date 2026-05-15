package id.bytecorner.shopee.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import id.bytecorner.shopee.http.ShopeeHttpClient;
import id.bytecorner.shopee.http.ShopeeResponse;
import id.bytecorner.shopee.util.Json;

import java.util.LinkedHashMap;
import java.util.Map;

public final class LogisticsService {
    private final ShopeeHttpClient client;

    public LogisticsService(ShopeeHttpClient client) {
        this.client = client;
    }

    public ShopeeResponse channels(String accessToken, long shopId) {
        return client.getWithToken("/api/v2/logistics/get_channel_list", accessToken, shopId, Map.of());
    }

    public ShopeeResponse shippingParameter(String accessToken, long shopId, String orderSn, String packageNumber) {
        return client.getWithToken("/api/v2/logistics/get_shipping_parameter", accessToken, shopId, orderParams(orderSn, packageNumber));
    }

    public ShopeeResponse trackingNumber(String accessToken, long shopId, String orderSn, String packageNumber) {
        return client.getWithToken("/api/v2/logistics/get_tracking_number", accessToken, shopId, orderParams(orderSn, packageNumber));
    }

    public ShopeeResponse trackingInfo(String accessToken, long shopId, String orderSn, String packageNumber) {
        return client.getWithToken("/api/v2/logistics/get_tracking_info", accessToken, shopId, orderParams(orderSn, packageNumber));
    }

    public ObjectNode shipAuto(String accessToken, long shopId, String orderSn, String packageNumber, String manualTrackingNumber) {
        ShopeeResponse shippingParam = shippingParameter(accessToken, shopId, orderSn, packageNumber);
        ObjectNode shipBody = Json.object();
        shipBody.put("order_sn", orderSn);

        if (packageNumber != null && !packageNumber.isBlank()) {
            shipBody.put("package_number", packageNumber);
        }

        JsonNode pickupPayload = choosePickupPayload(shippingParam.json());
        JsonNode dropoffPayload = chooseDropoffPayload(shippingParam.json());

        if (pickupPayload != null) {
            shipBody.set("pickup", pickupPayload);
        } else if (dropoffPayload != null) {
            shipBody.set("dropoff", dropoffPayload);
        } else if (manualTrackingNumber != null && !manualTrackingNumber.isBlank()) {
            ObjectNode nonIntegrated = Json.object();
            nonIntegrated.put("tracking_number", manualTrackingNumber);
            shipBody.set("non_integrated", nonIntegrated);
        } else {
            shipBody.set("dropoff", Json.object());
        }

        ShopeeResponse shipResponse = client.postJsonWithToken("/api/v2/logistics/ship_order", accessToken, shopId, shipBody);
        ShopeeResponse trackingNumber = trackingNumber(accessToken, shopId, orderSn, packageNumber);
        ShopeeResponse trackingInfo = trackingInfo(accessToken, shopId, orderSn, packageNumber);

        ObjectNode result = Json.object();
        result.put("title", "Ship Order / Arrange Shipment");
        result.set("request_body", shipBody);
        result.set("shipping_parameter", Json.mapper().valueToTree(shippingParam));
        result.set("ship_response", Json.mapper().valueToTree(shipResponse));
        result.put("tracking_number", trackingNumber.json().path("response").path("tracking_number").asText("Belum muncul. Shopee/logistik mungkin masih memproses."));
        result.set("tracking_number_response", Json.mapper().valueToTree(trackingNumber));
        result.set("tracking_info_response", Json.mapper().valueToTree(trackingInfo));
        result.set("response", Json.mapper().valueToTree(shipResponse));
        return result;
    }

    private Map<String, Object> orderParams(String orderSn, String packageNumber) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("order_sn", orderSn);

        if (packageNumber != null && !packageNumber.isBlank() && !"-".equals(packageNumber)) {
            params.put("package_number", packageNumber);
        }

        return params;
    }

    private JsonNode choosePickupPayload(JsonNode shippingParam) {
        JsonNode addresses = shippingParam.path("response").path("pickup").path("address_list");

        if (!addresses.isArray()) {
            return null;
        }

        for (JsonNode address : addresses) {
            long addressId = address.path("address_id").asLong(0);
            JsonNode timeSlots = address.path("time_slot_list");

            if (!timeSlots.isArray()) {
                continue;
            }

            for (JsonNode slot : timeSlots) {
                long pickupTimeId = slot.path("pickup_time_id").asLong(0);

                if (addressId > 0 && pickupTimeId > 0) {
                    ObjectNode pickup = Json.object();
                    pickup.put("address_id", addressId);
                    pickup.put("pickup_time_id", pickupTimeId);
                    return pickup;
                }
            }
        }

        return null;
    }

    private JsonNode chooseDropoffPayload(JsonNode shippingParam) {
        JsonNode dropoff = shippingParam.path("response").path("dropoff");

        if (dropoff.isMissingNode() || dropoff.isNull()) {
            return null;
        }

        JsonNode branches = dropoff.path("branch_list");
        if (branches.isArray() && branches.size() > 0 && branches.get(0).path("branch_id").asLong(0) > 0) {
            ObjectNode branch = Json.object();
            branch.put("branch_id", branches.get(0).path("branch_id").asLong());
            return branch;
        }

        return Json.object();
    }
}
