package ledger;

import java.time.Instant;

/**
 * One immutable history entry. All money is stored as a long number of paise
 * (1 rupee = 100 paise) to avoid floating-point errors.
 */
public record Transaction(TransactionType type, long amount, long balanceAfter, Instant time, String note) {
}
