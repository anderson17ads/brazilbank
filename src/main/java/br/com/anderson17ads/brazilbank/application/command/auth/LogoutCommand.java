package br.com.anderson17ads.brazilbank.application.command.auth;

public record LogoutCommand(
        String refreshToken
) {
    @Override
    public String toString() {
        return "LogoutCommand[refreshToken=***]";
    }
}
