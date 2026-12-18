import express from 'express';
import jwt from 'jsonwebtoken';
import crypto from 'node:crypto';
import { PrismaClient } from '@prisma/client';
import { OPS_SQL, OPS_DEFAULT_PERMISSIONS } from './ops.schema.js';

const prisma = new PrismaClient();
const router = express.Router();
let ready = false;

async function ensure() {
  if (ready) return;
  for (const sql of OPS_SQL) await prisma.$executeRawUnsafe(sql);
  for (const [role, list] of Object.entries(OPS_DEFAULT_PERMISSIONS)) {
    for (const p of list) {
      await prisma.$executeRawUnsafe(
        `INSERT INTO "OpsRolePermission"("role","permission","granted") VALUES($1,$2,true)
         ON CONFLICT ("role","permission") DO NOTHING`, role, p);
    }
  }
  ready = true;
}

async function auth(req, res, next) {
  try {
    await ensure();
    const h = req.headers.authorization || '';
    const raw = h.startsWith('Bearer ') ? h.slice(7) : null;
    if (!raw) return res.status(401).json({ error: 'رمز الدخول مفقود' });
    const claims = jwt.verify(raw, process.env.JWT_SECRET || 'dev-secret');
    const uid = claims.sub || claims.userId || claims.id || claims.uid;
    let role = claims.role;
    if (uid) {
      const u = await prisma.$queryRawUnsafe(
        `SELECT "id","role","name" FROM "User" WHERE "id"=$1 LIMIT 1`, String(uid));
      if (u && u[0]) { role = u[0].role; req.opsUser = u[0]; }
    }
    req.opsRole = role || 'BUYER';
    req.opsUid = uid ? String(uid) : null;
    next();
  } catch {
    res.status(401).json({ error: 'انتهت الجلسة أو الرمز غير صالح' });
  }
}

function adminOnly(req, res, next) {
  if (req.opsRole !== 'ADMIN') return res.status(403).json({ error: 'هذا الإجراء للمدير فقط' });
  next();
}

const newId = () => crypto.randomUUID();

async function log(topic, entityId, actorId, body) {
  await prisma.$executeRawUnsafe(
    `INSERT INTO "OpsEventLog"("topic","entityId","actorId","body") VALUES($1,$2,$3,$4)`,
    topic, entityId, actorId, JSON.stringify(body || {}));
}

router.get('/health', async (_req, res) => {
  let db = false;
  try { await prisma.$queryRawUnsafe('SELECT 1'); db = true; } catch {}
  res.json({ ok: true, database: db ? 'ok' : 'down', ops: ready, ts: new Date().toISOString() });
});

router.get('/audit-logs', auth, adminOnly, async (req, res) => {
  const limit = Math.min(Number(req.query.limit) || 100, 500);
  let rows = [];
  try {
    rows = await prisma.$queryRawUnsafe(`SELECT * FROM "AuditLog" ORDER BY "createdAt" DESC LIMIT ${limit}`);
  } catch {
    rows = await prisma.$queryRawUnsafe(
      `SELECT "seq" AS id,"topic" AS action,"entityId","actorId","createdAt"
       FROM "OpsEventLog" ORDER BY "seq" DESC LIMIT ${limit}`);
  }
  res.json({ data: rows });
});

router.get('/events', auth, async (req, res) => {
  const after = Number(req.query.after) || 0;
  const rows = await prisma.$queryRawUnsafe(
    `SELECT * FROM "OpsEventLog" WHERE "seq" > $1 ORDER BY "seq" ASC LIMIT 200`, after);
  res.json({ data: rows });
});

router.get('/notifications', auth, async (req, res) => {
  let rows = [];
  try {
    rows = await prisma.$queryRawUnsafe(
      `SELECT * FROM "Notification" WHERE "userId"=$1 ORDER BY "createdAt" DESC LIMIT 100`, req.opsUid);
  } catch { rows = []; }
  res.json({ data: rows });
});

router.post('/notifications/:id/read', auth, async (req, res) => {
  try { await prisma.$executeRawUnsafe(`UPDATE "Notification" SET "read"=true WHERE "id"=$1`, req.params.id); } catch {}
  res.json({ ok: true });
});

router.get('/settings', auth, async (_req, res) => {
  const rows = await prisma.$queryRawUnsafe(`SELECT * FROM "OpsSetting" ORDER BY "key"`);
  res.json({ data: Object.fromEntries(rows.map(r => [r.key, r.value])) });
});

router.put('/settings', auth, adminOnly, async (req, res) => {
  const key = (req.body && req.body.key) || 'policies';
  const v = req.body ? req.body.value : null;
  const value = typeof v === 'string' ? v : JSON.stringify(v || {});
  await prisma.$executeRawUnsafe(
    `INSERT INTO "OpsSetting"("key","value") VALUES($1,$2)
     ON CONFLICT ("key") DO UPDATE SET "value"=EXCLUDED."value","updatedAt"=now()`, key, value);
  await log('settings.update', key, req.opsUid, { key });
  res.json({ ok: true, key });
});

router.get('/categories', auth, async (_req, res) => {
  let rows = [];
  try {
    rows = await prisma.$queryRawUnsafe(
      `SELECT COALESCE("categoryId",'uncategorized') AS id, COUNT(*)::int AS count
       FROM "Product" GROUP BY 1 ORDER BY 2 DESC`);
  } catch { rows = []; }
  res.json({ data: rows });
});

router.get('/stock-movements', auth, async (_req, res) => {
  const rows = await prisma.$queryRawUnsafe(
    `SELECT * FROM "OpsStockMovement" ORDER BY "createdAt" DESC LIMIT 200`);
  res.json({ data: rows });
});

router.post('/stock-movements', auth, async (req, res) => {
  const b = req.body || {};
  if (!b.productId || !b.type || !b.quantity || !b.reason)
    return res.status(400).json({ error: 'productId و type و quantity و reason مطلوبة' });
  const rid = newId();
  await prisma.$executeRawUnsafe(
    `INSERT INTO "OpsStockMovement"("id","productId","type","quantity","reason","actorId")
     VALUES($1,$2,$3,$4,$5,$6)`, rid, b.productId, b.type, String(b.quantity), b.reason, req.opsUid);
  await log('stock.movement', rid, req.opsUid, b);
  res.status(201).json({ ok: true, id: rid });
});

router.get('/stock-alerts', auth, async (_req, res) => {
  let rows = [];
  try {
    rows = await prisma.$queryRawUnsafe(
      `SELECT "id","name","stock","minimumOrderQuantity" FROM "Product"
       WHERE "stock" <= GREATEST(COALESCE("minimumOrderQuantity",1),5)
       ORDER BY "stock" ASC LIMIT 100`);
  } catch { rows = []; }
  res.json({ data: rows.map(r => Object.assign({}, r, { kind: 'LOW_STOCK' })) });
});

router.get('/permissions/:role', auth, async (req, res) => {
  const role = String(req.params.role).toUpperCase();
  const rows = await prisma.$queryRawUnsafe(
    `SELECT "permission","granted" FROM "OpsRolePermission" WHERE "role"=$1 ORDER BY "permission"`, role);
  res.json({ data: rows, role });
});

router.put('/permissions/:role', auth, adminOnly, async (req, res) => {
  const role = String(req.params.role).toUpperCase();
  let list = req.body ? req.body.permissions : null;
  if (typeof list === 'string') list = list.split(/[,\s]+/).filter(Boolean);
  if (!Array.isArray(list)) return res.status(400).json({ error: 'permissions يجب أن تكون قائمة' });
  await prisma.$executeRawUnsafe(`UPDATE "OpsRolePermission" SET "granted"=false WHERE "role"=$1`, role);
  for (const p of list) {
    await prisma.$executeRawUnsafe(
      `INSERT INTO "OpsRolePermission"("role","permission","granted") VALUES($1,$2,true)
       ON CONFLICT ("role","permission") DO UPDATE SET "granted"=true,"updatedAt"=now()`, role, String(p));
  }
  await log('permissions.update', role, req.opsUid, { role, count: list.length });
  res.json({ ok: true, role, granted: list.length });
});

router.get('/approvals', auth, async (_req, res) => {
  const rows = await prisma.$queryRawUnsafe(
    `SELECT * FROM "OpsApprovalRequest" ORDER BY "createdAt" DESC LIMIT 200`);
  res.json({ data: rows });
});

router.post('/approvals', auth, async (req, res) => {
  const b = req.body || {};
  if (!b.kind || !b.reason) return res.status(400).json({ error: 'kind و reason مطلوبان' });
  const rid = newId();
  await prisma.$executeRawUnsafe(
    `INSERT INTO "OpsApprovalRequest"("id","kind","targetId","payload","reason","requestedBy")
     VALUES($1,$2,$3,$4,$5,$6)`, rid, b.kind, b.targetId || null,
    JSON.stringify(b.payload || {}), b.reason, req.opsUid);
  await log('approval.request', rid, req.opsUid, { kind: b.kind });
  res.status(201).json({ ok: true, id: rid });
});

for (const decision of ['approve', 'reject']) {
  router.post('/approvals/:id/' + decision, auth, adminOnly, async (req, res) => {
    const status = decision === 'approve' ? 'APPROVED' : 'REJECTED';
    const why = (req.body && req.body.reason) || 'قرار إداري';
    const found = await prisma.$queryRawUnsafe(
      `SELECT "id","status" FROM "OpsApprovalRequest" WHERE "id"=$1`, req.params.id);
    if (!found || !found[0]) return res.status(404).json({ error: 'الطلب غير موجود' });
    if (found[0].status !== 'PENDING') return res.status(409).json({ error: 'الطلب معالَج مسبقاً' });
    await prisma.$executeRawUnsafe(
      `UPDATE "OpsApprovalRequest" SET "status"=$1,"decidedBy"=$2,"decisionReason"=$3,"decidedAt"=now()
       WHERE "id"=$4`, status, req.opsUid, why, req.params.id);
    await log('approval.' + decision, req.params.id, req.opsUid, { why });
    res.json({ ok: true, status });
  });
}

router.get('/archive', auth, async (_req, res) => {
  const rows = await prisma.$queryRawUnsafe(
    `SELECT * FROM "OpsArchive" ORDER BY "createdAt" DESC LIMIT 200`);
  res.json({ data: rows });
});

router.post('/archive', auth, adminOnly, async (req, res) => {
  const b = req.body || {};
  if (!b.docType || !b.docId) return res.status(400).json({ error: 'docType و docId مطلوبان' });
  const rid = newId();
  await prisma.$executeRawUnsafe(
    `INSERT INTO "OpsArchive"("id","docType","docId","snapshot","archivedBy") VALUES($1,$2,$3,$4,$5)`,
    rid, b.docType, b.docId, JSON.stringify(b.snapshot || {}), req.opsUid);
  await log('archive.create', rid, req.opsUid, { docType: b.docType });
  res.status(201).json({ ok: true, id: rid });
});

export default router;
