package ledger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class ConsoleAppTest {

    private static String run(Bank bank, String script) {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        new ConsoleApp(bank, new ByteArrayInputStream(script.getBytes(StandardCharsets.UTF_8)),
                new PrintStream(buffer, true, StandardCharsets.UTF_8)).run();
        return buffer.toString(StandardCharsets.UTF_8);
    }

    @Test
    void commandsWorkEndToEnd() {
        Bank bank = new Bank();
        String output = run(bank, """
                open savings S1 Asha
                open current C1 Ravi 500 flat
                deposit S1 1000
                transfer S1 C1 200.50
                interest S1 4
                total
                quit
                """);
        // S1: 1000.00 - 200.50 = 799.50, then +4% interest (31.98) = 831.48. Savings pay no fee.
        assertEquals(83_148, bank.get("S1").getBalance());
        assertEquals(20_050, bank.get("C1").getBalance());
        assertTrue(output.contains("Total money: INR 1,031.98"), output);
    }

    @Test
    void mistakesPrintAnErrorAndTheShellKeepsRunning() {
        Bank bank = new Bank();
        String output = run(bank, """
                open savings S1 Asha
                withdraw S1 50
                deposit S1 abc
                open gold G1 Nobody
                nonsense
                balance S1
                quit
                """);
        assertTrue(output.contains("Error: Account S1: cannot withdraw INR 50.00"), output);
        assertTrue(output.contains("Error: invalid amount 'abc'"), output);
        assertTrue(output.contains("Error: account type must be"), output);
        assertTrue(output.contains("Unknown command 'nonsense'"), output);
        assertTrue(output.contains("INR 0.00"), output);
    }
}
