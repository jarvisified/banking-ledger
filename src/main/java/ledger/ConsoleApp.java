package ledger;

import java.io.InputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Scanner;

/** A small interactive shell on top of {@link Bank}, handy for showing the project live. */
public class ConsoleApp {
    private final Bank bank;
    private final Scanner in;
    private final PrintStream out;

    public ConsoleApp(Bank bank, InputStream input, PrintStream out) {
        this.bank = bank;
        this.in = new Scanner(input);
        this.out = out;
    }

    public void run() {
        out.println("Mini Ledger. Type 'help' for commands, 'quit' to exit.");
        while (true) {
            out.print("> ");
            out.flush();
            if (!in.hasNextLine()) {
                return;
            }
            String line = in.nextLine().trim();
            if (line.isEmpty()) {
                continue;
            }
            try {
                if (!handle(line.split("\\s+"))) {
                    return;
                }
            } catch (InsufficientFundsException | IllegalArgumentException e) {
                out.println("Error: " + e.getMessage());
            }
        }
    }

    /** Runs one command. Returns false when the user wants to quit. */
    private boolean handle(String[] p) throws InsufficientFundsException {
        switch (p[0].toLowerCase()) {
            case "open" -> open(p);
            case "deposit" -> {
                need(p, 3, "deposit <id> <amount>");
                bank.deposit(p[1], Money.parse(p[2]));
                out.println("Balance: " + Money.format(bank.get(p[1]).getBalance()));
            }
            case "withdraw" -> {
                need(p, 3, "withdraw <id> <amount>");
                bank.withdraw(p[1], Money.parse(p[2]));
                out.println("Balance: " + Money.format(bank.get(p[1]).getBalance()));
            }
            case "transfer" -> {
                need(p, 4, "transfer <fromId> <toId> <amount>");
                bank.transfer(p[1], p[2], Money.parse(p[3]));
                out.println("Done. " + p[1] + " balance: " + Money.format(bank.get(p[1]).getBalance()));
            }
            case "balance" -> {
                need(p, 2, "balance <id>");
                out.println(Money.format(bank.get(p[1]).getBalance()));
            }
            case "history" -> {
                need(p, 2, "history <id>");
                printHistory(bank.get(p[1]));
            }
            case "accounts" -> {
                for (Account a : bank.all()) {
                    out.printf("%-6s %-15s %-10s %16s%n", a.getId(), a.getClass().getSimpleName(),
                            a.getOwner(), Money.format(a.getBalance()));
                }
            }
            case "interest" -> interest(p);
            case "total" -> out.println("Total money: " + Money.format(bank.totalMoney())
                    + "  (fees collected: " + Money.format(bank.feesCollected()) + ")");
            case "help" -> help();
            case "quit", "exit" -> {
                return false;
            }
            default -> out.println("Unknown command '" + p[0] + "'. Type 'help'.");
        }
        return true;
    }

    private void open(String[] p) {
        need(p, 4, "open <savings|current> <id> <owner> [overdraft] [flat|percent]");
        AccountType type;
        try {
            type = AccountType.valueOf(p[1].toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("account type must be 'savings' or 'current'");
        }
        long overdraft = p.length > 4 ? Money.parse(p[4]) : 0;
        Account account;
        if (type == AccountType.CURRENT && p.length > 5) {
            FeePolicy fee = switch (p[5].toLowerCase()) {
                case "flat" -> new FlatFee(Money.rupees(10));
                case "percent" -> AccountFactory.DEFAULT_CURRENT_FEE;
                default -> throw new IllegalArgumentException("fee style must be 'flat' or 'percent'");
            };
            account = bank.createCurrent(p[2], p[3], overdraft, fee);
        } else {
            account = bank.open(type, p[2], p[3], overdraft);
        }
        out.println("Opened " + account);
    }

    private void interest(String[] p) {
        need(p, 3, "interest <savingsId> <percent>   e.g. interest S1 4");
        if (!(bank.get(p[1]) instanceof SavingsAccount savings)) {
            throw new IllegalArgumentException("only savings accounts earn interest");
        }
        int basisPoints = new BigDecimal(p[2]).movePointRight(2).setScale(0, RoundingMode.HALF_UP).intValueExact();
        savings.applyInterest(basisPoints);
        out.println("Balance: " + Money.format(savings.getBalance()));
    }

    private void printHistory(Account account) {
        out.println(account);
        for (Transaction tx : account.getHistory()) {
            out.printf("   %-12s %14s  balance=%14s  %s%n", tx.type(), Money.format(tx.amount()),
                    Money.format(tx.balanceAfter()), tx.note());
        }
    }

    private void help() {
        out.println("""
                open savings <id> <owner>                          open a savings account
                open current <id> <owner> [overdraft] [flat|percent]  open a current account
                deposit  <id> <amount>
                withdraw <id> <amount>
                transfer <fromId> <toId> <amount>                  the sender pays the fee
                balance  <id>        history <id>        accounts
                interest <savingsId> <percent>                     e.g. interest S1 4
                total                                              all money in the bank
                quit
                Amounts are in rupees, e.g. 250 or 250.50""");
    }

    private static void need(String[] p, int count, String usage) {
        if (p.length < count) {
            throw new IllegalArgumentException("usage: " + usage);
        }
    }
}
