// Wine Land - DEMO API. Same methods and JSON shapes as api.js, but runs in the browser
// with sample data, so the screens can be tried without the Java backend.
// The rules here copy the Java services (GST 3/23, 10c cash rounding, R18 check, PIN refunds).
window.KIWITILL_DEMO = true;
window.Api = (() => {
  const store = { name: 'Wine Land Liquor (demo store)', gstNumber: '123-456-789', address: '12 Sample Street, Auckland 1010' };
  const PIN = '1234';
  const FLOAT = 20000; // cents

  const seed = [
    ['9421000000011', 'Harbour Lager 12 x 330ml', 'Beer', 2699, 2399, 40, 10, true],
    ['9421000000028', 'Pacific Pale Ale 6 x 330ml', 'Beer', 1999, null, 24, 8, true],
    ['9421000000035', 'Hazy IPA 4 x 440ml', 'Beer', 2249, 1999, 6, 8, true],
    ['9421000000042', 'Marlborough Sauvignon Blanc 750ml', 'Wine', 1599, 1299, 36, 12, true],
    ['9421000000059', 'Central Otago Pinot Noir 750ml', 'Wine', 2999, 2699, 18, 6, true],
    ['9421000000066', "Hawke's Bay Rosé 750ml", 'Wine', 1749, null, 4, 6, true],
    ['9421000000073', 'Classic Vodka 1L', 'Spirits', 5499, 4999, 12, 4, true],
    ['9421000000080', 'London Dry Gin 700ml', 'Spirits', 6299, null, 9, 4, true],
    ['9421000000097', 'Single Malt Whisky 700ml', 'Spirits', 8999, 8499, 5, 3, true],
    ['9421000000103', 'Bourbon & Cola 10 x 250ml', 'RTD', 2899, 2599, 30, 10, true],
    ['9421000000110', 'Vodka Lime Soda 10 x 330ml', 'RTD', 2749, null, 22, 10, true],
    ['9421000000127', 'Salted Potato Chips 150g', 'Snacks', 349, null, 60, 15, false],
    ['9421000000134', 'Roasted Peanuts 200g', 'Snacks', 429, null, 35, 10, false],
    ['9421000000141', 'Sparkling Water 1.25L', 'Mixers', 239, null, 48, 12, false],
    ['9421000000158', 'Tonic Water 4 x 300ml', 'Mixers', 699, null, 20, 6, false],
    ['9421000000165', 'Ice Bag 5kg', 'Ice', 650, null, 25, 10, false],
  ];
  const products = seed.map(([barcode, name, category, price, member, stock, reorder, r18], i) =>
    ({ id: i + 1, barcode, name, category, price, member, stock, reorder, r18 }));
  const members = [
    { id: 1, name: 'Aroha Ngata', phone: '0211234567', email: 'aroha@example.com', points: 120 },
    { id: 2, name: 'James Wilson', phone: '0279876543', email: 'james@example.com', points: 45 },
  ];
  const sales = [];
  let nextSale = 1;

  // ---------- helpers (money is kept in whole cents) ----------
  const d = (cents) => cents / 100;
  const gstOf = (cents) => Math.round((cents * 3) / 23);
  const roundCash = (cents) => {
    const sign = cents < 0 ? -1 : 1, a = Math.abs(cents), r = a % 10;
    return sign * (r <= 5 ? a - r : a + 10 - r);
  };
  const ok = (v) => new Promise((res) => setTimeout(() => res(JSON.parse(JSON.stringify(v))), 120));
  const fail = (msg) => new Promise((_, rej) => setTimeout(() => rej(new Error(msg)), 120));
  const pad = (n) => String(n).padStart(2, '0');
  const stamp = (dt) => `${dt.getFullYear()}-${pad(dt.getMonth() + 1)}-${pad(dt.getDate())}T${pad(dt.getHours())}:${pad(dt.getMinutes())}:${pad(dt.getSeconds())}`;
  const findProduct = (id) => { const p = products.find((x) => x.id === Number(id)); if (!p) throw new Error('No product with id ' + id); return p; };
  const findMember = (id) => { const m = members.find((x) => x.id === Number(id)); if (!m) throw new Error('No member with id ' + id); return m; };
  const productJson = (p) => ({ id: p.id, barcode: p.barcode, name: p.name, category: p.category, price: d(p.price),
    memberPrice: p.member == null ? null : d(p.member), stockQty: p.stock, reorderLevel: p.reorder, r18: p.r18, lowStock: p.stock <= p.reorder });
  const merge = (lines) => { const m = new Map(); for (const l of lines || []) m.set(Number(l.productId), (m.get(Number(l.productId)) || 0) + Number(l.qty)); return m; };

  function price(lines, memberId, method) {
    const isMember = memberId != null && !!findMember(memberId);
    const out = []; let total = 0, savings = 0, r18 = false;
    for (const [id, qty] of merge(lines)) {
      if (!(qty >= 1)) throw new Error('qty: must be greater than or equal to 1');
      const p = findProduct(id);
      const unit = isMember && p.member != null ? p.member : p.price;
      out.push({ productId: p.id, name: p.name, qty, unitPrice: unit, lineTotal: unit * qty, r18: p.r18 });
      total += unit * qty; savings += (p.price - unit) * qty; r18 = r18 || p.r18;
    }
    if (!out.length) throw new Error('lines: must not be empty');
    const gst = gstOf(total);
    const rounding = method === 'CASH' ? roundCash(total) - total : 0;
    return { lines: out, total, gst, exclGst: total - gst, memberSavings: savings, rounding, amountDue: total + rounding, containsR18: r18, taxInvoice: total > 20000 };
  }
  const quoteJson = (q) => ({ ...q, lines: q.lines.map((l) => ({ ...l, unitPrice: d(l.unitPrice), lineTotal: d(l.lineTotal) })),
    total: d(q.total), gst: d(q.gst), exclGst: d(q.exclGst), memberSavings: d(q.memberSavings), rounding: d(q.rounding), amountDue: d(q.amountDue) });

  function receipt(s) {
    const m = s.memberId ? findMember(s.memberId) : null;
    return {
      receiptNo: s.receiptNo, type: s.type, createdAt: stamp(s.createdAt), paymentMethod: s.method,
      lines: s.lines.map((l) => ({ productId: l.productId, name: l.name, qty: l.qty, unitPrice: d(l.unitPrice), lineTotal: d(l.lineTotal), r18: l.r18, refundedQty: l.refundedQty || 0 })),
      total: d(s.total), gst: d(s.gst), exclGst: d(s.total - s.gst), memberSavings: d(s.memberSavings || 0), rounding: d(s.rounding),
      amountPaid: d(s.amountPaid), tendered: s.tendered == null ? null : d(s.tendered), change: s.change == null ? null : d(s.change),
      authCode: s.authCode || null, ageVerified: !!s.ageVerified, memberName: m ? m.name : null, pointsEarned: s.pointsEarned || 0,
      memberPoints: m ? m.points : null, taxInvoice: s.total > 20000, buyerName: s.buyerName || null, buyerIdentifier: s.buyerIdentifier || null,
      originalReceiptNo: s.originalReceiptNo || null, refundReason: s.refundReason || null, store,
    };
  }

  function doCheckout(req, createdAt = new Date()) {
    const q = price(req.lines, req.memberId, req.paymentMethod);
    if (q.containsR18 && !req.ageVerified) throw new Error('ID check needed: this sale has R18 items. Confirm the customer is 18 or over.');
    for (const l of q.lines) { const p = findProduct(l.productId); if (p.stock < l.qty) throw new Error(`Not enough stock for ${p.name} (${p.stock} left)`); }
    const s = { type: 'SALE', method: req.paymentMethod, createdAt, lines: q.lines.map((l) => ({ ...l, refundedQty: 0 })),
      total: q.total, gst: q.gst, memberSavings: q.memberSavings, rounding: q.rounding, amountPaid: q.amountDue, ageVerified: !!req.ageVerified,
      buyerName: (req.buyerName || '').trim(), buyerIdentifier: (req.buyerIdentifier || '').trim() };
    if (req.paymentMethod === 'CASH') {
      const tendered = Math.round(Number(req.cashTendered) * 100);
      if (!(tendered >= q.amountDue)) throw new Error('Cash tendered must be at least $' + d(q.amountDue).toFixed(2));
      s.tendered = tendered; s.change = tendered - q.amountDue;
    } else {
      if (req.simulateDecline) throw new Error('DECLINED - insufficient funds (simulated)');
      s.authCode = String(Math.floor(Math.random() * 1e6)).padStart(6, '0');
    }
    for (const l of q.lines) findProduct(l.productId).stock -= l.qty;
    if (req.memberId != null) { const m = findMember(req.memberId); s.memberId = m.id; s.pointsEarned = Math.floor(q.total / 100); m.points += s.pointsEarned; }
    s.receiptNo = 'KT-' + String(nextSale++).padStart(6, '0');
    sales.push(s);
    return s;
  }

  function doRefund(receiptNo, req) {
    if (req.managerPin !== PIN) throw new Error('Manager PIN is incorrect');
    const orig = sales.find((s) => s.receiptNo === receiptNo);
    if (!orig) throw new Error('No receipt ' + receiptNo);
    if (orig.type !== 'SALE') throw new Error('Only sale receipts can be refunded');
    const lines = []; let total = 0;
    const wanted = merge(req.lines);
    for (const [id, qty] of wanted) {
      const sold = orig.lines.find((l) => l.productId === id);
      if (!sold) throw new Error('That item is not on receipt ' + receiptNo);
      if (qty > sold.qty - sold.refundedQty) throw new Error(`Only ${sold.qty - sold.refundedQty} x ${sold.name} can still be refunded`);
    }
    for (const [id, qty] of wanted) {
      const sold = orig.lines.find((l) => l.productId === id);
      sold.refundedQty += qty;
      lines.push({ productId: id, name: sold.name, qty, unitPrice: sold.unitPrice, lineTotal: sold.unitPrice * qty, r18: sold.r18 });
      total += sold.unitPrice * qty;
      findProduct(id).stock += qty;
    }
    const rounding = orig.method === 'CASH' ? roundCash(total) - total : 0;
    const r = { type: 'REFUND', method: orig.method, createdAt: new Date(), lines, total, gst: gstOf(total), rounding, amountPaid: total + rounding,
      originalReceiptNo: receiptNo, refundReason: req.reason || 'Customer return' };
    if (orig.memberId) { const m = findMember(orig.memberId); const pts = Math.floor(total / 100); m.points = Math.max(0, m.points - pts); r.memberId = m.id; r.pointsEarned = -pts; }
    r.receiptNo = 'RF-' + String(nextSale++).padStart(6, '0');
    sales.push(r);
    return r;
  }

  // A few earlier sales today, so Refunds and End of day have something to show.
  (() => {
    // spread across the part of today that has already passed, so they always count as "today"
    const now = new Date();
    const start = new Date(now); start.setHours(0, 0, 0, 0);
    const early = [0.3, 0.55, 0.8].map((f) => new Date(start.getTime() + (now - start) * f));
    doCheckout({ lines: [{ productId: 1, qty: 1 }, { productId: 16, qty: 1 }], paymentMethod: 'CASH', cashTendered: 50, ageVerified: true }, early[0]);
    doCheckout({ lines: [{ productId: 4, qty: 2 }, { productId: 12, qty: 2 }], memberId: 1, paymentMethod: 'EFTPOS', ageVerified: true }, early[1]);
    doCheckout({ lines: [{ productId: 9, qty: 1 }, { productId: 15, qty: 1 }], paymentMethod: 'EFTPOS', ageVerified: true }, early[2]);
  })();

  const guard = (fn) => { try { return ok(fn()); } catch (e) { return fail(e.message); } };

  return {
    store: () => ok(store),
    products: (q = '') => guard(() => {
      const s = q.trim().toLowerCase();
      return products.filter((p) => !s || p.name.toLowerCase().includes(s) || p.barcode.startsWith(s) || p.category.toLowerCase() === s)
        .sort((a, b) => a.category.localeCompare(b.category) || a.name.localeCompare(b.name)).map(productJson);
    }),
    byBarcode: (code) => guard(() => { const p = products.find((x) => x.barcode === code); if (!p) throw new Error('No product with barcode ' + code); return productJson(p); }),
    adjustStock: (id, body) => guard(() => {
      const p = findProduct(id); const n = p.stock + Number(body.delta);
      if (n < 0) throw new Error(`Stock can't go below zero (${p.stock} on hand)`);
      p.stock = n; return productJson(p);
    }),
    quote: (body) => guard(() => quoteJson(price(body.lines, body.memberId, body.paymentMethod))),
    checkout: (body) => guard(() => receipt(doCheckout(body))),
    recentSales: (limit = 10) => guard(() => sales.slice().sort((a, b) => b.createdAt - a.createdAt).slice(0, limit).map(receipt)),
    sale: (no) => guard(() => { const s = sales.find((x) => x.receiptNo === no); if (!s) throw new Error('No receipt ' + no); return receipt(s); }),
    refund: (no, body) => guard(() => receipt(doRefund(no, body))),
    members: (q = '') => guard(() => { const s = q.trim().toLowerCase(); return members.filter((m) => !s || m.phone.includes(s) || m.name.toLowerCase().includes(s)); }),
    addMember: (body) => guard(() => {
      if (!body.name || !body.name.trim()) throw new Error('name: must not be blank');
      if (!/^0\d{7,10}$/.test(body.phone || '')) throw new Error('phone: use an NZ phone number, e.g. 0211234567');
      if (members.some((m) => m.phone === body.phone)) throw new Error(`A member with phone ${body.phone} already exists`);
      const m = { id: members.length + 1, name: body.name.trim(), phone: body.phone, email: body.email || null, points: 0 };
      members.push(m); return m;
    }),
    endOfDay: (date) => guard(() => {
      const t = new Date(); const today = `${t.getFullYear()}-${pad(t.getMonth() + 1)}-${pad(t.getDate())}`;
      const day = date || today;
      const list = sales.filter((s) => stamp(s.createdAt).slice(0, 10) === day);
      const r = { saleCount: 0, refundCount: 0, itemsSold: 0, gross: 0, refunds: 0, gst: 0, eftpos: 0, cashSales: 0, cashRefunds: 0, rounding: 0, savings: 0 };
      for (const s of list) {
        const cash = s.method === 'CASH';
        if (s.type === 'SALE') {
          r.saleCount++; r.itemsSold += s.lines.reduce((n, l) => n + l.qty, 0); r.gross += s.total; r.gst += s.gst; r.savings += s.memberSavings || 0; r.rounding += s.rounding;
          if (cash) r.cashSales += s.amountPaid; else r.eftpos += s.amountPaid;
        } else {
          r.refundCount++; r.refunds += s.total; r.gst -= s.gst; r.rounding -= s.rounding;
          if (cash) r.cashRefunds += s.amountPaid; else r.eftpos -= s.amountPaid;
        }
      }
      return { date: day, saleCount: r.saleCount, refundCount: r.refundCount, itemsSold: r.itemsSold, grossSales: d(r.gross), refunds: d(r.refunds),
        netSales: d(r.gross - r.refunds), gstCollected: d(r.gst), eftposTotal: d(r.eftpos), cashSales: d(r.cashSales), cashRefunds: d(r.cashRefunds),
        cashFloat: d(FLOAT), expectedCash: d(FLOAT + r.cashSales - r.cashRefunds), roundingTotal: d(r.rounding), memberSavings: d(r.savings) };
    }),
  };
})();
