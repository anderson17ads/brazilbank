package br.com.anderson17ads.brazilbank.application.command.customer;

public class ListCustomerCommand {
    private final int page;
    private final int size;

    public ListCustomerCommand(int page, int size) {
        this.page = page;
        this.size = size;
    }

    public int getPage() {
        return page;
    }

    public int getSize() {
        return size;
    }
}
