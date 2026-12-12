package ledger;

/** Earns interest, never goes below zero and has no transfer fee. */
public class SavingsAccount extends Account {
    private static final FeePolicy FEE = new NoFee();

    public SavingsAccount(String id, String owner) {
        super(id, owner);
    }

    @Override
    public long minimumBalance() {
        return 0; // savings can never go negative
    }

    @Override
    public FeePolicy transferFeePolicy() {
        return FEE;
    }

    /**
     * Pays one period of interest. The rate is in basis points (400 = 4%) and the maths is integer only.
     */
    public void applyInterest(int rateBasisPoints) {
        lock().lock(); // read the balance and add the interest as one step
        try {
            long interest = getBalance() * rateBasisPoints / 10_000;
            if (interest > 0) {
                deposit(interest, TransactionType.INTEREST, "interest at " + rateBasisPoints / 100.0 + "%");
            }
        } finally {
            lock().unlock();
        }
    }
}
