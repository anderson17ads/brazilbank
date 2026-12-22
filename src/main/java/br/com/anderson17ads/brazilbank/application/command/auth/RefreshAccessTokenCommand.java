package br.com.anderson17ads.brazilbank.application.command.auth;

public record RefreshAccessTokenCommand(
        String refreshToken
) {
    @Override
    public String toString() {
        return "RefreshAccessTokenCommand[refreshToken=***]";
    }
}
