package br.com.anderson17ads.brazilbank.adapters.inbound.paths;

public final class ApiPaths {
    private ApiPaths() {}

    public static final String ACCOUNT = "/accounts";
    public static final String ACCOUNT_BY_ID = "/{id}";
    public static final String ACCOUNT_DEPOSITS = "/{id}/deposits";
    public static final String ACCOUNT_WITHDRAWALS = "/{id}/withdrawals";
    public static final String ACCOUNT_TRANSACTIONS = "/{id}/transactions";
    public static final String ACCOUNT_TRANSACTION = "/{id}/transactions/{transactionId}";
    public static final String AUTH = "/auth";
    public static final String AUTH_LOGIN = "/login";
    public static final String AUTH_LOGOUT = "/logout";
    public static final String AUTH_REFRESH = "/refresh";
    public static final String AUTH_PASSWORD = "/password";
    public static final String AUTH_PASSWORD_RESET = "/password-reset";
    public static final String AUTH_PASSWORD_RESET_CONFIRM = "/password-reset/confirm";
    public static final String AUTH_SESSIONS = "/sessions";
    public static final String AUTH_SESSION_BY_ID = "/{id}";
    public static final String CUSTOMER = "/customers";
    public static final String CUSTOMER_NOTIFICATIONS = "/{id}/notifications";
    public static final String TRANSFER = "/transfers";
    public static final String TRANSFER_BY_ID = "/{id}";
}
