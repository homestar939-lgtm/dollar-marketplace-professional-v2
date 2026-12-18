export const OPS_SQL = [
`CREATE TABLE IF NOT EXISTS "OpsStockMovement" (
  "id" TEXT PRIMARY KEY, "productId" TEXT NOT NULL, "type" TEXT NOT NULL,
  "quantity" NUMERIC(18,4) NOT NULL, "reason" TEXT NOT NULL, "actorId" TEXT,
  "createdAt" TIMESTAMPTZ NOT NULL DEFAULT now())`,
`CREATE INDEX IF NOT EXISTS "OpsStockMovement_product_idx" ON "OpsStockMovement"("productId")`,
`CREATE TABLE IF NOT EXISTS "OpsRolePermission" (
  "role" TEXT NOT NULL, "permission" TEXT NOT NULL,
  "granted" BOOLEAN NOT NULL DEFAULT false,
  "updatedAt" TIMESTAMPTZ NOT NULL DEFAULT now(),
  PRIMARY KEY ("role","permission"))`,
`CREATE TABLE IF NOT EXISTS "OpsApprovalRequest" (
  "id" TEXT PRIMARY KEY, "kind" TEXT NOT NULL, "targetId" TEXT, "payload" TEXT,
  "reason" TEXT NOT NULL, "status" TEXT NOT NULL DEFAULT 'PENDING',
  "requestedBy" TEXT, "decidedBy" TEXT, "decisionReason" TEXT,
  "createdAt" TIMESTAMPTZ NOT NULL DEFAULT now(), "decidedAt" TIMESTAMPTZ)`,
`CREATE TABLE IF NOT EXISTS "OpsEventLog" (
  "seq" BIGSERIAL PRIMARY KEY, "topic" TEXT NOT NULL, "entityId" TEXT,
  "actorId" TEXT, "body" TEXT, "createdAt" TIMESTAMPTZ NOT NULL DEFAULT now())`,
`CREATE TABLE IF NOT EXISTS "OpsSetting" (
  "key" TEXT PRIMARY KEY, "value" TEXT NOT NULL,
  "updatedAt" TIMESTAMPTZ NOT NULL DEFAULT now())`,
`CREATE TABLE IF NOT EXISTS "OpsArchive" (
  "id" TEXT PRIMARY KEY, "docType" TEXT NOT NULL, "docId" TEXT NOT NULL,
  "snapshot" TEXT, "archivedBy" TEXT, "createdAt" TIMESTAMPTZ NOT NULL DEFAULT now())`
];

export const OPS_DEFAULT_PERMISSIONS = {
  ACCOUNTANT: ['invoices.read','receipts.read','reports.read','ledger.read'],
  WAREHOUSE: ['orders.read','orders.prepare','products.read','products.create','invoices.create'],
  COLLECTOR: ['receipts.create','receipts.read','buyers.read'],
  BUYER: ['catalog.read','orders.create','orders.read','statement.read'],
  ADMIN: ['*']
};
