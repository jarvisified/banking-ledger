package ledger;

/** The kinds of entry that can appear in an account's history. */
public enum TransactionType {
    DEPOSIT, WITHDRAWAL, TRANSFER_IN, TRANSFER_OUT, INTEREST
}
