package ledger;

/** Charges a percentage of the amount, but never less than a minimum fee. 100 basis points = 1%. */
public class PercentFee implements FeePolicy {
    private final int basisPoints;
    private final long minimumFee;

    public PercentFee(int basisPoints, long minimumFee) {
        if (basisPoints < 0 || minimumFee < 0) {
            throw new IllegalArgumentException("fee settings must not be negative");
        }
        this.basisPoints = basisPoints;
        this.minimumFee = minimumFee;
    }

    @Override
    public long feeFor(long amount) {
        return Math.max(minimumFee, amount * basisPoints / 10_000);
    }
}
