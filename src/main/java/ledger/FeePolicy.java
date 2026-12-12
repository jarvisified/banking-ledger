package ledger;

/**
 * Strategy pattern: how much an account pays when money leaves it.
 * An account holds a FeePolicy and does not care which implementation it is.
 */
@FunctionalInterface
public interface FeePolicy {
    /** Fee in paise for sending {@code amount} paise. */
    long feeFor(long amount);
}
