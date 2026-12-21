package br.com.anderson17ads.brazilbank.domain.transaction;

public enum TransactionType {
    DEPOSIT(true),
    WITHDRAWAL(false),
    TRANSFER_OUT(false),
    TRANSFER_IN(true),
    /**
     * Daily yield of a savings account.
     */
    YIELD(true);

    private final boolean credit;

    TransactionType(boolean credit) {
        this.credit = credit;
    }

    /**
     * Whether money comes into the account (deposit, transfer received, yield) or leaves it.
     */
    public boolean isCredit() {
        return credit;
    }
}
