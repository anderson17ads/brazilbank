package br.com.anderson17ads.brazilbank.domain.credential.exception;

import br.com.anderson17ads.brazilbank.domain.exception.NotFoundException;

import java.util.UUID;

/**
 * The session does not exist, has already ended, or belongs to someone else: the answer is the same.
 */
public class SessionNotFoundException extends NotFoundException {
    public SessionNotFoundException(UUID sessionId) {
        super(String.format("Session %s not found", sessionId));
    }
}
