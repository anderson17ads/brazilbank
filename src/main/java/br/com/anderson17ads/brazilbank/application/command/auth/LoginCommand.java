package br.com.anderson17ads.brazilbank.application.command.auth;

public record LoginCommand(
        String email,
        String password
) {
    /**
     * Without this, the record would print every component, including email and password, wherever the object is
     * logged.
     */
    @Override
    public String toString() {
        return "LoginCommand[email=***, password=***]";
    }
}
