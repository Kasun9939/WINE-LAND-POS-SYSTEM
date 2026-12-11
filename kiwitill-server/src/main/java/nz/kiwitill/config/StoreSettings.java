package nz.kiwitill.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

/**
 * Store details, read from application.properties (prefix "kiwitill").
 * These print on every receipt / tax invoice.
 */
@ConfigurationProperties(prefix = "kiwitill")
public record StoreSettings(
        String storeName,
        String gstNumber,
        String address,
        String managerPin,
        BigDecimal cashFloat,
        String timeZone
) {
}
