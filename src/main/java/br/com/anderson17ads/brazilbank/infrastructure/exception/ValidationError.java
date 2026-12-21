package br.com.anderson17ads.brazilbank.infrastructure.exception;

public record ValidationError(
        String field,
        String message
) {
}
