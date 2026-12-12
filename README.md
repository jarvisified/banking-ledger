# Banking Ledger

A small banking ledger in plain Java 17, no frameworks: accounts hold money, transfers move it safely
between them, and every account keeps a transaction history. Many threads can transfer at once without
losing or creating money.

## Features

- Savings accounts (interest, never below zero, no transfer fee) and current accounts (overdraft limit, transfer fee)
- Deposit, withdraw, transfer; the sender pays the fee
- Pluggable fee rules: `NoFee`, `FlatFee`, `PercentFee` (0.25%, minimum Rs 10 by default)
- Thread-safe transfers with a lock per account and a fixed lock order, so opposite transfers cannot deadlock
- Interactive shell for trying it out
- 21 JUnit 5 tests, including a multi-threaded one that checks no money is created or lost

## Design

| Topic | How it is done |
|---|---|
| OOP | Abstract `Account`; `SavingsAccount` and `CurrentAccount` override the minimum balance and the fee rule |
| Strategy pattern | `FeePolicy` interface with `NoFee`, `FlatFee`, `PercentFee`; a current account receives its policy in the constructor |
| Factory pattern | `AccountFactory` decides which class and default fee go with each `AccountType` |
| Money | `long` paise (1 rupee = 100 paise), integer maths only, never `double` |
| Exceptions | `InsufficientFundsException` is checked; bad input throws `IllegalArgumentException` |
| Collections | `ConcurrentHashMap` for accounts, `ArrayList` for history (returned as a read-only copy) |
| Concurrency | `ReentrantLock` per account; always lock the smaller account id first; `totalMoney()` locks everything for a consistent snapshot |

```
src/main/java/ledger
├── Main.java, ConsoleApp.java        demo and interactive shell
├── Bank.java                         accounts, transfers, totals
├── Account.java, SavingsAccount.java, CurrentAccount.java
├── AccountType.java, AccountFactory.java
├── FeePolicy.java, NoFee.java, FlatFee.java, PercentFee.java
├── Transaction.java, TransactionType.java
├── InsufficientFundsException.java
└── Money.java                        rupees <-> paise helpers
```

## Run

Needs JDK 17 or newer.

Without Maven (Windows PowerShell or Command Prompt; on macOS/Linux use `/` instead of `\`):

```
mkdir out
javac -d out src\main\java\ledger\*.java
java -cp out ledger.Main          # scripted demo
java -cp out ledger.Main -i       # interactive shell
```

With Maven:

```
mvn test
mvn compile exec:java
mvn compile exec:java "-Dexec.args=-i"
```

In IntelliJ or VS Code: open the folder and run `ledger.Main` (add `-i` as a program argument for the shell).

### Shell commands

```
open savings <id> <owner>
open current <id> <owner> [overdraft] [flat|percent]
deposit <id> <amount>        withdraw <id> <amount>        transfer <from> <to> <amount>
balance <id>   history <id>   accounts   interest <savingsId> <percent>   total   quit
```

Amounts are in rupees, for example `250` or `250.50`.

### Demo output

```
CurrentAccount[C1, Ravi, balance=-INR 110.00]
   DEPOSIT          INR 200.00  balance=    INR 200.00  deposit
   TRANSFER_OUT     INR 310.00  balance=   -INR 110.00  to S1 (fee INR 10.00)
CurrentAccount[C2, Meena, balance=INR 3,975.00]
   DEPOSIT        INR 5,000.00  balance=  INR 5,000.00  deposit
   TRANSFER_OUT   INR 1,025.00  balance=  INR 3,975.00  to S1 (fee INR 25.00)
SavingsAccount[S1, Asha, balance=INR 2,392.00]
   DEPOSIT        INR 1,000.00  balance=  INR 1,000.00  deposit
   TRANSFER_IN      INR 300.00  balance=  INR 1,300.00  from C1
   TRANSFER_IN    INR 1,000.00  balance=  INR 2,300.00  from C2
   INTEREST          INR 92.00  balance=  INR 2,392.00  interest at 4.0%
Fees collected: INR 35.00
Total money:    INR 6,292.00
Rejected: Account S1: cannot withdraw INR 100,000.00 (balance INR 2,392.00)
```

## Tests

`BankTest` covers deposits, overdraft limits, fees, rejected operations (which must change nothing),
interest, the factory, and a test where 8 threads make 16,000 random transfers while a 9th thread keeps
checking that the total never changes. `FeeAndMoneyTest` covers the fee strategies and money parsing.
`ConsoleAppTest` runs the shell with scripted input.

## Ideas for extension

Persisting accounts and history with JDBC, a `FixedDepositAccount` that blocks early withdrawals,
a statement report, an HTTP layer on top of `Bank`.
