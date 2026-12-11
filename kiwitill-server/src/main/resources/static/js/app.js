// Wine Land - till screens. Plain JavaScript, no build step.
// All data comes through window.Api (api.js = real backend, mock-api.js = demo).
{
  // ---------------------------------------------------------------- helpers
  const $ = (sel, el = document) => el.querySelector(sel);
  const esc = (s) => String(s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const money = (n) => (Number(n) < 0 ? '-$' : '$') + Math.abs(Number(n)).toFixed(2);
  const signed = (n) => (Number(n) > 0 ? '+' : '') + money(n);
  const cents = (n) => Math.round(Number(n) * 100);
  const pad = (n) => String(n).padStart(2, '0');
  const todayStr = () => { const t = new Date(); return `${t.getFullYear()}-${pad(t.getMonth() + 1)}-${pad(t.getDate())}`; };
  const fmtTime = (iso) => { const [d, t] = String(iso).split('T'); const [y, m, dd] = d.split('-'); return `${dd}/${m}/${y} ${String(t || '').slice(0, 5)}`; };
  const DEMO = !!window.KIWITILL_DEMO;

  let toastTimer;
  function toast(msg, bad = false) {
    const t = $('#toast');
    t.textContent = msg;
    t.className = 'toast' + (bad ? ' bad' : '');
    t.hidden = false;
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => { t.hidden = true; }, bad ? 4500 : 2500);
  }

  // ---------------------------------------------------------------- modal
  let onModalClose = null;
  function openModal(html, onClose) {
    $('#modal').innerHTML = html;
    $('#overlay').hidden = false;
    onModalClose = onClose || null;
    const first = $('#modal [autofocus]') || $('#modal button, #modal input');
    if (first) first.focus();
  }
  function closeModal() {
    $('#overlay').hidden = true;
    $('#modal').innerHTML = '';
    $('#modal').onclick = null;
    const cb = onModalClose; onModalClose = null;
    if (cb) cb();
  }
  document.addEventListener('keydown', (e) => { if (e.key === 'Escape' && !$('#overlay').hidden && !$('#modal [data-busy]')) closeModal(); });

  // ---------------------------------------------------------------- state
  const state = {
    store: null,
    products: [],
    category: 'All',
    search: '',
    cart: [],           // [{ product, qty }]
    member: null,
    ageVerified: false, // set once per sale when the cashier confirms ID
    quote: null,
    quoteSeq: 0,
  };

  // ---------------------------------------------------------------- tabs (hash routing)
  const TABS = ['checkout', 'refunds', 'inventory', 'members', 'end-of-day'];
  function showTab() {
    const tab = TABS.includes(location.hash.slice(1)) ? location.hash.slice(1) : 'checkout';
    for (const t of TABS) {
      $('#view-' + t).hidden = t !== tab;
      const a = document.querySelector(`.tabs a[data-tab="${t}"]`);
      if (t === tab) a.setAttribute('aria-current', 'page'); else a.removeAttribute('aria-current');
    }
    if (tab === 'checkout') { loadProducts(); setTimeout(() => $('#scan').focus(), 0); }
    if (tab === 'refunds') loadRecent();
    if (tab === 'inventory') renderInventory();
    if (tab === 'members') loadMembers();
    if (tab === 'end-of-day') loadEndOfDay();
  }
  window.addEventListener('hashchange', showTab);

  // =====================================================================
  // 1. CHECKOUT
  // =====================================================================
  async function loadProducts() {
    try {
      state.products = await Api.products();
      renderCategories();
      renderGrid();
    } catch (e) { toast(e.message, true); }
  }

  function renderCategories() {
    const cats = ['All', ...new Set(state.products.map((p) => p.category))];
    $('#cats').innerHTML = cats.map((c) =>
      `<button type="button" class="chip" data-cat="${esc(c)}" aria-pressed="${c === state.category}">${esc(c)}</button>`).join('');
  }

  const inCart = (id) => state.cart.find((l) => l.product.id === id)?.qty || 0;

  function renderGrid() {
    const s = state.search.trim().toLowerCase();
    const list = state.products.filter((p) =>
      (state.category === 'All' || p.category === state.category) &&
      (!s || p.name.toLowerCase().includes(s) || p.barcode.startsWith(s)));
    $('#grid').innerHTML = list.length ? list.map((p) => {
      const left = p.stockQty - inCart(p.id);
      return `<button type="button" class="tile" data-id="${p.id}" ${left <= 0 ? 'disabled' : ''}>
        <span class="nm">${esc(p.name)}</span>
        <span class="meta">${p.r18 ? '<span class="tag">R18</span>' : ''}
          ${p.memberPrice != null ? `<span class="mp">Member ${money(p.memberPrice)}</span>` : ''}
          <span>${left <= 0 ? 'Out of stock' : left + ' left'}</span></span>
        <span class="pr">${money(p.price)}</span>
      </button>`;
    }).join('') : '<p class="empty">No products match. Try another name or barcode.</p>';
  }

  $('#cats').addEventListener('click', (e) => {
    const b = e.target.closest('[data-cat]'); if (!b) return;
    state.category = b.dataset.cat; renderCategories(); renderGrid();
  });
  $('#grid').addEventListener('click', (e) => {
    const b = e.target.closest('.tile'); if (!b) return;
    addToCart(state.products.find((p) => p.id === Number(b.dataset.id)));
  });
  $('#scan').addEventListener('input', (e) => { state.search = e.target.value; renderGrid(); });

  // Enter in the scan box: a barcode adds straight away; a search adds if only one product matches.
  $('#scanForm').addEventListener('submit', async (e) => {
    e.preventDefault();
    const v = $('#scan').value.trim();
    if (!v) return;
    let product = null;
    if (/^\d{8,14}$/.test(v)) {
      try { product = await Api.byBarcode(v); } catch (err) { toast(err.message, true); return; }
    } else {
      const s = v.toLowerCase();
      const matches = state.products.filter((p) => p.name.toLowerCase().includes(s));
      if (matches.length !== 1) { toast(matches.length ? `${matches.length} products match - tap one` : 'No product found', !matches.length); return; }
      product = matches[0];
    }
    $('#scan').value = ''; state.search = '';
    addToCart(product);
  });

  function addToCart(product) {
    if (!product) return;
    if (product.r18 && !state.ageVerified) { askForId(product); return; }
    if (inCart(product.id) >= product.stockQty) { toast(`Only ${product.stockQty} of ${product.name} in stock`, true); return; }
    const line = state.cart.find((l) => l.product.id === product.id);
    if (line) line.qty++; else state.cart.push({ product, qty: 1 });
    cartChanged();
  }

  // R18 check: the first alcohol item in a sale asks the cashier to confirm ID.
  function askForId(product) {
    openModal(`
      <div class="alert"><h2 id="modalTitle">R18: check ID</h2>
        It's illegal to sell alcohol to anyone under 18. Store policy: ask for ID if the customer looks under 25.</div>
      <p style="margin:0">Accepted ID: NZ driver licence, passport, or Kiwi Access card.<br>Item: <b>${esc(product.name)}</b></p>
      <div class="row">
        <button class="btn danger" type="button" id="idNo">No valid ID: refuse</button>
        <button class="btn primary" type="button" id="idYes" autofocus>ID checked: 18 or over</button>
      </div>`);
    $('#idYes').onclick = () => { state.ageVerified = true; closeModal(); addToCart(product); toast('ID check recorded for this sale'); };
    $('#idNo').onclick = () => { closeModal(); toast('Sale of R18 item refused', true); };
  }

  function setQty(id, qty) {
    const line = state.cart.find((l) => l.product.id === id); if (!line) return;
    if (qty > line.product.stockQty) { toast(`Only ${line.product.stockQty} in stock`, true); return; }
    if (qty <= 0) state.cart = state.cart.filter((l) => l !== line); else line.qty = qty;
    cartChanged();
  }
  $('#cart').addEventListener('click', (e) => {
    const b = e.target.closest('button[data-act]'); if (!b) return;
    const id = Number(b.dataset.id); const line = state.cart.find((l) => l.product.id === id);
    if (b.dataset.act === 'inc') setQty(id, line.qty + 1);
    if (b.dataset.act === 'dec') setQty(id, line.qty - 1);
    if (b.dataset.act === 'rm') setQty(id, 0);
  });

  function resetSale() {
    state.cart = []; state.member = null; state.ageVerified = false; state.quote = null;
    cartChanged();
  }
  $('#voidSale').addEventListener('click', () => {
    if (!state.cart.length) return;
    resetSale(); toast('Sale voided');
  });

  const cartLines = () => state.cart.map((l) => ({ productId: l.product.id, qty: l.qty }));

  // Every change re-prices the cart on the server (member prices, GST), so the rules live in one place.
  async function cartChanged() {
    renderGrid();
    renderCart();
    const seq = ++state.quoteSeq;
    if (!state.cart.length) { state.quote = null; renderCart(); return; }
    try {
      const q = await Api.quote({ lines: cartLines(), memberId: state.member?.id ?? null, paymentMethod: 'EFTPOS' });
      if (seq === state.quoteSeq) { state.quote = q; renderCart(); }
    } catch (e) { toast(e.message, true); }
  }

  function renderCart() {
    const q = state.quote;
    const priced = (id) => q?.lines.find((l) => l.productId === id);
    $('#cart').innerHTML = state.cart.length ? state.cart.map(({ product: p, qty }) => {
      const ql = priced(p.id);
      const unit = ql ? ql.unitPrice : p.price;
      const memberDeal = ql && ql.unitPrice < p.price;
      return `<li>
        <span class="ln">${esc(p.name)} ${p.r18 ? '<span class="tag">R18</span>' : ''}</span>
        <span class="lt">${money(unit * qty)}</span>
        <span class="sub">${qty} × ${money(unit)}${memberDeal ? ' · member price' : ''}</span>
        <span class="qty">
          <button type="button" data-act="dec" data-id="${p.id}" aria-label="One less ${esc(p.name)}">−</button>
          <span>${qty}</span>
          <button type="button" data-act="inc" data-id="${p.id}" aria-label="One more ${esc(p.name)}">+</button>
          <button type="button" class="rm" data-act="rm" data-id="${p.id}">Remove</button>
        </span></li>`;
    }).join('') : '<li class="empty" style="display:block">Scan or tap a product to start a sale.</li>';

    const items = state.cart.reduce((n, l) => n + l.qty, 0);
    const total = q ? q.total : 0;
    $('#totals').innerHTML = `
      <dt>Items</dt><dd>${items}</dd>
      ${q && q.memberSavings > 0 ? `<dt>Member savings</dt><dd class="save">−${money(q.memberSavings)}</dd>` : ''}
      <dt>GST included (15%)</dt><dd>${money(q ? q.gst : 0)}</dd>
      <dt style="align-self:end">Total</dt><dd class="grand">${money(total)}</dd>`;

    const notes = [];
    if (state.ageVerified) notes.push('<div class="notice">ID checked for R18 items in this sale.</div>');
    if (q && q.taxInvoice) notes.push('<div class="notice warn">Over $200: the receipt will print as a tax invoice.</div>');
    $('#saleNotices').innerHTML = notes.join('');
    $('#payCash').disabled = $('#payEftpos').disabled = !state.cart.length || !q;
    renderMemberBar();
  }

  // ---- loyalty member on the sale
  let memberBarKey = null; // only redraw when the member changes, so typing isn't wiped
  function renderMemberBar() {
    const m = state.member;
    const key = m ? `${m.id}:${m.points}` : 'none';
    if (key === memberBarKey) return;
    memberBarKey = key;
    $('#memberBar').innerHTML = m
      ? `<span class="who"><b>${esc(m.name)}</b>${m.points} points · member prices on</span>
         <button class="btn small" type="button" id="memberRemove">Remove</button>`
      : `<label class="sr" for="memberPhone">Member phone</label>
         <input id="memberPhone" inputmode="tel" placeholder="Member phone or name" autocomplete="off">
         <button class="btn small" type="button" id="memberFind">Add member</button>`;
  }
  $('#memberBar').addEventListener('click', async (e) => {
    if (e.target.id === 'memberRemove') { state.member = null; cartChanged(); return; }
    if (e.target.id === 'memberFind') findMemberForSale();
  });
  $('#memberBar').addEventListener('keydown', (e) => { if (e.target.id === 'memberPhone' && e.key === 'Enter') findMemberForSale(); });
  async function findMemberForSale() {
    const q = $('#memberPhone').value.trim(); if (!q) return;
    try {
      const found = await Api.members(q);
      if (found.length === 1) { attachMember(found[0]); return; }
      if (!found.length) { toast('No member found. Sign them up in Members.', true); return; }
      openModal(`<h2 id="modalTitle">Choose member</h2>
        <div>${found.map((m) => `<button class="list-btn" type="button" data-mid="${m.id}"><span><b>${esc(m.name)}</b> ${esc(m.phone)}</span><span>${m.points} pts</span></button>`).join('')}</div>
        <button class="btn" type="button" id="mClose">Cancel</button>`);
      $('#modal').onclick = (ev) => {
        const b = ev.target.closest('[data-mid]');
        if (b) { const m = found.find((x) => x.id === Number(b.dataset.mid)); closeModal(); attachMember(m); }
        if (ev.target.id === 'mClose') closeModal();
      };
    } catch (err) { toast(err.message, true); }
  }
  function attachMember(m) { state.member = m; toast(`${m.name} added to the sale`); cartChanged(); }

  // ---- payment
  $('#payCash').addEventListener('click', () => openPayment('CASH'));
  $('#payEftpos').addEventListener('click', () => openPayment('EFTPOS'));

  async function openPayment(method) {
    let q;
    try { q = await Api.quote({ lines: cartLines(), memberId: state.member?.id ?? null, paymentMethod: method }); }
    catch (e) { toast(e.message, true); return; }

    const buyer = q.taxInvoice ? `
      <details class="buyer" ${q.total > 1000 ? 'open' : ''}>
        <summary>Tax invoice: buyer details${q.total > 1000 ? ' (needed over $1,000)' : ' (optional)'}</summary>
        <label class="field">Buyer name <input id="buyerName" autocomplete="off"></label>
        <label class="field">Buyer identifier (address, phone, email, NZBN or GST no.) <input id="buyerId" autocomplete="off"></label>
      </details>` : '';

    const due = `<dl class="due">
        <dt>Total</dt><dd>${money(q.total)}</dd>
        ${method === 'CASH' && q.rounding != 0 ? `<dt>Cash rounding</dt><dd>${signed(q.rounding)}</dd>` : ''}
        <dt style="align-self:end">To pay</dt><dd class="big">${money(q.amountDue)}</dd>
      </dl>`;

    if (method === 'CASH') {
      const notes = [5, 10, 20, 50, 100].filter((n) => n >= q.amountDue).slice(0, 3);
      openModal(`<h2 id="modalTitle">Cash payment</h2>${due}
        <div class="quick">
          <button class="btn" type="button" data-t="${q.amountDue}">Exact</button>
          ${notes.map((n) => `<button class="btn" type="button" data-t="${n}">$${n}</button>`).join('')}
        </div>
        <label class="field">Cash received <input id="tendered" inputmode="decimal" placeholder="0.00" autofocus></label>
        <div class="change short" id="changeBox">Enter cash received</div>
        ${buyer}
        <p class="error" id="payErr" hidden></p>
        <div class="row"><button class="btn" type="button" id="payBack">Back</button>
          <button class="btn primary" type="button" id="payGo" disabled>Complete sale</button></div>`);

      const update = () => {
        const t = cents($('#tendered').value || 0), dueC = cents(q.amountDue);
        const okAmt = $('#tendered').value.trim() !== '' && t >= dueC;
        $('#payGo').disabled = !okAmt;
        const box = $('#changeBox');
        if (!$('#tendered').value.trim()) { box.className = 'change short'; box.textContent = 'Enter cash received'; }
        else if (!okAmt) { box.className = 'change short'; box.textContent = `Still owing ${money((dueC - t) / 100)}`; }
        else { box.className = 'change'; box.innerHTML = `<span>Change</span><span>${money((t - dueC) / 100)}</span>`; }
      };
      $('#tendered').addEventListener('input', update);
      $('#tendered').addEventListener('keydown', (e) => { if (e.key === 'Enter' && !$('#payGo').disabled) $('#payGo').click(); });
      $('#modal').querySelectorAll('[data-t]').forEach((b) => b.onclick = () => { $('#tendered').value = Number(b.dataset.t).toFixed(2); update(); });
      $('#payBack').onclick = closeModal;
      $('#payGo').onclick = () => complete({ paymentMethod: 'CASH', cashTendered: Number($('#tendered').value) });
    } else {
      openModal(`<h2 id="modalTitle">EFTPOS payment</h2>${due}
        <div class="terminal" id="terminal">Ready to send to the terminal</div>
        ${DEMO ? '<label class="check"><input type="checkbox" id="decline"> Test a declined card</label>' : '<label class="check"><input type="checkbox" id="decline"> Simulate a declined card (testing)</label>'}
        ${buyer}
        <p class="error" id="payErr" hidden></p>
        <div class="row"><button class="btn" type="button" id="payBack">Back</button>
          <button class="btn primary" type="button" id="payGo" autofocus>Send to terminal</button></div>`);
      $('#payBack').onclick = closeModal;
      $('#payGo').onclick = async () => {
        $('#payGo').disabled = true;
        $('#terminal').innerHTML = '<span class="spin"></span>Customer to present card…';
        await new Promise((r) => setTimeout(r, 900));
        complete({ paymentMethod: 'EFTPOS', simulateDecline: $('#decline').checked });
      };
    }
  }

  async function complete(pay) {
    const go = $('#payGo');
    go.disabled = true; go.setAttribute('data-busy', '');
    $('#payErr').hidden = true;
    try {
      const receipt = await Api.checkout({
        lines: cartLines(),
        memberId: state.member?.id ?? null,
        ageVerified: state.ageVerified,
        buyerName: $('#buyerName')?.value || null,
        buyerIdentifier: $('#buyerId')?.value || null,
        ...pay,
      });
      resetSale();
      loadProducts();
      showReceipt(receipt);
    } catch (e) {
      $('#payErr').textContent = e.message; $('#payErr').hidden = false;
      if ($('#terminal')) $('#terminal').textContent = 'Payment not completed. Try again or take cash.';
      go.disabled = false; go.removeAttribute('data-busy');
    }
  }

  // ---- receipt
  function receiptText(r) {
    const w = 34, line = (l, rgt) => l + ' '.repeat(Math.max(1, w - l.length - rgt.length)) + rgt;
    const out = [r.store.name, r.store.address, 'GST No. ' + r.store.gstNumber, '',
      r.type === 'REFUND' ? 'REFUND' : r.taxInvoice ? 'TAX INVOICE' : 'RECEIPT', r.receiptNo + '  ' + fmtTime(r.createdAt), ''];
    r.lines.forEach((l) => { out.push(l.name); out.push(line(`  ${l.qty} x ${money(l.unitPrice)}`, money(l.lineTotal))); });
    out.push('', line('TOTAL incl GST', money(r.total)), line('GST 15% included', money(r.gst)));
    if (Number(r.rounding)) out.push(line('Cash rounding', signed(r.rounding)));
    out.push(line(r.type === 'REFUND' ? 'Refunded ' + r.paymentMethod : 'Paid ' + r.paymentMethod, money(r.amountPaid)));
    if (r.change != null) out.push(line('Change', money(r.change)));
    out.push('', 'Thank you - Kia ora');
    return out.join('\n');
  }

  function showReceipt(r) {
    const refund = r.type === 'REFUND';
    const title = refund ? 'REFUND' : r.taxInvoice ? 'TAX INVOICE' : 'RECEIPT';
    openModal(`<h2 id="modalTitle" class="sr">${title} ${esc(r.receiptNo)}</h2>
      <div class="paper">
        <div class="c"><b>${esc(r.store.name)}</b><br>${esc(r.store.address)}<br>GST No. ${esc(r.store.gstNumber)}</div>
        <div class="c ttl">${title}</div>
        <div class="r sm"><span>${esc(r.receiptNo)}</span><span>${fmtTime(r.createdAt)}</span></div>
        ${refund ? `<div class="sm">For receipt ${esc(r.originalReceiptNo)} · ${esc(r.refundReason)}</div>` : ''}
        <hr>
        ${r.lines.map((l) => `<div>${esc(l.name)}</div><div class="r"><span>&nbsp;&nbsp;${l.qty} x ${money(l.unitPrice)}</span><span>${money(l.lineTotal)}</span></div>`).join('')}
        <hr>
        ${Number(r.memberSavings) > 0 ? `<div class="r"><span>Member savings</span><span>${money(r.memberSavings)}</span></div>` : ''}
        <div class="r tot"><span>TOTAL incl GST</span><span>${money(r.total)}</span></div>
        <div class="r"><span>GST 15% included</span><span>${money(r.gst)}</span></div>
        ${r.taxInvoice ? `<div class="r"><span>Total excl GST</span><span>${money(r.exclGst)}</span></div>` : ''}
        ${Number(r.rounding) ? `<div class="r"><span>Cash rounding</span><span>${signed(r.rounding)}</span></div>` : ''}
        <hr>
        <div class="r"><span>${refund ? 'Refunded' : 'Paid'} ${esc(r.paymentMethod)}</span><span>${money(r.amountPaid)}</span></div>
        ${r.tendered != null ? `<div class="r"><span>Cash received</span><span>${money(r.tendered)}</span></div><div class="r"><span>Change</span><span>${money(r.change)}</span></div>` : ''}
        ${r.authCode ? `<div class="r sm"><span>EFTPOS approved</span><span>Auth ${esc(r.authCode)}</span></div>` : ''}
        ${r.buyerName ? `<hr><div class="sm">Buyer: ${esc(r.buyerName)}<br>${esc(r.buyerIdentifier || '')}</div>` : ''}
        ${r.memberName ? `<hr><div class="sm">Member: ${esc(r.memberName)}<br>Points ${r.pointsEarned >= 0 ? 'earned' : 'reversed'}: ${Math.abs(r.pointsEarned)} · Balance: ${r.memberPoints}</div>` : ''}
        ${r.ageVerified ? '<div class="sm">R18 ID checked</div>' : ''}
        <hr><div class="c">Thank you · Kia ora</div>
      </div>
      <div class="row">
        <button class="btn" type="button" id="rcCopy">Copy receipt</button>
        ${DEMO ? '' : '<button class="btn" type="button" id="rcPrint">Print</button>'}
        <button class="btn primary" type="button" id="rcDone" autofocus>${refund ? 'Done' : 'New sale'}</button>
      </div>`, () => { if (location.hash.slice(1) !== 'refunds') $('#scan').focus(); });
    $('#rcDone').onclick = closeModal;
    $('#rcCopy').onclick = async () => {
      try { await navigator.clipboard.writeText(receiptText(r)); toast('Receipt copied'); }
      catch { toast('Copy is not available here', true); }
    };
    if ($('#rcPrint')) $('#rcPrint').onclick = () => window.print();
  }

  // =====================================================================
  // 2. REFUNDS
  // =====================================================================
  let refundSale = null;

  async function loadRecent() {
    try {
      const list = await Api.recentSales(12);
      $('#recent').innerHTML = list.length ? list.map((s) => `
        <button class="list-btn" type="button" data-rn="${esc(s.receiptNo)}" aria-current="${refundSale?.receiptNo === s.receiptNo}">
          <span><b>${esc(s.receiptNo)}</b> ${s.type === 'REFUND' ? '<span class="tag soft">Refund</span>' : ''}<br><small>${fmtTime(s.createdAt)} · ${esc(s.paymentMethod)}</small></span>
          <span class="num">${s.type === 'REFUND' ? '−' : ''}${money(s.total)}</span>
        </button>`).join('') : '<p class="empty">No sales yet today.</p>';
    } catch (e) { toast(e.message, true); }
  }
  $('#recent').addEventListener('click', (e) => { const b = e.target.closest('[data-rn]'); if (b) openRefund(b.dataset.rn); });
  $('#findReceipt').addEventListener('submit', (e) => { e.preventDefault(); const v = $('#receiptNo').value.trim().toUpperCase(); if (v) openRefund(v); });

  async function openRefund(receiptNo) {
    try { refundSale = await Api.sale(receiptNo); } catch (e) { toast(e.message, true); return; }
    loadRecent();
    const s = refundSale;
    if (s.type !== 'SALE') {
      $('#refundPanel').innerHTML = `<p class="empty">${esc(s.receiptNo)} is a refund, not a sale. Choose the original sale receipt.</p>`;
      return;
    }
    const lines = s.lines.map((l) => ({ ...l, left: l.qty - l.refundedQty, pick: 0 }));
    const render = () => {
      const totalC = lines.reduce((n, l) => n + cents(l.unitPrice) * l.pick, 0);
      $('#refundPanel').innerHTML = `
        <div class="cart-head"><h3 style="font-size:18px">${esc(s.receiptNo)}</h3><span class="fine" style="margin:0">${fmtTime(s.createdAt)} · paid ${esc(s.paymentMethod)}</span></div>
        <ol class="cart">${lines.map((l, i) => `<li>
          <span class="ln">${esc(l.name)}</span><span class="lt">${money(l.unitPrice)} each</span>
          <span class="sub">Bought ${l.qty}${l.refundedQty ? ` · ${l.refundedQty} already refunded` : ''}</span>
          <span class="qty">${l.left ? `<button type="button" data-i="${i}" data-d="-1" aria-label="Refund one less">−</button><span>${l.pick}</span>
            <button type="button" data-i="${i}" data-d="1" aria-label="Refund one more">+</button>` : '<span class="fine" style="margin:0">Fully refunded</span>'}</span></li>`).join('')}</ol>
        <div class="form" style="margin-top:12px">
          <label class="field">Reason <select id="rfReason"><option>Customer return</option><option>Damaged or faulty</option><option>Wrong item sold</option><option>Price error</option></select></label>
          <label class="field">Manager PIN <input id="rfPin" type="password" inputmode="numeric" autocomplete="off" placeholder="${DEMO ? 'Demo PIN: 1234' : 'PIN'}"></label>
          <dl class="totals"><dt>Refund total</dt><dd class="grand">${money(totalC / 100)}</dd></dl>
          ${s.paymentMethod === 'CASH' ? '<p class="fine" style="margin:0">Cash refunds round to the nearest 10c.</p>' : '<p class="fine" style="margin:0">Refund goes back to the customer\'s card.</p>'}
          <button class="btn primary big" type="button" id="rfGo" ${totalC ? '' : 'disabled'}>Refund ${money(totalC / 100)}</button>
        </div>`;
    };
    render();
    $('#refundPanel').onclick = async (e) => {
      const b = e.target.closest('[data-i]');
      if (b) {
        const l = lines[Number(b.dataset.i)];
        const reason = $('#rfReason').value, pin = $('#rfPin').value;
        l.pick = Math.min(l.left, Math.max(0, l.pick + Number(b.dataset.d)));
        render(); $('#rfReason').value = reason; $('#rfPin').value = pin;
        return;
      }
      if (e.target.id === 'rfGo') {
        try {
          const r = await Api.refund(s.receiptNo, {
            lines: lines.filter((l) => l.pick > 0).map((l) => ({ productId: l.productId, qty: l.pick })),
            managerPin: $('#rfPin').value, reason: $('#rfReason').value,
          });
          showReceipt(r);
          openRefund(s.receiptNo);
        } catch (err) { toast(err.message, true); }
      }
    };
  }

  // =====================================================================
  // 3. INVENTORY
  // =====================================================================
  async function renderInventory() {
    try { state.products = await Api.products(); } catch (e) { toast(e.message, true); return; }
    const s = $('#invSearch').value.trim().toLowerCase(), lowOnly = $('#lowOnly').checked;
    const low = state.products.filter((p) => p.lowStock);
    $('#invSummary').innerHTML = `${state.products.length} products · <b>${low.length} at or below reorder level</b>`;
    const list = state.products.filter((p) => (!lowOnly || p.lowStock) &&
      (!s || p.name.toLowerCase().includes(s) || p.barcode.startsWith(s) || p.category.toLowerCase().includes(s)));
    $('#invRows').innerHTML = list.length ? list.map((p) => `<tr class="${p.lowStock ? 'low' : ''}">
        <td data-l="Product"><b>${esc(p.name)}</b> ${p.r18 ? '<span class="tag">R18</span>' : ''}</td>
        <td data-l="Category">${esc(p.category)}</td>
        <td data-l="Barcode">${esc(p.barcode)}</td>
        <td data-l="Price" class="num">${money(p.price)}</td>
        <td data-l="Member" class="num">${p.memberPrice != null ? money(p.memberPrice) : '-'}</td>
        <td data-l="In stock" class="num"><b>${p.stockQty}</b> ${p.lowStock ? '<span class="tag">Low</span>' : ''}</td>
        <td data-l="Reorder at" class="num">${p.reorderLevel}</td>
        <td data-l=""><button class="btn small" type="button" data-adj="${p.id}">Adjust</button></td>
      </tr>`).join('') : '<tr><td colspan="8" class="empty">Nothing matches.</td></tr>';
  }
  $('#invSearch').addEventListener('input', renderInventory);
  $('#lowOnly').addEventListener('change', renderInventory);
  $('#invRows').addEventListener('click', (e) => {
    const b = e.target.closest('[data-adj]'); if (!b) return;
    const p = state.products.find((x) => x.id === Number(b.dataset.adj));
    openModal(`<h2 id="modalTitle">Adjust stock</h2>
      <p style="margin:0"><b>${esc(p.name)}</b><br>On hand now: ${p.stockQty}</p>
      <label class="field">Reason <select id="adjReason"><option>Delivery received</option><option>Stocktake correction</option><option>Damaged</option><option>Theft or loss</option></select></label>
      <label class="field">Change (+ to add, − to remove) <input id="adjDelta" inputmode="numeric" value="12" autofocus></label>
      <p class="fine" id="adjPreview" style="margin:0"></p>
      <div class="row"><button class="btn" type="button" id="adjCancel">Cancel</button><button class="btn primary" type="button" id="adjGo">Save</button></div>`);
    const preview = () => {
      const d = parseInt($('#adjDelta').value, 10);
      $('#adjPreview').textContent = Number.isNaN(d) ? 'Enter a whole number' : `New stock: ${p.stockQty + d}`;
    };
    preview();
    $('#adjDelta').oninput = preview;
    $('#adjReason').onchange = () => { if (/Damaged|Theft/.test($('#adjReason').value) && parseInt($('#adjDelta').value, 10) > 0) { $('#adjDelta').value = '-1'; preview(); } };
    $('#adjCancel').onclick = closeModal;
    $('#adjGo').onclick = async () => {
      const delta = parseInt($('#adjDelta').value, 10);
      if (Number.isNaN(delta) || delta === 0) { toast('Enter a number other than 0', true); return; }
      try { await Api.adjustStock(p.id, { delta, reason: $('#adjReason').value }); closeModal(); toast('Stock updated'); renderInventory(); }
      catch (err) { toast(err.message, true); }
    };
  });

  // =====================================================================
  // 4. MEMBERS
  // =====================================================================
  async function loadMembers() {
    try {
      const list = await Api.members($('#memSearch').value);
      $('#memRows').innerHTML = list.length ? list.map((m) => `<tr>
        <td data-l="Name"><b>${esc(m.name)}</b>${m.email ? `<br><small>${esc(m.email)}</small>` : ''}</td>
        <td data-l="Phone">${esc(m.phone)}</td>
        <td data-l="Points" class="num">${m.points}</td>
        <td data-l=""><button class="btn small" type="button" data-use="${m.id}">Use in sale</button></td></tr>`).join('')
        : '<tr><td colspan="4" class="empty">No members found.</td></tr>';
      $('#memRows').onclick = (e) => {
        const b = e.target.closest('[data-use]'); if (!b) return;
        state.member = list.find((m) => m.id === Number(b.dataset.use));
        location.hash = 'checkout'; cartChanged(); toast(`${state.member.name} added to the sale`);
      };
    } catch (e) { toast(e.message, true); }
  }
  $('#memSearch').addEventListener('input', loadMembers);
  $('#memForm').addEventListener('submit', async (e) => {
    e.preventDefault();
    const f = new FormData(e.target);
    try {
      const m = await Api.addMember({ name: f.get('name'), phone: String(f.get('phone')).replace(/\s/g, ''), email: f.get('email') || null });
      e.target.reset(); toast(`${m.name} is now a member`); loadMembers();
    } catch (err) { toast(err.message, true); }
  });

  // =====================================================================
  // 5. END OF DAY
  // =====================================================================
  let eod = null;
  async function loadEndOfDay() {
    if (!$('#eodDate').value) $('#eodDate').value = todayStr();
    try { eod = await Api.endOfDay($('#eodDate').value); } catch (e) { toast(e.message, true); return; }
    $('#eodKpis').innerHTML = `
      <div class="kpi lead"><span>Net sales</span><b>${money(eod.netSales)}</b></div>
      <div class="kpi"><span>Sales</span><b>${eod.saleCount}</b></div>
      <div class="kpi"><span>Items sold</span><b>${eod.itemsSold}</b></div>
      <div class="kpi"><span>Refunds</span><b>${money(eod.refunds)}</b></div>
      <div class="kpi"><span>GST collected</span><b>${money(eod.gstCollected)}</b></div>`;
    $('#eodTakings').innerHTML = `
      <dt>Gross sales (incl GST)</dt><dd>${money(eod.grossSales)}</dd>
      <dt>Refunds (${eod.refundCount})</dt><dd>−${money(eod.refunds)}</dd>
      <dt class="sum">Net sales</dt><dd class="sum">${money(eod.netSales)}</dd>
      <dt>EFTPOS settled</dt><dd>${money(eod.eftposTotal)}</dd>
      <dt>Member savings given</dt><dd>${money(eod.memberSavings)}</dd>
      <dt>Cash rounding</dt><dd>${signed(eod.roundingTotal)}</dd>
      <dt>GST collected (sales less refunds)</dt><dd>${money(eod.gstCollected)}</dd>`;
    $('#eodCash').innerHTML = `
      <dt>Opening float</dt><dd>${money(eod.cashFloat)}</dd>
      <dt>Cash sales</dt><dd>+${money(eod.cashSales)}</dd>
      <dt>Cash refunds</dt><dd>−${money(eod.cashRefunds)}</dd>
      <dt class="sum">Expected in drawer</dt><dd class="sum">${money(eod.expectedCash)}</dd>`;
    showVariance();
  }
  function showVariance() {
    const v = $('#counted').value.trim();
    if (!eod || !v) { $('#variance').textContent = 'Count the drawer and enter the total to see if it balances.'; $('#variance').className = 'fine'; return; }
    const diff = (cents(v) - cents(eod.expectedCash)) / 100;
    $('#variance').className = diff === 0 ? 'var-ok' : 'var-bad';
    $('#variance').textContent = diff === 0 ? 'Drawer balances exactly.' : `Drawer is ${diff > 0 ? 'over' : 'short'} by ${money(Math.abs(diff))}.`;
  }
  $('#eodDate').addEventListener('change', loadEndOfDay);
  $('#counted').addEventListener('input', showVariance);

  // ---------------------------------------------------------------- start
  const tick = () => { $('#clock').textContent = new Date().toLocaleString('en-NZ', { weekday: 'short', day: 'numeric', month: 'short', hour: 'numeric', minute: '2-digit' }); };
  tick(); setInterval(tick, 30000);
  $('#demoNote').hidden = !DEMO;
  Api.store().then((s) => { state.store = s; $('#storeName').textContent = s.name; }).catch(() => {});
  renderCart();
  showTab();
}
