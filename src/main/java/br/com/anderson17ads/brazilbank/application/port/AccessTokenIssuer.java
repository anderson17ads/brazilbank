package br.com.anderson17ads.brazilbank.application.port;

import java.util.UUID;

public interface AccessTokenIssuer {
    AccessToken issue(UUID customerId);
}
