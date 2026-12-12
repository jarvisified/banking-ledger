package ledger;

/** Thrown when a withdrawal or transfer would take an account below its minimum balance. */
public class InsufficientFundsException extends Exception {
    public InsufficientFundsException(String message) {
        super(message);
    }
}
