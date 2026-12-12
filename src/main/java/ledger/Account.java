package ledger;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Base class for every account. Subclasses decide the lowest allowed balance and the transfer fee.
 * The balance and history are protected by a per-account lock, so one account can be used from many threads.
 */
public abstract class Account {
    private final String id;
    private final String owner;
    private long balance; // in paise
    private final List<Transaction> history = new ArrayList<>();
    private final ReentrantLock lock = new ReentrantLock();

    protected Account(String id, String owner) {
        this.id = id;
        this.owner = owner;
    }

    /** Lowest balance allowed. Savings: 0. Current: minus the overdraft limit. */
    public abstract long minimumBalance();

    /** Fee charged on outgoing transfers. Each account type chooses its own strategy. */
    public abstract FeePolicy transferFeePolicy();

    public void deposit(long amount) {
        deposit(amount, TransactionType.DEPOSIT, "deposit");
    }

    public void deposit(long amount, TransactionType type, String note) {
        requirePositive(amount);
        lock.lock();
        try {
            balance += amount;
            history.add(new Transaction(type, amount, balance, Instant.now(), note));
        } finally {
            lock.unlock();
        }
    }

    public void withdraw(long amount) throws InsufficientFundsException {
        withdraw(amount, TransactionType.WITHDRAWAL, "withdrawal");
    }

    public void withdraw(long amount, TransactionType type, String note) throws InsufficientFundsException {
        requirePositive(amount);
        lock.lock();
        try {
            if (balance - amount < minimumBalance()) {
                throw new InsufficientFundsException("Account " + id + ": cannot withdraw "
                        + Money.format(amount) + " (balance " + Money.format(balance) + ")");
            }
            balance -= amount;
            history.add(new Transaction(type, amount, balance, Instant.now(), note));
        } finally {
            lock.unlock();
        }
    }

    public long getBalance() {
        lock.lock();
        try {
            return balance;
        } finally {
            lock.unlock();
        }
    }

    public List<Transaction> getHistory() {
        lock.lock();
        try {
            return Collections.unmodifiableList(new ArrayList<>(history));
        } finally {
            lock.unlock();
        }
    }

    public String getId() {
        return id;
    }

    public String getOwner() {
        return owner;
    }

    /** Bank uses this to lock several accounts at once. */
    ReentrantLock lock() {
        return lock;
    }

    private static void requirePositive(long amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("amount must be positive, got " + amount);
        }
    }

    @Override
    public String toString() {
        return getClass().getSimpleName() + "[" + id + ", " + owner + ", balance=" + Money.format(getBalance()) + "]";
    }
}
