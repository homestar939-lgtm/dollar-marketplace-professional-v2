import { Router } from 'express'
import { z } from 'zod'
import { prisma } from '../../lib/prisma.js'
import { withSerializable } from '../../lib/tx.js'
import { money, add, mul, ZERO, str } from '../../lib/money.js'
import { asyncHandler } from '../../lib/async-handler.js'
import { authenticate } from '../../middleware/authentication.js'
import { requireRole } from '../../middleware/authorization.js'
import { conflict, forbidden, notFound, unprocessable } from '../../lib/errors.js'
import { nextDocumentNumber } from '../../services/numbering.js'
import { recordAudit } from '../../utils/audit.js'

/**
 * Marketplace API built on the current Prisma schema and current session/RBAC
 * middleware. The old apps/api/src/legacy routers must not be mounted: they use
 * retired fields and authentication helpers.
 *
 * Public routes: /categories, /products, /products/:id, /stores, /stores/:id
 * Buyer routes:  /cart, /cart/items, /checkout, /orders
 * Seller routes: /seller/store, /seller/products, /seller/orders
 * Admin routes:  /admin/marketplace/*
 */

const publicRouter = Router()
const buyerRouter = Router()
const sellerRouter = Router()
const adminRouter = Router()

const pageQuery = z.object({
  q: z.string().trim().max(120).optional(),
  categoryId: z.string().optional(),
  storeId: z.string().optional(),
  minPrice: z.coerce.number().nonnegative().optional(),
  maxPrice: z.coerce.number().nonnegative().optional(),
  currency: z.string().length(3).optional(),
  sort: z.enum(['newest', 'price_asc', 'price_desc']).default('newest'),
  page: z.coerce.number().int().positive().default(1),
  limit: z.coerce.number().int().positive().max(100).default(24)
})

const addressSchema = z.object({
  label: z.string().trim().max(80).optional(),
  recipient: z.string().trim().min(2).max(120),
  phone: z.string().trim().max(32).optional(),
  country: z.string().trim().min(2).max(100),
  city: z.string().trim().min(2).max(100),
  region: z.string().trim().max(100).optional(),
  addressLine: z.string().trim().min(5).max(500),
  postalCode: z.string().trim().max(24).optional()
})

const storeSchema = z.object({
  name: z.string().trim().min(2).max(120),
  description: z.string().trim().max(2000).optional(),
  logoUrl: z.string().url().max(500).nullable().optional(),
  coverUrl: z.string().url().max(500).nullable().optional(),
  location: z.string().trim().max(160).optional(),
  country: z.string().trim().max(100).optional(),
  city: z.string().trim().max(100).optional(),
  phone: z.string().trim().max(32).optional()
})

const sellerProductSchema = z.object({
  name: z.string().trim().min(2).max(200),
  nameEn: z.string().trim().max(200).optional(),
  sku: z.string().trim().min(1).max(64),
  description: z.string().trim().max(4000).optional(),
  price: z.union([z.string(), z.number()]),
  currency: z.string().length(3).default('USD'),
  unit: z.string().trim().max(32).default('piece'),
  minimumOrderQuantity: z.coerce.number().int().positive().default(1),
  stockQuantity: z.coerce.number().int().nonnegative(),
  categoryId: z.string().optional(),
  imageUrl: z.string().url().max(500).nullable().optional(),
  images: z.array(z.string().url().max(500)).max(10).default([]),
  specs: z.record(z.string(), z.any()).optional()
})

const checkoutSchema = z.object({
  shippingAddress: addressSchema,
  notes: z.string().trim().max(2000).optional()
})

const statusSchema = z.object({
  status: z.enum(['CONFIRMED', 'PROCESSING', 'SHIPPED', 'IN_TRANSIT', 'DELIVERED', 'CANCELLED']),
  carrier: z.string().trim().max(100).optional(),
  trackingNo: z.string().trim().max(120).optional(),
  location: z.string().trim().max(160).optional(),
  note: z.string().trim().max(500).optional()
}).superRefine((value, ctx) => {
  if (value.status === 'SHIPPED' && (!value.carrier || !value.trackingNo)) {
    ctx.addIssue({ code: 'custom', message: 'carrier and trackingNo are required when marking a shipment as shipped' })
  }
})

const publicProductInclude = {
  images: { orderBy: { sortOrder: 'asc' } },
  variants: { select: { id: true, sku: true, name: true, price: true, stock: true, options: true } },
  category: { select: { id: true, nameAr: true, nameEn: true, slug: true } },
  store: {
    select: {
      id: true, name: true, logoUrl: true, verified: true, city: true, country: true,
      owner: { select: { id: true, name: true } }
    }
  }
}

function publicProduct(product) {
  return {
    id: product.id,
    name: product.name,
    nameEn: product.nameEn,
    sku: product.sku,
    description: product.showDescription ? product.description : undefined,
    price: str(product.price),
    currency: product.currency,
    unit: product.unit,
    minimumOrderQuantity: product.minimumOrderQuantity,
    stockQuantity: product.stockQuantity,
    availability: product.stockQuantity == null ? 'UNKNOWN' : product.stockQuantity > 0 ? 'IN_STOCK' : 'OUT_OF_STOCK',
    imageUrl: product.showImages ? product.imageUrl : undefined,
    images: product.showImages ? product.images.map((item) => item.url) : [],
    variants: product.variants.map((variant) => ({ ...variant, price: str(variant.price) })),
    category: product.category,
    store: product.store,
    createdAt: product.createdAt
  }
}

async function requireSellerStore(user, tx = prisma) {
  if (user.role !== 'SELLER') throw forbidden('Seller role is required')
  const store = await tx.store.findUnique({ where: { ownerId: user.id } })
  if (!store) throw notFound('Seller store has not been created yet')
  return store
}

async function ensureCart(tx, userId) {
  return tx.cart.upsert({ where: { userId }, update: {}, create: { userId } })
}

function availableStock(product, variant) {
  return variant ? variant.stock : product.stockQuantity
}

function currentUnitPrice(product, variant) {
  return money(variant ? variant.price : product.price)
}

function orderInclude() {
  return {
    items: true,
    payment: true,
    sellerOrders: {
      include: {
        store: true,
        items: true,
        shipment: { include: { events: { orderBy: { createdAt: 'asc' } } } }
      }
    }
  }
}

// ---------------------------------------------------------------------------
// Public catalogue and store discovery
// ---------------------------------------------------------------------------
publicRouter.get('/categories', asyncHandler(async (_req, res) => {
  const categories = await prisma.category.findMany({
    where: { parentId: null },
    include: { children: true, attributes: { include: { attribute: true }, orderBy: { sortOrder: 'asc' } } },
    orderBy: [{ nameEn: 'asc' }, { nameAr: 'asc' }]
  })
  res.json({ data: categories })
}))

publicRouter.get('/products', asyncHandler(async (req, res) => {
  const query = pageQuery.parse(req.query)
  const where = {
    status: 'ACTIVE',
    store: { is: { verified: true } },
    agency: { is: { status: 'ACTIVE' } },
    ...(query.categoryId ? { categoryId: query.categoryId } : {}),
    ...(query.storeId ? { storeId: query.storeId } : {}),
    ...(query.currency ? { currency: query.currency.toUpperCase() } : {}),
    ...(query.minPrice != null || query.maxPrice != null ? {
      price: {
        ...(query.minPrice != null ? { gte: money(query.minPrice) } : {}),
        ...(query.maxPrice != null ? { lte: money(query.maxPrice) } : {})
      }
    } : {}),
    ...(query.q ? { OR: [
      { name: { contains: query.q, mode: 'insensitive' } },
      { nameEn: { contains: query.q, mode: 'insensitive' } },
      { sku: { contains: query.q, mode: 'insensitive' } },
      { description: { contains: query.q, mode: 'insensitive' } },
      { store: { is: { name: { contains: query.q, mode: 'insensitive' } } } }
    ] } : {})
  }
  const orderBy = query.sort === 'price_asc' ? { price: 'asc' }
    : query.sort === 'price_desc' ? { price: 'desc' }
      : { createdAt: 'desc' }
  const [rows, total] = await Promise.all([
    prisma.product.findMany({ where, include: publicProductInclude, orderBy, skip: (query.page - 1) * query.limit, take: query.limit }),
    prisma.product.count({ where })
  ])
  res.json({ data: rows.map(publicProduct), meta: { page: query.page, limit: query.limit, total, pages: Math.max(1, Math.ceil(total / query.limit)) } })
}))

publicRouter.get('/products/:id', asyncHandler(async (req, res) => {
  const product = await prisma.product.findFirst({
    where: { id: req.params.id, status: 'ACTIVE', store: { is: { verified: true } }, agency: { is: { status: 'ACTIVE' } } },
    include: publicProductInclude
  })
  if (!product) throw notFound('Product not found')
  res.json({ product: publicProduct(product) })
}))

publicRouter.get('/stores', asyncHandler(async (req, res) => {
  const q = typeof req.query.q === 'string' ? req.query.q.trim().slice(0, 120) : ''
  const stores = await prisma.store.findMany({
    where: { verified: true, ...(q ? { OR: [{ name: { contains: q, mode: 'insensitive' } }, { city: { contains: q, mode: 'insensitive' } }] } : {}) },
    select: { id: true, name: true, description: true, logoUrl: true, coverUrl: true, location: true, city: true, country: true, rating: true, verified: true, owner: { select: { name: true } }, _count: { select: { products: true } } },
    orderBy: { name: 'asc' }, take: 100
  })
  res.json({ data: stores })
}))

publicRouter.get('/stores/:id', asyncHandler(async (req, res) => {
  const store = await prisma.store.findFirst({
    where: { id: req.params.id, verified: true },
    select: { id: true, name: true, description: true, logoUrl: true, coverUrl: true, location: true, city: true, country: true, rating: true, verified: true, owner: { select: { name: true } } }
  })
  if (!store) throw notFound('Store not found')
  const products = await prisma.product.findMany({
    where: { storeId: store.id, status: 'ACTIVE', agency: { is: { status: 'ACTIVE' } } },
    include: publicProductInclude, orderBy: { createdAt: 'desc' }, take: 100
  })
  res.json({ store, products: products.map(publicProduct) })
}))

// ---------------------------------------------------------------------------
// Buyer cart and checkout
// ---------------------------------------------------------------------------
buyerRouter.use(authenticate())
buyerRouter.get('/cart', asyncHandler(async (req, res) => {
  const cart = await ensureCart(prisma, req.user.id)
  const result = await prisma.cart.findUnique({
    where: { id: cart.id },
    include: { items: { include: { product: { include: publicProductInclude }, variant: true }, orderBy: { product: { name: 'asc' } } } }
  })
  const safeCart = {
    ...result,
    items: result.items.map((item) => ({
      ...item,
      product: item.product ? publicProduct(item.product) : null,
      unitPrice: str(item.unitPrice),
      variant: item.variant ? { ...item.variant, price: str(item.variant.price) } : null
    }))
  }
  res.json({ cart: safeCart })
}))

buyerRouter.post('/cart/items', asyncHandler(async (req, res) => {
  const input = z.object({ productId: z.string().min(1), variantId: z.string().min(1).optional(), quantity: z.coerce.number().int().positive().max(10000) }).parse(req.body)
  const item = await withSerializable(async (tx) => {
    const product = await tx.product.findUnique({ where: { id: input.productId }, include: { store: true, agency: true, variants: true } })
    if (!product || product.status !== 'ACTIVE' || !product.store?.verified || product.agency.status !== 'ACTIVE') throw notFound('Product is not available')
    const variant = input.variantId ? product.variants.find((item) => item.id === input.variantId) : null
    if (input.variantId && !variant) throw unprocessable('Variant does not belong to this product')
    if (input.quantity < product.minimumOrderQuantity) throw unprocessable(`Minimum order quantity is ${product.minimumOrderQuantity}`)
    const cart = await ensureCart(tx, req.user.id)
    const existing = await tx.cartItem.findFirst({ where: { cartId: cart.id, productId: product.id, variantId: variant?.id ?? null } })
    const quantity = (existing?.quantity || 0) + input.quantity
    const stock = availableStock(product, variant)
    if (stock == null || quantity > stock) throw conflict('Requested quantity exceeds available stock')
    if (existing) return tx.cartItem.update({ where: { id: existing.id }, data: { quantity, unitPrice: currentUnitPrice(product, variant) }, include: { product: true, variant: true } })
    return tx.cartItem.create({ data: { cartId: cart.id, productId: product.id, variantId: variant?.id, quantity, unitPrice: currentUnitPrice(product, variant) }, include: { product: true, variant: true } })
  })
  res.status(201).json({ item })
}))

buyerRouter.patch('/cart/items/:id', asyncHandler(async (req, res) => {
  const input = z.object({ quantity: z.coerce.number().int().positive().max(10000) }).parse(req.body)
  const item = await withSerializable(async (tx) => {
    const existing = await tx.cartItem.findFirst({ where: { id: req.params.id, cart: { userId: req.user.id } }, include: { product: { include: { store: true, agency: true } }, variant: true } })
    if (!existing) throw notFound('Cart item not found')
    const stock = availableStock(existing.product, existing.variant)
    if (existing.product.status !== 'ACTIVE' || !existing.product.store?.verified || stock == null || input.quantity > stock) throw conflict('Requested quantity is not available')
    if (input.quantity < existing.product.minimumOrderQuantity) throw unprocessable(`Minimum order quantity is ${existing.product.minimumOrderQuantity}`)
    return tx.cartItem.update({ where: { id: existing.id }, data: { quantity: input.quantity, unitPrice: currentUnitPrice(existing.product, existing.variant) }, include: { product: true, variant: true } })
  })
  res.json({ item })
}))

buyerRouter.delete('/cart/items/:id', asyncHandler(async (req, res) => {
  const item = await prisma.cartItem.findFirst({ where: { id: req.params.id, cart: { userId: req.user.id } }, select: { id: true } })
  if (!item) throw notFound('Cart item not found')
  await prisma.cartItem.delete({ where: { id: item.id } })
  res.json({ success: true })
}))

buyerRouter.post('/checkout', asyncHandler(async (req, res) => {
  const input = checkoutSchema.parse(req.body)
  const checkoutKey = String(req.get('Idempotency-Key') || '').trim()
  if (checkoutKey.length < 8 || checkoutKey.length > 120) throw unprocessable('A unique Idempotency-Key header between 8 and 120 characters is required')

  const existingOrder = await prisma.order.findFirst({ where: { buyerId: req.user.id, checkoutKey }, include: orderInclude() })
  if (existingOrder) return res.json({ order: existingOrder, replayed: true })

  try {
    const order = await withSerializable(async (tx) => {
      const cart = await tx.cart.findUnique({ where: { userId: req.user.id }, include: { items: { include: { product: { include: { store: { include: { owner: true } }, agency: true } }, variant: true } } } })
      if (!cart?.items.length) throw unprocessable('Cart is empty')

      let currency = null
      let subtotal = ZERO
      const sellerGroups = new Map()
      const pricedLines = []

      for (const line of cart.items) {
        const product = line.product
        const seller = product.store?.owner
        if (product.status !== 'ACTIVE' || !product.store?.verified || product.agency.status !== 'ACTIVE' || !seller || seller.role !== 'SELLER' || seller.status !== 'ACTIVE') {
          throw conflict(`Product ${product.name} is no longer available`)
        }
        if (line.quantity < product.minimumOrderQuantity) throw unprocessable(`Minimum order quantity for ${product.name} is ${product.minimumOrderQuantity}`)
        if (line.variant && line.variant.productId !== product.id) throw conflict(`Invalid variant for ${product.name}`)
        const stock = availableStock(product, line.variant)
        if (stock == null || stock < line.quantity) throw conflict(`Insufficient stock for ${product.name}`)
        const lineCurrency = product.currency.toUpperCase()
        currency ??= lineCurrency
        if (lineCurrency !== currency) throw unprocessable('A single checkout must use one currency')
        const unitPrice = currentUnitPrice(product, line.variant)
        const lineTotal = mul(unitPrice, money(line.quantity))
        subtotal = add(subtotal, lineTotal)
        const priced = { line, product, sellerId: seller.id, storeId: product.store.id, unitPrice, lineTotal }
        pricedLines.push(priced)
        if (!sellerGroups.has(seller.id)) sellerGroups.set(seller.id, [])
        sellerGroups.get(seller.id).push(priced)
      }

      const orderNumber = await nextDocumentNumber(tx, 'order_number_seq', 'ORD')
      const parent = await tx.order.create({
        data: {
          orderNumber, buyerId: req.user.id, status: 'PENDING', currency: currency || 'USD',
          subtotal, totalAmount: subtotal, shippingCost: money(0), checkoutKey,
          notes: input.notes ?? null, createdById: req.user.id, shippingAddress: input.shippingAddress
        }
      })

      await tx.payment.create({ data: { orderId: parent.id, provider: 'COD', amount: subtotal, currency: parent.currency, status: 'PENDING', metadata: { method: 'CASH_ON_DELIVERY' } } })

      for (const [sellerId, lines] of sellerGroups) {
        const sellerSubtotal = lines.reduce((sum, item) => add(sum, item.lineTotal), ZERO)
        const storeId = lines[0].storeId
        const sellerOrder = await tx.sellerOrder.create({
          data: { orderId: parent.id, sellerId, storeId, status: 'PENDING', subtotal: sellerSubtotal, shippingCost: money(0), commission: money(0), sellerTotal: sellerSubtotal }
        })
        await tx.shipment.create({ data: { sellerOrderId: sellerOrder.id, address: input.shippingAddress, cost: money(0), status: 'PENDING' } })

        for (const priced of lines) {
          const { line, product, unitPrice, lineTotal } = priced
          await tx.orderItem.create({
            data: {
              orderId: parent.id, sellerOrderId: sellerOrder.id, productId: product.id,
              productName: product.name, productSku: product.sku, unit: product.unit,
              unitPrice, quantity: line.quantity, currency: product.currency, lineTotal,
              variantId: line.variantId ?? null
            }
          })
          if (line.variantId) {
            const changed = await tx.productVariant.updateMany({ where: { id: line.variantId, productId: product.id, stock: { gte: line.quantity } }, data: { stock: { decrement: line.quantity } } })
            if (changed.count !== 1) throw conflict(`Stock changed during checkout for ${product.name}`)
          } else {
            const changed = await tx.product.updateMany({ where: { id: product.id, stockQuantity: { gte: line.quantity } }, data: { stockQuantity: { decrement: line.quantity } } })
            if (changed.count !== 1) throw conflict(`Stock changed during checkout for ${product.name}`)
          }
        }
      }

      await tx.cartItem.deleteMany({ where: { cartId: cart.id } })
      await recordAudit(tx, {
        actorId: req.user.id, action: 'marketplace.checkout', entityType: 'Order', entityId: parent.id,
        after: { orderNumber, subtotal: str(subtotal), sellerCount: sellerGroups.size, checkoutKey }, req
      })
      return tx.order.findUnique({ where: { id: parent.id }, include: orderInclude() })
    })
    res.status(201).json({ order, replayed: false })
  } catch (error) {
    // A concurrent replay may win the unique (buyerId, checkoutKey) constraint.
    if (error?.code === 'P2002') {
      const replay = await prisma.order.findFirst({ where: { buyerId: req.user.id, checkoutKey }, include: orderInclude() })
      if (replay) return res.json({ order: replay, replayed: true })
    }
    throw error
  }
}))

buyerRouter.get('/orders', asyncHandler(async (req, res) => {
  const orders = await prisma.order.findMany({ where: { buyerId: req.user.id }, include: orderInclude(), orderBy: { createdAt: 'desc' }, take: 100 })
  res.json({ data: orders })
}))

buyerRouter.get('/orders/:id', asyncHandler(async (req, res) => {
  const order = await prisma.order.findFirst({ where: { id: req.params.id, buyerId: req.user.id }, include: orderInclude() })
  if (!order) throw notFound('Order not found')
  res.json({ order })
}))

// ---------------------------------------------------------------------------
// Seller centre: store, own products and own seller-orders only
// ---------------------------------------------------------------------------
sellerRouter.use(authenticate(), requireRole('SELLER'))

sellerRouter.get('/store', asyncHandler(async (req, res) => {
  const store = await prisma.store.findUnique({ where: { ownerId: req.user.id } })
  res.json({ store })
}))

sellerRouter.put('/store', asyncHandler(async (req, res) => {
  const input = storeSchema.parse(req.body)
  const store = await prisma.store.upsert({
    where: { ownerId: req.user.id },
    create: { ownerId: req.user.id, ...input },
    update: input
  })
  await recordAudit(prisma, { actorId: req.user.id, action: 'seller.store.update', entityType: 'Store', entityId: store.id, after: { name: store.name }, req })
  res.json({ store })
}))

sellerRouter.get('/products', asyncHandler(async (req, res) => {
  const store = await requireSellerStore(req.user)
  const products = await prisma.product.findMany({ where: { storeId: store.id }, include: { images: { orderBy: { sortOrder: 'asc' } }, variants: true, category: true }, orderBy: { createdAt: 'desc' }, take: 200 })
  res.json({ data: products.map((product) => ({ ...product, price: str(product.price) })) })
}))

sellerRouter.post('/products', asyncHandler(async (req, res) => {
  const input = sellerProductSchema.parse(req.body)
  if (!req.user.agencyId) throw unprocessable('Seller account must be assigned to an active agency before publishing products')
  const store = await requireSellerStore(req.user)
  const agency = await prisma.agency.findFirst({ where: { id: req.user.agencyId, status: 'ACTIVE' } })
  if (!agency) throw unprocessable('Seller agency is not active')
  if (input.categoryId && !(await prisma.category.findUnique({ where: { id: input.categoryId }, select: { id: true } }))) throw unprocessable('Category does not exist')
  const product = await prisma.product.create({
    data: {
      agencyId: agency.id, storeId: store.id, createdById: req.user.id,
      name: input.name, nameEn: input.nameEn, sku: input.sku, description: input.description,
      price: money(input.price), currency: input.currency.toUpperCase(), unit: input.unit,
      minimumOrderQuantity: input.minimumOrderQuantity, stockQuantity: input.stockQuantity,
      categoryId: input.categoryId, imageUrl: input.imageUrl, specs: input.specs,
      status: 'PENDING_REVIEW', images: input.images.length ? { create: input.images.map((url, sortOrder) => ({ url, sortOrder })) } : undefined
    }, include: { images: true, category: true }
  })
  await recordAudit(prisma, { actorId: req.user.id, action: 'seller.product.create', entityType: 'Product', entityId: product.id, after: { sku: product.sku, status: product.status }, req })
  res.status(201).json({ product: { ...product, price: str(product.price) } })
}))

sellerRouter.patch('/products/:id', asyncHandler(async (req, res) => {
  const input = sellerProductSchema.partial().parse(req.body)
  const store = await requireSellerStore(req.user)
  const before = await prisma.product.findFirst({ where: { id: req.params.id, storeId: store.id }, include: { images: true } })
  if (!before) throw notFound('Product not found in your store')
  if (input.categoryId && !(await prisma.category.findUnique({ where: { id: input.categoryId }, select: { id: true } }))) throw unprocessable('Category does not exist')
  const { images, price, ...rest } = input
  const product = await prisma.$transaction(async (tx) => {
    if (images) await tx.productImage.deleteMany({ where: { productId: before.id } })
    return tx.product.update({
      where: { id: before.id },
      data: {
        ...rest,
        ...(price != null ? { price: money(price) } : {}),
        ...(images ? { images: { create: images.map((url, sortOrder) => ({ url, sortOrder })) } } : {}),
        // Any seller edit to a live listing returns it to moderation.
        status: 'PENDING_REVIEW'
      }, include: { images: true, category: true }
    })
  })
  await recordAudit(prisma, { actorId: req.user.id, action: 'seller.product.update', entityType: 'Product', entityId: product.id, before: { status: before.status }, after: { status: product.status }, req })
  res.json({ product: { ...product, price: str(product.price) } })
}))

sellerRouter.get('/orders', asyncHandler(async (req, res) => {
  const orders = await prisma.sellerOrder.findMany({
    where: { sellerId: req.user.id },
    include: { order: { select: { id: true, orderNumber: true, status: true, currency: true, shippingAddress: true, createdAt: true } }, store: true, items: true, shipment: { include: { events: { orderBy: { createdAt: 'asc' } } } } },
    orderBy: { order: { createdAt: 'desc' } }, take: 100
  })
  res.json({ data: orders })
}))

sellerRouter.patch('/orders/:id/status', asyncHandler(async (req, res) => {
  const input = statusSchema.parse(req.body)
  const result = await withSerializable(async (tx) => {
    const sellerOrder = await tx.sellerOrder.findFirst({ where: { id: req.params.id, sellerId: req.user.id }, include: { order: true, shipment: true } })
    if (!sellerOrder) throw notFound('Seller order not found')
    const transitions = {
      PENDING: ['CONFIRMED', 'CANCELLED'],
      CONFIRMED: ['PROCESSING', 'CANCELLED'],
      PROCESSING: ['SHIPPED'],
      SHIPPED: ['IN_TRANSIT'],
      IN_TRANSIT: ['DELIVERED']
    }
    if (!(transitions[sellerOrder.status] || []).includes(input.status)) throw conflict(`Invalid seller-order transition: ${sellerOrder.status} -> ${input.status}`)

    const updated = await tx.sellerOrder.update({ where: { id: sellerOrder.id }, data: { status: input.status } })
    if (sellerOrder.shipment) {
      const shipmentStatus = input.status === 'SHIPPED' ? 'LABEL_CREATED'
        : input.status === 'IN_TRANSIT' ? 'IN_TRANSIT'
          : input.status === 'DELIVERED' ? 'DELIVERED'
            : input.status === 'CANCELLED' ? 'FAILED' : 'PENDING'
      await tx.shipment.update({
        where: { id: sellerOrder.shipment.id },
        data: {
          status: shipmentStatus,
          ...(input.carrier ? { carrier: input.carrier } : {}),
          ...(input.trackingNo ? { trackingNo: input.trackingNo } : {})
        }
      })
      await tx.shipmentEvent.create({ data: { shipmentId: sellerOrder.shipment.id, status: shipmentStatus, location: input.location, note: input.note } })
    }

    const siblings = await tx.sellerOrder.findMany({ where: { orderId: sellerOrder.orderId }, select: { status: true } })
    const statuses = siblings.map((item) => item.status)
    let parentStatus = 'PENDING'
    if (statuses.every((status) => status === 'CANCELLED')) parentStatus = 'CANCELLED'
    else if (statuses.every((status) => status === 'DELIVERED')) parentStatus = 'DELIVERED'
    else if (statuses.every((status) => ['SHIPPED', 'IN_TRANSIT', 'DELIVERED'].includes(status))) parentStatus = 'IN_TRANSIT'
    else if (statuses.every((status) => ['CONFIRMED', 'PROCESSING', 'SHIPPED', 'IN_TRANSIT', 'DELIVERED'].includes(status))) parentStatus = 'PROCESSING'
    await tx.order.update({ where: { id: sellerOrder.orderId }, data: { status: parentStatus } })
    await recordAudit(tx, { actorId: req.user.id, action: 'seller.order.status', entityType: 'SellerOrder', entityId: sellerOrder.id, before: { status: sellerOrder.status }, after: { status: input.status }, req })
    return tx.sellerOrder.findUnique({ where: { id: updated.id }, include: { order: true, store: true, items: true, shipment: { include: { events: { orderBy: { createdAt: 'asc' } } } } } })
  })
  res.json({ sellerOrder: result })
}))

// ---------------------------------------------------------------------------
// Platform administration: seller verification and product moderation
// ---------------------------------------------------------------------------
adminRouter.use(authenticate(), requireRole('ADMIN'))

adminRouter.get('/overview', asyncHandler(async (_req, res) => {
  const [users, sellers, storesPending, productsPending, orders, sellerOrders] = await Promise.all([
    prisma.user.count(),
    prisma.user.count({ where: { role: 'SELLER' } }),
    prisma.store.count({ where: { verified: false } }),
    prisma.product.count({ where: { status: 'PENDING_REVIEW', storeId: { not: null } } }),
    prisma.order.count(),
    prisma.sellerOrder.count()
  ])
  res.json({ users, sellers, storesPending, productsPending, orders, sellerOrders })
}))

adminRouter.patch('/stores/:id/verification', asyncHandler(async (req, res) => {
  const input = z.object({ verified: z.boolean() }).parse(req.body)
  const store = await prisma.store.update({ where: { id: req.params.id }, data: { verified: input.verified } })
  await recordAudit(prisma, { actorId: req.user.id, action: 'admin.store.verification', entityType: 'Store', entityId: store.id, after: { verified: store.verified }, req })
  res.json({ store })
}))

adminRouter.patch('/products/:id/moderation', asyncHandler(async (req, res) => {
  const input = z.object({ status: z.enum(['ACTIVE', 'INACTIVE', 'DRAFT', 'PENDING_REVIEW']), reason: z.string().trim().max(500).optional() }).parse(req.body)
  const before = await prisma.product.findUnique({ where: { id: req.params.id } })
  if (!before || !before.storeId) throw notFound('Marketplace product not found')
  const product = await prisma.product.update({ where: { id: before.id }, data: { status: input.status } })
  await recordAudit(prisma, { actorId: req.user.id, action: 'admin.product.moderation', entityType: 'Product', entityId: product.id, before: { status: before.status }, after: { status: product.status, reason: input.reason }, req })
  res.json({ product: { ...product, price: str(product.price) } })
}))

export const marketplacePublicRouter = publicRouter
export const marketplaceBuyerRouter = buyerRouter
export const marketplaceSellerRouter = sellerRouter
export const marketplaceAdminRouter = adminRouter
