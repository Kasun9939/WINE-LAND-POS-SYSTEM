// Wine Land - real API client. Every screen talks to the Spring Boot backend only through this object.
// (mock-api.js has the same methods with in-browser data, for the clickable preview.)
window.Api = (() => {
  async function call(method, url, body) {
    const res = await fetch(url, {
      method,
      headers: body ? { 'Content-Type': 'application/json' } : {},
      body: body ? JSON.stringify(body) : undefined,
    });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error((data && data.error) || `Request failed (${res.status})`);
    return data;
  }
  const enc = encodeURIComponent;

  return {
    store: () => call('GET', '/api/store'),
    products: (q = '') => call('GET', '/api/products?q=' + enc(q)),
    byBarcode: (code) => call('GET', '/api/products/barcode/' + enc(code)),
    adjustStock: (id, body) => call('POST', `/api/products/${id}/adjustments`, body),
    quote: (body) => call('POST', '/api/sales/quote', body),
    checkout: (body) => call('POST', '/api/sales', body),
    recentSales: (limit = 10) => call('GET', '/api/sales?limit=' + limit),
    sale: (receiptNo) => call('GET', '/api/sales/' + enc(receiptNo)),
    refund: (receiptNo, body) => call('POST', `/api/sales/${enc(receiptNo)}/refunds`, body),
    members: (q = '') => call('GET', '/api/members?q=' + enc(q)),
    addMember: (body) => call('POST', '/api/members', body),
    endOfDay: (date) => call('GET', '/api/reports/end-of-day' + (date ? '?date=' + date : '')),
  };
})();
