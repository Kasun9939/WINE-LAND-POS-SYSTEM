%dw 2.0
output application/json

/*
 * KiwiTill low-stock products  ->  purchase order request for the supplier
 * Order enough to bring each line back up to twice its reorder level.
 */
---
{
    store: "KiwiTill",
    requestedAt: now() >> "Pacific/Auckland",
    lines: payload map (p) -> {
        barcode: p.barcode,
        product: p.name,
        onHand: p.stockQty,
        reorderLevel: p.reorderLevel,
        orderQty: max([(p.reorderLevel * 2) - p.stockQty, 1])
    }
}
