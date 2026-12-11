%dw 2.0
output application/json

/*
 * KiwiTill end-of-day report  ->  double-entry accounting journal
 *
 * Money in (debits):  EFTPOS clearing + cash in the drawer (cash sales - cash refunds)
 * Money owed (credits): sales excl GST + GST payable to IRD + cash rounding
 * Debits always equal credits, which the flow checks before posting.
 */
var r = payload
var cashNet = r.cashSales - r.cashRefunds
var salesExGst = r.netSales - r.gstCollected

var journalLines = [
    { account: "1010", name: "EFTPOS clearing",   debit: r.eftposTotal, credit: 0 },
    { account: "1000", name: "Cash on hand",      debit: cashNet,       credit: 0 },
    { account: "4000", name: "Sales (excl GST)",  debit: 0,             credit: salesExGst },
    { account: "2200", name: "GST payable",       debit: 0,             credit: r.gstCollected },
    { account: "4900", name: "Cash rounding",
      debit:  if (r.roundingTotal < 0) abs(r.roundingTotal) else 0,
      credit: if (r.roundingTotal > 0) r.roundingTotal else 0 }
] filter (($.debit + $.credit) != 0)
---
{
    reference: "KT-EOD-" ++ r.date,
    date: r.date,
    source: "KiwiTill POS",
    currency: "NZD",
    narration: "Daily takings: " ++ (r.saleCount as String) ++ " sales, " ++ (r.refundCount as String) ++ " refunds",
    lines: journalLines,
    totalDebit: sum(journalLines.debit),
    totalCredit: sum(journalLines.credit)
}
