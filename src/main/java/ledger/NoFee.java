package ledger;

/** Never charges anything. */
public class NoFee implements FeePolicy {
    @Override
    public long feeFor(long amount) {
        return 0;
    }
}
