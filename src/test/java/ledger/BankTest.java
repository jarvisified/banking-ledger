package ledger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;

class BankTest {

    @Test
    void depositIncreasesBalanceAndIsRecorded() {
        Bank bank = new Bank();
        bank.createSavings("S1", "Asha");
        bank.deposit("S1", 5_000);
        assertEquals(5_000, bank.get("S1").getBalance());
        assertEquals(1, bank.get("S1").getHistory().size());
    }

    @Test
    void savingsAccountCannotGoNegative() {
        Bank bank = new Bank();
        bank.createSavings("S1", "Asha");
        bank.deposit("S1", 1_000);
        assertThrows(InsufficientFundsException.class, () -> bank.withdraw("S1", 1_001));
        assertEquals(1_000, bank.get("S1").getBalance()); // a failed withdrawal changes nothing
    }

    @Test
    void currentAccountCanOverdrawUpToItsLimitOnly() throws Exception {
        Bank bank = new Bank();
        bank.createCurrent("C1", "Ravi", 5_000);
        bank.withdraw("C1", 5_000);
        assertEquals(-5_000, bank.get("C1").getBalance());
        assertThrows(InsufficientFundsException.class, () -> bank.withdraw("C1", 1));
    }

    @Test
    void transferMovesMoneyAndChargesTheSenderFee() throws Exception {
        Bank bank = new Bank();
        bank.createCurrent("C1", "Ravi", 0);
        bank.createSavings("S1", "Asha");
        bank.deposit("C1", 10_000);
        bank.transfer("C1", "S1", 4_000); // 0.25% of 4_000 is tiny, so the minimum fee of 1_000 applies
        assertEquals(5_000, bank.get("C1").getBalance());
        assertEquals(4_000, bank.get("S1").getBalance());
        assertEquals(1_000, bank.feesCollected());
        assertEquals(10_000, bank.totalMoney());
    }

    @Test
    void percentFeeGrowsWithTheAmount() throws Exception {
        Bank bank = new Bank();
        bank.createCurrent("C1", "Ravi", 0);
        bank.createSavings("S1", "Asha");
        bank.deposit("C1", 2_000_000);
        bank.transfer("C1", "S1", 1_000_000); // 0.25% of 1_000_000 = 2_500
        assertEquals(2_500, bank.feesCollected());
        assertEquals(2_000_000 - 1_000_000 - 2_500, bank.get("C1").getBalance());
    }

    @Test
    void feePolicyCanBeChosenPerAccount() throws Exception {
        Bank bank = new Bank();
        bank.createCurrent("C1", "Ravi", 0, new FlatFee(700));
        bank.createSavings("S1", "Asha");
        bank.deposit("C1", 10_000);
        bank.transfer("C1", "S1", 4_000);
        assertEquals(700, bank.feesCollected());
    }

    @Test
    void savingsAccountsPayNoFee() throws Exception {
        Bank bank = new Bank();
        bank.createSavings("S1", "Asha");
        bank.createSavings("S2", "Ravi");
        bank.deposit("S1", 10_000);
        bank.transfer("S1", "S2", 4_000);
        assertEquals(6_000, bank.get("S1").getBalance());
        assertEquals(0, bank.feesCollected());
    }

    @Test
    void transferWithNotEnoughMoneyChangesNothing() {
        Bank bank = new Bank();
        bank.createCurrent("C1", "Ravi", 0);
        bank.createSavings("S1", "Asha");
        bank.deposit("C1", 4_500); // enough for the amount, not for amount + fee
        assertThrows(InsufficientFundsException.class, () -> bank.transfer("C1", "S1", 4_000));
        assertEquals(4_500, bank.get("C1").getBalance());
        assertEquals(0, bank.get("S1").getBalance());
        assertEquals(0, bank.feesCollected());
    }

    @Test
    void invalidAmountsAndSelfTransfersAreRejected() {
        Bank bank = new Bank();
        bank.createSavings("S1", "Asha");
        assertThrows(IllegalArgumentException.class, () -> bank.deposit("S1", 0));
        assertThrows(IllegalArgumentException.class, () -> bank.transfer("S1", "S1", 10));
    }

    /** Regression test: a negative amount plus a fee used to look positive and silently took money from the sender. */
    @Test
    void zeroOrNegativeTransferTakesNoMoney() {
        Bank bank = new Bank();
        bank.createCurrent("C1", "Ravi", 0);
        bank.createSavings("S1", "Asha");
        bank.deposit("C1", 10_000);
        assertThrows(IllegalArgumentException.class, () -> bank.transfer("C1", "S1", -500));
        assertThrows(IllegalArgumentException.class, () -> bank.transfer("C1", "S1", 0));
        assertEquals(10_000, bank.get("C1").getBalance());
        assertEquals(10_000, bank.totalMoney());
    }

    @Test
    void duplicateIdsAndUnknownAccountsAreRejected() {
        Bank bank = new Bank();
        bank.createSavings("S1", "Asha");
        assertThrows(IllegalArgumentException.class, () -> bank.createSavings("S1", "Someone else"));
        assertThrows(IllegalArgumentException.class, () -> bank.get("NOPE"));
    }

    @Test
    void factoryBuildsTheRightAccountType() {
        Bank bank = new Bank();
        assertInstanceOf(SavingsAccount.class, bank.open(AccountType.SAVINGS, "S1", "Asha", 0));
        Account current = bank.open(AccountType.CURRENT, "C1", "Ravi", 2_000);
        assertInstanceOf(CurrentAccount.class, current);
        assertEquals(-2_000, current.minimumBalance());
    }

    @Test
    void savingsInterestIsAddedAsATransaction() {
        Bank bank = new Bank();
        SavingsAccount savings = bank.createSavings("S1", "Asha");
        savings.deposit(100_000);
        savings.applyInterest(400); // 400 basis points = 4%
        assertEquals(104_000, savings.getBalance());
        assertEquals(TransactionType.INTEREST, savings.getHistory().get(1).type());
    }

    @Test
    void interestUsesIntegerMathAndRoundsDown() {
        Bank bank = new Bank();
        SavingsAccount savings = bank.createSavings("S1", "Asha");
        savings.deposit(333);
        savings.applyInterest(400); // 333 * 4% = 13.32 paise, rounds down to 13
        assertEquals(346, savings.getBalance());
    }

    /** Many threads transfer at random. No money may be created or lost, and nothing may deadlock. */
    @Test
    void concurrentTransfersConserveTotalMoney() throws Exception {
        Bank bank = new Bank();
        int accountCount = 6;
        for (int i = 0; i < accountCount; i++) {
            if (i % 2 == 0) {
                bank.createSavings("A" + i, "user" + i);
            } else {
                bank.createCurrent("A" + i, "user" + i, 20_000);
            }
            bank.deposit("A" + i, 100_000);
        }
        long expectedTotal = accountCount * 100_000L;

        ExecutorService pool = Executors.newFixedThreadPool(9);
        List<Future<?>> futures = new ArrayList<>();
        for (int t = 0; t < 8; t++) {
            futures.add(pool.submit(() -> {
                ThreadLocalRandom random = ThreadLocalRandom.current();
                for (int i = 0; i < 2_000; i++) {
                    int from = random.nextInt(accountCount);
                    int to = random.nextInt(accountCount);
                    if (from == to) {
                        continue;
                    }
                    try {
                        bank.transfer("A" + from, "A" + to, 1 + random.nextInt(30_000));
                    } catch (InsufficientFundsException expected) {
                        // some transfers are rightly rejected; that is fine
                    }
                }
            }));
        }
        // A 9th thread keeps checking the total WHILE the others are transferring.
        Future<Boolean> watcher = pool.submit(() -> {
            for (int i = 0; i < 300; i++) {
                if (bank.totalMoney() != expectedTotal) {
                    return false;
                }
            }
            return true;
        });
        for (Future<?> future : futures) {
            future.get(); // waits for the thread; rethrows anything it threw
        }
        assertTrue(watcher.get(), "total money changed while transfers were running");
        pool.shutdown();

        assertEquals(expectedTotal, bank.totalMoney());
        for (int i = 0; i < accountCount; i += 2) { // savings accounts never went negative
            assertTrue(bank.get("A" + i).getBalance() >= 0);
        }
    }
}
