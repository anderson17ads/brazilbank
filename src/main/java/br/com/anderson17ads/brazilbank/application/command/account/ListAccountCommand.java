package br.com.anderson17ads.brazilbank.application.command.account;

public class ListAccountCommand {
    private final int page;
    private final int size;

    public ListAccountCommand(int page, int size) {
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
