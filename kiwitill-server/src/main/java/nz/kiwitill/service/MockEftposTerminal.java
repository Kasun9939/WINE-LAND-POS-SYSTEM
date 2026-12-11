package nz.kiwitill.service;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Stand-in for a real EFTPOS terminal. A real store would integrate with its
 * payment provider's terminal API here; this mock lets the rest of the till work.
 */
@Component
public class MockEftposTerminal {

    public record PaymentResult(boolean approved, String authCode, String message) {
    }

    public PaymentResult charge(BigDecimal amount, boolean simulateDecline) {
        if (simulateDecline) {
            return new PaymentResult(false, null, "DECLINED - insufficient funds (simulated)");
        }
        String auth = String.format("%06d", ThreadLocalRandom.current().nextInt(1_000_000));
        return new PaymentResult(true, auth, "APPROVED $" + amount.toPlainString());
    }
}
