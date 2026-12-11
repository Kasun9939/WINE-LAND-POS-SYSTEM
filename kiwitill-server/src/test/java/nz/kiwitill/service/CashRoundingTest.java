package nz.kiwitill.service;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class CashRoundingTest {

    @ParameterizedTest(name = "${0} rounds to ${1}")
    @CsvSource({
            "10.00, 10.00",
            "10.01, 10.00",
            "10.04, 10.00",
            "10.05, 10.00",   // exact 5c: rounded down (store policy)
            "10.06, 10.10",
            "10.09, 10.10",
            "26.99, 27.00",
            "-3.47, -3.50"
    })
    void roundsToNearestTenCents(String amount, String expected) {
        assertThat(CashRounding.round(new BigDecimal(amount))).isEqualByComparingTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"26.99, 0.01", "10.04, -0.04", "10.00, 0.00"})
    void adjustmentIsTheDifference(String amount, String expected) {
        assertThat(CashRounding.adjustment(new BigDecimal(amount))).isEqualByComparingTo(expected);
    }
}
