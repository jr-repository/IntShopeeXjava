# IntShopeeXjava

- Generate Shopee auth URL
- Callback authorization
- Exchange code ke access token
- Simpan token ke JSON file
- Product list lengkap
- Create product
- Upload image multipart
- Category, brand, logistic channel, mandatory attribute dari API Shopee
- Order list dengan default status `ALL`
- Order detail lengkap
- Ship order / arrange shipment
- Get tracking number / AWB
- Get tracking info / sync delivery

## Struktur

```text
IntShopeeXjava/
  pom.xml
  src/main/java/id/bytecorner/shopee/
    app/              Entry point HTTP server
    config/           Konfigurasi Shopee
    controller/       HTTP endpoint sederhana
    core/             Shopee signature HMAC SHA256
    http/             Shopee HTTP client
    model/            Model token
    service/          Product, order, logistics, auth service
    storage/          Token JSON storage
    util/             JSON dan query string helper
  src/main/resources/
    application.properties.example
```

## Setup

Copy file contoh config:

```bash
cp src/main/resources/application.properties.example src/main/resources/application.properties
```

Isi nilai berikut:

```properties
shopee.host=https://openplatform.sandbox.test-stable.shopee.sg
shopee.partner-id=YOUR_PARTNER_ID_HERE
shopee.partner-key=YOUR_PARTNER_KEY_HERE
shopee.redirect-url=https://YOUR_DOMAIN_HERE/shopee/callback
shopee.token-file=shopee_tokens.json
server.port=8080
```

Alternatif via environment variable:

```bash
export SHOPEE_HOST="https://openplatform.sandbox.test-stable.shopee.sg"
export SHOPEE_PARTNER_ID="YOUR_PARTNER_ID_HERE"
export SHOPEE_PARTNER_KEY="YOUR_PARTNER_KEY_HERE"
export SHOPEE_REDIRECT_URL="https://YOUR_DOMAIN_HERE/shopee/callback"
export SHOPEE_TOKEN_FILE="shopee_tokens.json"
export SERVER_PORT="8080"
```

## Run

```bash
mvn clean package
java -jar target/int-shopee-x-java-1.0.0.jar
```

## Endpoint

```text
GET  /                         Info app dan route
GET  /auth-url                 Ambil URL connect seller
GET  /callback?code=...&shop_id=...
GET  /token                    Lihat token JSON
GET  /clear-token              Hapus token JSON
GET  /products                 Product list lengkap
POST /products/create          Create product dari JSON
GET  /product/categories       Category Shopee
GET  /product/brands?category_id=...
GET  /product/attributes?category_id=...
GET  /logistics/channels       Logistic channel
GET  /orders?status=ALL        Order list + detail
GET  /order/action?action=ship_auto&order_sn=...&package_number=...
GET  /order/action?action=get_tracking_number&order_sn=...
GET  /order/action?action=get_tracking_info&order_sn=...
GET  /order/action?action=get_shipping_parameter&order_sn=...
```

## Contoh Create Product

```bash
curl -X POST http://localhost:8080/products/create \
  -H "Content-Type: application/json" \
  -d '{
    "item_name": "Produk Test API Shopee",
    "description": "Produk test dari integrasi API Shopee sandbox.",
    "category_id": 300419,
    "brand_id": 0,
    "brand_name": "No Brand",
    "condition": "NEW",
    "item_sku": "SKU-TEST-001",
    "price": 10000,
    "stock": 10,
    "weight": 0.5,
    "package_length": 10,
    "package_width": 10,
    "package_height": 10,
    "logistic_ids": [80014],
    "attributes": {},
    "image_path": "/absolute/path/to/product-image.jpg"
  }'
```