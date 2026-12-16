-- Marketplace launch core: explicit product category, checkout idempotency,
-- and one persistent cart per buyer. This migration deliberately fails rather
-- than silently deleting/merging duplicate carts.

DO $$
BEGIN
  IF EXISTS (
    SELECT 1 FROM "Cart" GROUP BY "userId" HAVING COUNT(*) > 1
  ) THEN
    RAISE EXCEPTION 'Marketplace migration blocked: duplicate carts exist for one or more users. Merge their CartItem rows before retrying.';
  END IF;
  IF EXISTS (
    SELECT 1 FROM "CartItem" WHERE "variantId" IS NULL GROUP BY "cartId", "productId" HAVING COUNT(*) > 1
  ) THEN
    RAISE EXCEPTION 'Marketplace migration blocked: duplicate non-variant cart lines exist. Merge quantities before retrying.';
  END IF;
END $$;

CREATE UNIQUE INDEX IF NOT EXISTS "Cart_userId_key" ON "Cart"("userId");

ALTER TABLE "Product" ADD COLUMN IF NOT EXISTS "categoryId" TEXT;
CREATE INDEX IF NOT EXISTS "Product_categoryId_idx" ON "Product"("categoryId");
ALTER TABLE "Product"
  ADD CONSTRAINT "Product_categoryId_fkey"
  FOREIGN KEY ("categoryId") REFERENCES "Category"("id")
  ON DELETE SET NULL ON UPDATE CASCADE;

ALTER TABLE "Order" ADD COLUMN IF NOT EXISTS "checkoutKey" TEXT;
CREATE UNIQUE INDEX IF NOT EXISTS "Order_buyerId_checkoutKey_key"
  ON "Order"("buyerId", "checkoutKey");

-- PostgreSQL UNIQUE treats NULL values as distinct; enforce one base-product
-- line per cart explicitly for rows without a variant.
CREATE UNIQUE INDEX IF NOT EXISTS "CartItem_cartId_productId_noVariant_key"
  ON "CartItem"("cartId", "productId") WHERE "variantId" IS NULL;
