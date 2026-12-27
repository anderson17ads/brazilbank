package br.com.anderson17ads.brazilbank.application.command.auth;

/**
 * @param deviceToken the token a previous login gave this device, or null: a device that never logged in, or that
 *                    does not keep it
 * @param device      how the device introduces itself (the User-Agent), or null: shown in the list of sessions
 */
public record LoginCommand(
        String email,
        String password,
        String deviceToken,
        String device
) {
    /**
     * A login without a device token.
     */
    public LoginCommand(String email, String password) {
        this(email, password, null);
    }

    /**
     * A login from a device that does not say what it is.
     */
    public LoginCommand(String email, String password, String deviceToken) {
        this(email, password, deviceToken, null);
    }

    /**
     * Without this, the record would print every component, including email, password and deviceToken, wherever the
     * object is logged.
     */
    @Override
    public String toString() {
        return "LoginCommand[email=***, password=***, deviceToken=***, device=" + device + "]";
    }
}
