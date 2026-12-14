package br.com.anderson17ads.brazilbank.domain.transfer;

import java.util.Optional;
import java.util.UUID;

public interface TransferRepository {
    Transfer save(Transfer transfer);

    Optional<Transfer> findById(UUID id);
    Optional<Transfer> findBySourceAccountIdAndIdempotencyKey(UUID sourceAccountId, UUID idempotencyKey);
}
