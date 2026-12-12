package ledger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class FeeAndMoneyTest {

    @Test
    void eachFeePolicyComputesItsFee() {
        assertEquals(0, new NoFee().feeFor(1_000_000));
        assertEquals(700, new FlatFee(700).feeFor(1));
        FeePolicy percent = new PercentFee(100, 500); // 1%, at least 500 paise
        assertEquals(500, percent.feeFor(10_000));      // 1% = 100, so the minimum applies
        assertEquals(10_000, percent.feeFor(1_000_000));
    }

    @Test
    void negativeFeeSettingsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new FlatFee(-1));
        assertThrows(IllegalArgumentException.class, () -> new PercentFee(-1, 0));
    }

    @Test
    void moneyParsesAndFormats() {
        assertEquals(25_050, Money.parse("250.50"));
        assertEquals(125_000, Money.parse("1,250"));
        assertEquals("INR 1,250.05", Money.format(125_005));
        assertEquals("-INR 0.99", Money.format(-99));
        assertEquals(100_000, Money.rupees(1_000));
    }

    @Test
    void moneyRejectsMoreThanTwoDecimalsAndGarbage() {
        assertThrows(IllegalArgumentException.class, () -> Money.parse("1.234"));
        assertThrows(IllegalArgumentException.class, () -> Money.parse("abc"));
    }
}
