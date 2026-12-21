package br.com.anderson17ads.brazilbank.application.command.customer;

import java.time.LocalDate;

public record CreateCustomerCommand(
        String name,
        String email,
        String document,
        String phone,
        LocalDate birthDate,
        String password
) {
    /**
     * Without this, the record would print every component, including email, document and password, wherever the object
     * is logged.
     */
    @Override
    public String toString() {
        return "CreateCustomerCommand[name=" + name + ", email=***, document=***, phone=" + phone + ", birthDate="
                + birthDate + ", password=***]";
    }
}
