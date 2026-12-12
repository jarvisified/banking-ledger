package ledger;

/** Charges the same fee for every transfer. */
public class FlatFee implements FeePolicy {
    private final long fee;

    public FlatFee(long fee) {
        if (fee < 0) {
            throw new IllegalArgumentException("fee must not be negative");
        }
        this.fee = fee;
    }

    @Override
    public long feeFor(long amount) {
        return fee;
    }
}
