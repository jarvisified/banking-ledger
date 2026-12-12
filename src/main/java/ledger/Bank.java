package ledger;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** Owns the accounts and performs transfers safely, even when many threads transfer at once. */
public class Bank {
    private final Map<String, Account> accounts = new ConcurrentHashMap<>();
    private final AtomicLong feesCollected = new AtomicLong();

    public SavingsAccount createSavings(String id, String owner) {
        return register(new SavingsAccount(id, owner));
    }

    /** Current account with the default fee rule. */
    public CurrentAccount createCurrent(String id, String owner, long overdraftLimit) {
        return createCurrent(id, owner, overdraftLimit, AccountFactory.DEFAULT_CURRENT_FEE);
    }

    /** Current account with a fee rule of your choice (any FeePolicy). */
    public CurrentAccount createCurrent(String id, String owner, long overdraftLimit, FeePolicy fee) {
        return register(new CurrentAccount(id, owner, overdraftLimit, fee));
    }

    /** Creates any account type through the factory. */
    public Account open(AccountType type, String id, String owner, long overdraftLimit) {
        return register(AccountFactory.create(type, id, owner, overdraftLimit));
    }

    private <T extends Account> T register(T account) {
        if (accounts.putIfAbsent(account.getId(), account) != null) {
            throw new IllegalArgumentException("duplicate account id " + account.getId());
        }
        return account;
    }

    public Account get(String id) {
        Account account = accounts.get(id);
        if (account == null) {
            throw new IllegalArgumentException("no such account " + id);
        }
        return account;
    }

    /** All accounts, ordered by id. */
    public List<Account> all() {
        List<Account> list = new ArrayList<>(accounts.values());
        list.sort(Comparator.comparing(Account::getId));
        return list;
    }

    public void deposit(String id, long amount) {
        get(id).deposit(amount);
    }

    public void withdraw(String id, long amount) throws InsufficientFundsException {
        get(id).withdraw(amount);
    }

    /**
     * Moves money from one account to another. The sender also pays its account type's fee.
     * DEADLOCK AVOIDANCE: if thread 1 does A->B and thread 2 does B->A, and each locks its
     * own sender first, both wait for each other forever. Fix: ALWAYS lock the account with the
     * smaller id first, whatever the direction of the transfer.
     */
    public void transfer(String fromId, String toId, long amount) throws InsufficientFundsException {
        if (amount <= 0) {
            // Checked up front: otherwise a fee could make "amount + fee" positive and take money for nothing.
            throw new IllegalArgumentException("amount must be positive, got " + amount);
        }
        if (fromId.equals(toId)) {
            throw new IllegalArgumentException("cannot transfer to the same account");
        }
        Account from = get(fromId);
        Account to = get(toId);

        Account first = fromId.compareTo(toId) < 0 ? from : to;
        Account second = (first == from) ? to : from;

        first.lock().lock();
        try {
            second.lock().lock();
            try {
                long fee = from.transferFeePolicy().feeFor(amount);
                // If this throws, nothing has changed yet, so money is never lost halfway.
                from.withdraw(amount + fee, TransactionType.TRANSFER_OUT,
                        "to " + toId + " (fee " + Money.format(fee) + ")");
                to.deposit(amount, TransactionType.TRANSFER_IN, "from " + fromId);
                feesCollected.addAndGet(fee);
            } finally {
                second.lock().unlock();
            }
        } finally {
            first.lock().unlock();
        }
    }

    /**
     * Sum of all balances plus the fees kept by the bank. Transfers only move money around,
     * so this changes only when money is deposited or withdrawn (or interest is paid).
     * All accounts are locked (in id order again) so the total is a consistent snapshot.
     */
    public long totalMoney() {
        List<Account> sorted = all();
        for (Account account : sorted) {
            account.lock().lock();
        }
        try {
            long total = feesCollected.get();
            for (Account account : sorted) {
                total += account.getBalance();
            }
            return total;
        } finally {
            for (Account account : sorted) {
                account.lock().unlock();
            }
        }
    }

    public long feesCollected() {
        return feesCollected.get();
    }
}
