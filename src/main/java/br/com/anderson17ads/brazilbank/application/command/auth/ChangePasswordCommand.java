package br.com.anderson17ads.brazilbank.application.command.auth;

import java.util.UUID;

public class ChangePasswordCommand {
    private final UUID customerId;
    private final String currentPassword;
    private final String newPassword;

    public ChangePasswordCommand(UUID customerId, String currentPassword, String newPassword) {
        this.customerId = customerId;
        this.currentPassword = currentPassword;
        this.newPassword = newPassword;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public String getCurrentPassword() {
        return currentPassword;
    }

    public String getNewPassword() {
        return newPassword;
    }
}
