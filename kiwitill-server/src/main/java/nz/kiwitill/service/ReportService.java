package nz.kiwitill.service;

import nz.kiwitill.config.StoreSettings;
import nz.kiwitill.dto.Dtos.EndOfDayReport;
import nz.kiwitill.model.PaymentMethod;
import nz.kiwitill.model.Sale;
import nz.kiwitill.model.SaleLine;
import nz.kiwitill.model.SaleType;
import nz.kiwitill.repo.SaleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/** End-of-day (Z report) figures for cashing up the till. */
@Service
@Transactional(readOnly = true)
public class ReportService {

    private final SaleRepository sales;
    private final StoreSettings settings;
    private final Clock clock;

    public ReportService(SaleRepository sales, StoreSettings settings, Clock clock) {
        this.sales = sales;
        this.settings = settings;
        this.clock = clock;
    }

    public EndOfDayReport endOfDay(LocalDate date) {
        LocalDate day = date == null ? LocalDate.now(clock) : date;
        List<Sale> all = sales.findByCreatedAtBetween(day.atStartOfDay(), day.plusDays(1).atStartOfDay());

        int saleCount = 0, refundCount = 0, items = 0;
        BigDecimal gross = BigDecimal.ZERO, refunds = BigDecimal.ZERO, gst = BigDecimal.ZERO;
        BigDecimal eftpos = BigDecimal.ZERO, cashSales = BigDecimal.ZERO, cashRefunds = BigDecimal.ZERO;
        BigDecimal rounding = BigDecimal.ZERO, savings = BigDecimal.ZERO;

        for (Sale s : all) {
            boolean cash = s.getPaymentMethod() == PaymentMethod.CASH;
            if (s.getType() == SaleType.SALE) {
                saleCount++;
                items += s.getLines().stream().mapToInt(SaleLine::getQty).sum();
                gross = gross.add(s.getTotal());
                gst = gst.add(s.getGst());
                savings = savings.add(s.getMemberSavings());
                rounding = rounding.add(s.getRounding());
                if (cash) cashSales = cashSales.add(s.getAmountPaid());
                else eftpos = eftpos.add(s.getAmountPaid());
            } else {
                refundCount++;
                refunds = refunds.add(s.getTotal());
                gst = gst.subtract(s.getGst());
                rounding = rounding.subtract(s.getRounding());
                if (cash) cashRefunds = cashRefunds.add(s.getAmountPaid());
                else eftpos = eftpos.subtract(s.getAmountPaid());
            }
        }

        BigDecimal expectedCash = settings.cashFloat().add(cashSales).subtract(cashRefunds);
        return new EndOfDayReport(day.toString(), saleCount, refundCount, items, gross, refunds,
                gross.subtract(refunds), gst, eftpos, cashSales, cashRefunds, settings.cashFloat(),
                expectedCash, rounding, savings);
    }
}
