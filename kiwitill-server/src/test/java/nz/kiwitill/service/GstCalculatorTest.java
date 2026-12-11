package nz.kiwitill.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class GstCalculatorTest {

    @ParameterizedTest(name = "${0} includes ${1} GST")
    @CsvSource({
            "115.00, 15.00",
            "23.00, 3.00",
            "10.00, 1.30",
            "26.99, 3.52",
            "0.00, 0.00"
    })
    void gstIsThreeTwentyThirdsOfTheInclusivePrice(String inclusive, String expectedGst) {
        assertThat(GstCalculator.gstFromInclusive(new BigDecimal(inclusive)))
                .isEqualByComparingTo(expectedGst);
    }

    @Test
    void exclusivePlusGstEqualsInclusive() {
        BigDecimal incl = new BigDecimal("54.99");
        BigDecimal sum = GstCalculator.exclusiveFromInclusive(incl).add(GstCalculator.gstFromInclusive(incl));
        assertThat(sum).isEqualByComparingTo(incl);
    }

    @Test
    void taxInvoiceOnlyAbove200() {
        assertThat(GstCalculator.needsTaxInvoice(new BigDecimal("200.00"))).isFalse();
        assertThat(GstCalculator.needsTaxInvoice(new BigDecimal("200.01"))).isTrue();
    }
}
