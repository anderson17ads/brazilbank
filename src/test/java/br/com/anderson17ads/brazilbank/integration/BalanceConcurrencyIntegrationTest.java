package br.com.anderson17ads.brazilbank.integration;

import br.com.anderson17ads.brazilbank.application.command.account.CloseAccountCommand;
import br.com.anderson17ads.brazilbank.application.command.account.DepositAccountCommand;
import br.com.anderson17ads.brazilbank.application.command.account.WithdrawAccountCommand;
import br.com.anderson17ads.brazilbank.application.command.transfer.CreateTransferCommand;
import br.com.anderson17ads.brazilbank.application.usecase.account.close.CloseAccountUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.account.deposit.DepositAccountUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.account.withdraw.WithdrawAccountUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.transfer.create.CreateTransferUseCase;
import br.com.anderson17ads.brazilbank.domain.account.exception.AccountClosedException;
import br.com.anderson17ads.brazilbank.domain.account.exception.AccountHasBalanceException;
import br.com.anderson17ads.brazilbank.domain.account.exception.InsufficientBalanceException;
import br.com.anderson17ads.brazilbank.domain.shared.Money;
import br.com.anderson17ads.brazilbank.domain.shared.exception.IdempotencyKeyReusedException;
import br.com.anderson17ads.brazilbank.domain.transaction.Transaction;
import br.com.anderson17ads.brazilbank.domain.transfer.Transfer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class BalanceConcurrencyIntegrationTest extends IntegrationTest {

    @Autowired
    private DepositAccountUseCase depositAccountUseCase;

    @Autowired
    private WithdrawAccountUseCase withdrawAccountUseCase;

    @Autowired
    private CreateTransferUseCase createTransferUseCase;

    @Autowired
    private CloseAccountUseCase closeAccountUseCase;

    private UUID customerId;

    @BeforeEach
    void setUp() {
        customerId = givenCustomer();
    }

    @Test
    void shouldApplyEveryOperationWhenDepositsAndWithdrawalsAreSimultaneous() throws Exception {
        // given
        UUID account = givenAccount(customerId, "100.00");

        // when
        List<Object> results = Simultaneously.run(40, i -> () -> i % 2 == 0
                ? deposit(account, "3.00", UUID.randomUUID())
                : withdraw(account, "1.00", UUID.randomUUID()));

        // then
        assertThat(results).hasOnlyElementsOfType(Transaction.class);
        assertThat(balanceOf(account)).isEqualTo(Money.of("140.00"));
        assertThat(count("transactions")).isEqualTo(40);
    }

    @Test
    void shouldNotDeadlockOrLoseMoneyWhenTransfersGoInOppositeDirections() throws Exception {
        // given
        UUID a = givenAccount(customerId, "100.00");
        UUID b = givenAccount(customerId, "100.00");

        // when
        List<Object> results = Simultaneously.run(40, i -> () -> i % 4 == 0
                ? transfer(b, a, "1.00", UUID.randomUUID())
                : transfer(a, b, "1.00", UUID.randomUUID()));

        // then
        assertThat(results).hasOnlyElementsOfType(Transfer.class);
        assertThat(balanceOf(a)).isEqualTo(Money.of("80.00"));
        assertThat(balanceOf(b)).isEqualTo(Money.of("120.00"));
        assertThat(count("transactions")).isEqualTo(80);
    }

    @Test
    void shouldNeverSpendMoreThanTheBalanceWhenTransfersAreSimultaneous() throws Exception {
        // given
        UUID source = givenAccount(customerId, "10.00");
        UUID target = givenAccount(customerId, "0.00");

        // when
        List<Object> results = Simultaneously.run(30, i -> () -> transfer(source, target, "1.00", UUID.randomUUID()));

        // then
        assertThat(results).filteredOn(Transfer.class::isInstance).hasSize(10);
        assertThat(results).filteredOn(InsufficientBalanceException.class::isInstance).hasSize(20);
        assertThat(balanceOf(source)).isEqualTo(Money.ZERO);
        assertThat(balanceOf(target)).isEqualTo(Money.of("10.00"));
    }

    @Test
    void shouldTransferOnlyOnceWhenTheSameKeyIsSentSimultaneously() throws Exception {
        // given
        UUID source = givenAccount(customerId, "100.00");
        UUID target = givenAccount(customerId, "0.00");
        UUID key = UUID.randomUUID();

        // when
        List<Object> results = Simultaneously.run(30, i -> () -> transfer(source, target, "10.00", key).getId());

        // then
        assertThat(results).hasOnlyElementsOfType(UUID.class);
        assertThat(results.stream().distinct()).hasSize(1);
        assertThat(balanceOf(source)).isEqualTo(Money.of("90.00"));
        assertThat(balanceOf(target)).isEqualTo(Money.of("10.00"));
        assertThat(count("outbox_events")).isEqualTo(1);
    }

    @Test
    void shouldAcceptOnlyOneOperationWhenDepositsAndWithdrawalsShareTheSameKey() throws Exception {
        // given
        UUID account = givenAccount(customerId, "100.00");
        UUID key = UUID.randomUUID();

        // when
        List<Object> results = Simultaneously.run(30, i -> () -> i % 2 == 0
                ? deposit(account, "10.00", key).getId()
                : withdraw(account, "10.00", key).getId());

        // then
        assertThat(results).filteredOn(UUID.class::isInstance).hasSize(15);
        assertThat(results.stream().filter(UUID.class::isInstance).distinct()).hasSize(1);
        assertThat(results).filteredOn(IdempotencyKeyReusedException.class::isInstance).hasSize(15);
        assertThat(count("transactions")).isEqualTo(1);
    }

    @RepeatedTest(5)
    void shouldNeverCloseAnAccountWithMoneyWhenDepositsAreSimultaneous() throws Exception {
        // given
        UUID account = givenAccount(customerId, "0.00");

        // when
        List<Object> results = Simultaneously.run(11, i -> () -> i == 0
                ? close(account)
                : deposit(account, "1.00", UUID.randomUUID()));

        // then: whoever gets the lock first decides, and the other side is refused
        Object closing = results.get(0);
        List<Object> deposits = results.subList(1, results.size());
        if (closing instanceof Exception) {
            assertThat(closing).isInstanceOf(AccountHasBalanceException.class);
            assertThat(deposits).hasOnlyElementsOfType(Transaction.class);
            assertThat(balanceOf(account)).isEqualTo(Money.of("10.00"));
        } else {
            assertThat(deposits).hasOnlyElementsOfType(AccountClosedException.class);
            assertThat(balanceOf(account)).isEqualTo(Money.ZERO);
        }
    }

    private Transaction deposit(UUID account, String amount, UUID key) {
        return depositAccountUseCase.execute(new DepositAccountCommand(customerId, account, new BigDecimal(amount), key));
    }

    private Transaction withdraw(UUID account, String amount, UUID key) {
        return withdrawAccountUseCase.execute(new WithdrawAccountCommand(customerId, account, new BigDecimal(amount), key));
    }

    private Transfer transfer(UUID source, UUID target, String amount, UUID key) {
        return createTransferUseCase.execute(
                new CreateTransferCommand(customerId, source, target, new BigDecimal(amount), key)
        );
    }

    private UUID close(UUID account) {
        closeAccountUseCase.execute(new CloseAccountCommand(customerId, account));
        return account;
    }
}
