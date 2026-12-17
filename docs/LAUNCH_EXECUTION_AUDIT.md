# Dollar Marketplace — Verified launch execution audit

**Date:** 2026-12-15  
**Baseline:** `main` at `7c12012239df01f355a94b29ba99bd44b18fc29f`

## Confirmed stack

- Android: Kotlin + Jetpack Compose (`apps/android`).
- Web: React 19 + Vite + TypeScript (`apps/web`).
- API: Express 5 + Prisma 6 + PostgreSQL (`apps/api`).
- Existing API tests cover financial flows, production configuration, realtime hub and the main B2B order flow.
- Android project pins AGP 9.4.0, Gradle 9.6.0, Kotlin 2.3.21, SDK 37, JDK 17 and Compose BOM 2026.08.00. This patch does not alter these values.

## Critical finding: two marketplace generations coexist

The active API mounts auth, users, agencies, products, orders, invoices, receipts, accounting, reports, settings, notifications and v3 delivery/audit/realtime routes.

The old files under `apps/api/src/legacy/` are not safe to mount as-is. They refer to retired auth helpers and old fields such as `Product.sellerId`, `Product.stock` and `Order.total`, while the current schema uses `Product.storeId`/`Store.ownerId`, `Product.stockQuantity` and `Order.totalAmount`.

## Reusable schema

The current schema already includes Store, Category, ProductVariant, Cart, CartItem, SellerOrder, Payment, Shipment, ShipmentEvent, Address, Offer, RFQ, Review, Dispute, Payout and audit/role models. `OrderItem.sellerOrderId` is already available.

## Patch design

- Keep the Express + Prisma + PostgreSQL engine.
- Reuse `Store.ownerId` as seller ownership.
- Add `Product.categoryId` relation.
- Enforce one cart per buyer and buyer-scoped checkout idempotency.
- Calculate prices server-side using Prisma Decimal.
- Create parent Order, one SellerOrder per seller, item snapshots, pending COD Payment and Shipment per seller.
- Scope seller product/order operations to the authenticated seller.
- Require store verification and product moderation before public listing.

## Production limits

The included checkout uses pending Cash on Delivery only. No card gateway, signed payment webhook, carrier integration, automated payout, Web storefront UI or Android marketplace UI is included in this patch. The current username/password authentication is LAN-oriented; public deployment requires separate identity, HTTPS, CORS, rate-limit, secrets, backups and infrastructure review.
