package br.com.anderson17ads.brazilbank.domain.transaction.policy;

import br.com.anderson17ads.brazilbank.domain.shared.Money;
import br.com.anderson17ads.brazilbank.domain.transaction.Transaction;

import java.time.LocalDate;
import java.util.List;

/**
 * The balance an account had at the end of a day, rebuilt from the balance it has now: every transaction that
 * counts for a later day is undone (a deposit is taken back, a withdrawal is put back).
 * Works for an account with no transaction at all, whose balance is still the one it was opened with.
 */
public class EndOfDayBalancePolicy {

    /**
     * @param currentBalance the balance now, read under the lock of the account
     * @param recentTransactions every transaction made after the day ended. The ones that count for the day itself
     * or before it (a yield paid late) stay in the balance
     */
    public Money calculate(Money currentBalance, LocalDate day, List<Transaction> recentTransactions) {
        Money balance = currentBalance;
        for (Transaction transaction : recentTransactions) {
            if (transaction.getValueDate().isAfter(day)) {
                balance = undo(balance, transaction);
            }
        }
        return balance;
    }

    private static Money undo(Money balance, Transaction transaction) {
        return transaction.getType().isCredit()
                ? balance.subtract(transaction.getAmount())
                : balance.add(transaction.getAmount());
    }
}
