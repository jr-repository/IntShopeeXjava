package id.bytecorner.shopee.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import id.bytecorner.shopee.http.ShopeeHttpClient;
import id.bytecorner.shopee.http.ShopeeResponse;
import id.bytecorner.shopee.util.Json;

import java.nio.file.Path;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

public final class ProductService {
    private final ShopeeHttpClient client;

    public ProductService(ShopeeHttpClient client) {
        this.client = client;
    }

    public ShopeeResponse getItemList(String accessToken, long shopId) {
        return client.getWithToken("/api/v2/product/get_item_list", accessToken, shopId, Map.of(
            "offset", 0,
            "page_size", 50,
            "item_status", "NORMAL"
        ));
    }

    public ShopeeResponse getItemBaseInfo(String accessToken, long shopId, String itemIdList) {
        return client.getWithToken("/api/v2/product/get_item_base_info", accessToken, shopId, Map.of(
            "item_id_list", itemIdList,
            "need_tax_info", "true",
            "need_complaint_policy", "true"
        ));
    }

    public ObjectNode getCompleteProducts(String accessToken, long shopId) {
        ShopeeResponse itemList = getItemList(accessToken, shopId);
        ArrayNode ids = Json.mapper().createArrayNode();
        JsonNode items = itemList.json().path("response").path("item");

        if (items.isArray()) {
            for (JsonNode item : items) {
                ids.add(item.path("item_id").asText());
            }
        }

        ShopeeResponse detail = null;
        if (!ids.isEmpty()) {
            detail = getItemBaseInfo(accessToken, shopId, join(ids));
        }

        ObjectNode result = Json.object();
        result.set("item_list_response", Json.mapper().valueToTree(itemList));
        result.set("detail_response", Json.mapper().valueToTree(detail));
        result.set("items", detail == null ? Json.mapper().createArrayNode() : detail.json().path("response").path("item_list"));
        return result;
    }

    public ShopeeResponse uploadImage(String accessToken, long shopId, Path imagePath) {
        return client.uploadImage(accessToken, shopId, imagePath);
    }

    public ShopeeResponse createProduct(String accessToken, long shopId, ProductCreateRequest request) {
        ShopeeResponse imageResponse = uploadImage(accessToken, shopId, request.imagePath());
        String imageId = imageResponse.json().path("response").path("image_info").path("image_id").asText("");

        if (imageId.isBlank()) {
            ObjectNode failed = Json.object();
            failed.put("error", "upload_image_failed");
            failed.put("message", "Upload image gagal.");
            failed.set("upload_response", Json.mapper().valueToTree(imageResponse));
            return new ShopeeResponse(imageResponse.url(), imageResponse.httpCode(), Json.stringify(failed), failed);
        }

        ObjectNode body = request.toShopeeBody(imageId);
        return client.postJsonWithToken("/api/v2/product/add_item", accessToken, shopId, body);
    }

    public ShopeeResponse categories(String accessToken, long shopId) {
        return client.getWithToken("/api/v2/product/get_category", accessToken, shopId, Map.of("language", "id"));
    }

    public ShopeeResponse brands(String accessToken, long shopId, long categoryId) {
        return client.getWithToken("/api/v2/product/get_brand_list", accessToken, shopId, Map.of(
            "category_id", categoryId,
            "status", 1,
            "offset", 0,
            "page_size", 100
        ));
    }

    public ShopeeResponse attributes(String accessToken, long shopId, long categoryId) {
        return client.getWithToken("/api/v2/product/get_attribute_tree", accessToken, shopId, Map.of(
            "category_id", categoryId,
            "language", "id"
        ));
    }

    private String join(ArrayNode ids) {
        StringBuilder builder = new StringBuilder();
        Iterator<JsonNode> iterator = ids.iterator();

        while (iterator.hasNext()) {
            if (!builder.isEmpty()) {
                builder.append(',');
            }
            builder.append(iterator.next().asText());
        }

        return builder.toString();
    }

    public record ProductCreateRequest(
        String itemName,
        String description,
        long categoryId,
        long brandId,
        String brandName,
        String condition,
        String itemSku,
        double price,
        int stock,
        double weight,
        int packageLength,
        int packageWidth,
        int packageHeight,
        long[] logisticIds,
        Map<Long, String> attributes,
        Path imagePath
    ) {
        public ObjectNode toShopeeBody(String imageId) {
            ObjectNode body = Json.object();
            body.put("item_name", itemName);
            body.put("description", description);
            body.put("description_type", "normal");
            body.put("category_id", categoryId);

            ObjectNode brand = Json.object();
            brand.put("brand_id", brandId);
            brand.put("original_brand_name", brandName == null || brandName.isBlank() ? "No Brand" : brandName);
            body.set("brand", brand);

            body.put("item_sku", itemSku);
            body.put("condition", condition == null || condition.isBlank() ? "NEW" : condition);

            ObjectNode image = Json.object();
            ArrayNode imageIds = Json.mapper().createArrayNode();
            imageIds.add(imageId);
            image.set("image_id_list", imageIds);
            body.set("image", image);

            body.put("original_price", price);

            ArrayNode sellerStock = Json.mapper().createArrayNode();
            ObjectNode stockNode = Json.object();
            stockNode.put("stock", stock);
            sellerStock.add(stockNode);
            body.set("seller_stock", sellerStock);

            ArrayNode logistics = Json.mapper().createArrayNode();
            for (long logisticId : logisticIds) {
                ObjectNode logistic = Json.object();
                logistic.put("logistic_id", logisticId);
                logistic.put("enabled", true);
                logistics.add(logistic);
            }
            body.set("logistic_info", logistics);

            body.put("weight", weight);

            ObjectNode dimension = Json.object();
            dimension.put("package_length", packageLength);
            dimension.put("package_width", packageWidth);
            dimension.put("package_height", packageHeight);
            body.set("dimension", dimension);

            ObjectNode preOrder = Json.object();
            preOrder.put("is_pre_order", false);
            body.set("pre_order", preOrder);

            Map<Long, String> safeAttributes = attributes == null ? new LinkedHashMap<>() : attributes;
            if (!safeAttributes.isEmpty()) {
                ArrayNode attributeList = Json.mapper().createArrayNode();
                safeAttributes.forEach((attributeId, value) -> {
                    if (value != null && !value.isBlank()) {
                        ObjectNode attribute = Json.object();
                        attribute.put("attribute_id", attributeId);
                        ArrayNode valueList = Json.mapper().createArrayNode();
                        ObjectNode valueNode = Json.object();
                        valueNode.put("original_value_name", value);
                        valueList.add(valueNode);
                        attribute.set("attribute_value_list", valueList);
                        attributeList.add(attribute);
                    }
                });
                body.set("attribute_list", attributeList);
            }

            return body;
        }
    }
}
