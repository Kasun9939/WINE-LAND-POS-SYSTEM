package nz.kiwitill.web;

import nz.kiwitill.config.StoreSettings;
import nz.kiwitill.dto.Dtos.EndOfDayReport;
import nz.kiwitill.dto.Dtos.StoreInfo;
import nz.kiwitill.service.ReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
public class StoreController {

    private final StoreSettings settings;
    private final ReportService reports;

    public StoreController(StoreSettings settings, ReportService reports) {
        this.settings = settings;
        this.reports = reports;
    }

    /** Store details for the header and receipts (never exposes the manager PIN). */
    @GetMapping("/api/store")
    public StoreInfo store() {
        return new StoreInfo(settings.storeName(), settings.gstNumber(), settings.address());
    }

    @GetMapping("/api/reports/end-of-day")
    public EndOfDayReport endOfDay(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return reports.endOfDay(date);
    }
}
