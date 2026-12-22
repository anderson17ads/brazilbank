package br.com.anderson17ads.brazilbank.application.command.auth;

public record RequestPasswordResetCommand(
        String email
) {
    @Override
    public String toString() {
        return "RequestPasswordResetCommand[email=***]";
    }
}
