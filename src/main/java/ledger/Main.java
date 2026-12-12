package ledger;

/**
 * Run this file to see the project work.
 * No arguments: scripted demo. With -i (or --interactive): interactive shell.
 */
public class Main {
    public static void main(String[] args) throws InsufficientFundsException {
        Bank bank = new Bank();
        if (args.length > 0 && (args[0].equals("-i") || args[0].equals("--interactive"))) {
            new ConsoleApp(bank, System.in, System.out).run();
            return;
        }
        demo(bank);
    }

    private static void demo(Bank bank) throws InsufficientFundsException {
        bank.createSavings("S1", "Asha");
        bank.createCurrent("C1", "Ravi", Money.rupees(500)); // default fee: 0.25%, at least Rs 10
        bank.createCurrent("C2", "Meena", Money.rupees(500), new FlatFee(Money.rupees(25))); // custom strategy

        bank.deposit("S1", Money.rupees(1_000));
        bank.deposit("C1", Money.rupees(200));
        bank.deposit("C2", Money.rupees(5_000));

        bank.transfer("C1", "S1", Money.rupees(300)); // Ravi goes into overdraft and pays a fee
        bank.transfer("C2", "S1", Money.rupees(1_000)); // Meena pays her flat Rs 25
        ((SavingsAccount) bank.get("S1")).applyInterest(400);

        for (Account account : bank.all()) {
            System.out.println(account);
            for (Transaction tx : account.getHistory()) {
                System.out.printf("   %-12s %14s  balance=%14s  %s%n", tx.type(), Money.format(tx.amount()),
                        Money.format(tx.balanceAfter()), tx.note());
            }
        }
        System.out.println("Fees collected: " + Money.format(bank.feesCollected()));
        System.out.println("Total money:    " + Money.format(bank.totalMoney()));

        try {
            bank.withdraw("S1", Money.rupees(100_000)); // far more than the balance
        } catch (InsufficientFundsException e) {
            System.out.println("Rejected: " + e.getMessage());
        }
    }
}
