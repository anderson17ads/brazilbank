package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.notification;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaNotificationEntity;
import br.com.anderson17ads.brazilbank.domain.notification.Notification;
import br.com.anderson17ads.brazilbank.domain.notification.NotificationType;
import br.com.anderson17ads.brazilbank.domain.shared.CursorPage;
import br.com.anderson17ads.brazilbank.domain.shared.PageCursor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JpaNotificationRepositoryAdapterTest {

    private static final UUID CUSTOMER_ID = UUID.randomUUID();

    @Mock
    private JpaNotificationRepository jpaNotificationRepository;

    private JpaNotificationRepositoryAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new JpaNotificationRepositoryAdapter(jpaNotificationRepository);
    }

    @Test
    void shouldAskForOneRowMoreThanThePageToKnowThereIsANextOne() {
        // given: page of 2, and 3 rows came
        JpaNotificationEntity first = entity();
        JpaNotificationEntity second = entity();
        when(jpaNotificationRepository.findNewest(CUSTOMER_ID.toString(), 3))
                .thenReturn(Arrays.asList(first, second, entity()));

        // when
        CursorPage<Notification> page = adapter.findByCustomerId(CUSTOMER_ID, 2);

        // then
        assertThat(page.getContent()).extracting(Notification::getId).containsExactly(first.getId(), second.getId());
        assertThat(page.hasNext()).isTrue();
    }

    @Test
    void shouldReadOlderThanTheCursorWhenOneIsGiven() {
        // given
        PageCursor cursor = PageCursor.of(LocalDateTime.of(2025, 9, 30, 1, 7, 5, 123456000), UUID.randomUUID());
        when(jpaNotificationRepository.findOlderThan(
                CUSTOMER_ID.toString(), cursor.getCreatedAt(), cursor.getId().toString(), 6
        )).thenReturn(Collections.singletonList(entity()));

        // when
        CursorPage<Notification> page = adapter.findByCustomerIdAfter(CUSTOMER_ID, cursor, 5);

        // then
        assertThat(page.getContent()).hasSize(1);
        assertThat(page.hasNext()).isFalse();
    }

    private static JpaNotificationEntity entity() {
        JpaNotificationEntity entity = new JpaNotificationEntity();
        entity.setId(UUID.randomUUID());
        entity.setCustomerId(CUSTOMER_ID);
        entity.setTransferId(UUID.randomUUID());
        entity.setType(NotificationType.TRANSFER_SENT);
        entity.setMessage("You sent R$ 1.00");
        entity.setCreatedAt(LocalDateTime.of(2025, 9, 30, 1, 7, 5));
        return entity;
    }
}
