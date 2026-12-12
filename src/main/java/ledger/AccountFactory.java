package ledger;

/**
 * Factory pattern: the one place that decides which class to build for each account type,
 * and which default fee rule goes with it.
 */
public final class AccountFactory {
    /** 0.25% of the amount, but at least Rs 10 (1,000 paise). */
    public static final FeePolicy DEFAULT_CURRENT_FEE = new PercentFee(25, 1_000);

    private AccountFactory() {
    }

    public static Account create(AccountType type, String id, String owner, long overdraftLimit) {
        return switch (type) {
            case SAVINGS -> new SavingsAccount(id, owner);
            case CURRENT -> new CurrentAccount(id, owner, overdraftLimit, DEFAULT_CURRENT_FEE);
        };
    }
}
