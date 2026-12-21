package br.com.anderson17ads.brazilbank.application.command.auth;

import java.util.UUID;

public record ChangePasswordCommand(
        UUID customerId,
        String currentPassword,
        String newPassword
) {
    /**
     * Without this, the record would print every component, including currentPassword and newPassword, wherever the
     * object is logged.
     */
    @Override
    public String toString() {
        return "ChangePasswordCommand[customerId=" + customerId + ", currentPassword=***, newPassword=***]";
    }
}
