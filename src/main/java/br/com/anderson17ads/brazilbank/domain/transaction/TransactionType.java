package br.com.anderson17ads.brazilbank.domain.transaction;

public enum TransactionType {
    DEPOSIT,
    WITHDRAWAL,
    TRANSFER_OUT,
    TRANSFER_IN,
    /**
     * Daily yield of a savings account.
     */
    YIELD
}
