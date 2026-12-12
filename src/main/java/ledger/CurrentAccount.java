package ledger;

/** Everyday account that may go below zero, up to an overdraft limit. */
public class CurrentAccount extends Account {
    private final long overdraftLimit;
    private final FeePolicy fee;

    public CurrentAccount(String id, String owner, long overdraftLimit, FeePolicy fee) {
        super(id, owner);
        this.overdraftLimit = overdraftLimit;
        this.fee = fee;
    }

    @Override
    public long minimumBalance() {
        return -overdraftLimit; // can go negative down to the overdraft limit
    }

    @Override
    public FeePolicy transferFeePolicy() {
        return fee;
    }
}
