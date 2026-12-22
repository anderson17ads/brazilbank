package br.com.anderson17ads.brazilbank.application.command.auth;

public record ResetPasswordCommand(
        String email,
        String code,
        String newPassword
) {
    @Override
    public String toString() {
        return "ResetPasswordCommand[email=***, code=***, newPassword=***]";
    }
}
