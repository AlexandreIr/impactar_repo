package br.com.impactar.notice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import br.com.impactar.auth.CurrentUser;
import br.com.impactar.notice.dto.NoticeResponse;
import br.com.impactar.shared.ApiException;
import br.com.impactar.shared.PageResponse;
import br.com.impactar.user.Role;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;

class NoticeServiceTest {

    private static final Instant NOW = Instant.parse("2027-01-04T12:00:00Z");

    private final NoticeRepository repository = mock(NoticeRepository.class);
    private final NoticeService service = new NoticeService(repository, Clock.fixed(NOW, ZoneOffset.UTC));
    private final CurrentUser ana = new CurrentUser(UUID.randomUUID(), Role.STUDENT);

    /** Avisos gravados por saveAll. */
    private final List<Notice> saved = new ArrayList<>();

    @BeforeEach
    void setUp() {
        when(repository.saveAll(any())).thenAnswer(inv -> {
            Iterable<Notice> notices = inv.getArgument(0);
            notices.forEach(saved::add);
            return saved;
        });
    }

    private Notice notice(UUID userId) {
        return new Notice(userId, NoticeKind.TRAIL_ASSIGNED, "Você recebeu a trilha X", null, "/trilhas/1", NOW);
    }

    @Test
    void notifyAllCreatesOneNoticePerUserInASingleCall() {
        List<UUID> users = Stream.generate(UUID::randomUUID).limit(500).toList();

        int created = service.notifyAll(users, NoticeKind.TRAIL_ASSIGNED, "Trilha X", "Prazo: 28/02/2027", "/trilhas/1");

        assertEquals(500, created);
        verify(repository).saveAll(any());
        Set<UUID> recipients = new HashSet<>();
        saved.forEach(item -> recipients.add(item.getUserId()));
        assertEquals(new HashSet<>(users), recipients);

        Notice first = saved.get(0);
        assertEquals(NoticeKind.TRAIL_ASSIGNED, first.getKind());
        assertEquals("Trilha X", first.getTitle());
        assertEquals("Prazo: 28/02/2027", first.getBody());
        assertEquals("/trilhas/1", first.getLink());
        assertEquals(NOW, first.getCreatedAt());
        assertNull(first.getReadAt());
    }

    @Test
    void repeatedUserReceivesOnlyOneNotice() {
        UUID user = UUID.randomUUID();

        assertEquals(1, service.notifyAll(List.of(user, user), NoticeKind.LESSON_ADDED, "Nova aula", null, null));
        assertEquals(1, saved.size());
    }

    @Test
    void nothingIsSavedWithoutRecipients() {
        assertEquals(0, service.notifyAll(List.of(), NoticeKind.LESSON_ADDED, "Nova aula", null, null));
        verify(repository, never()).saveAll(any());
    }

    @Test
    void longTextsAreTruncatedToTheColumnSize() {
        service.notifyAll(List.of(ana.id()), NoticeKind.LESSON_ADDED, "t".repeat(400), "b".repeat(900), null);

        Notice notice = saved.get(0);
        assertEquals(Notice.MAX_TITLE, notice.getTitle().length());
        assertTrue(notice.getTitle().endsWith("…"));
        assertEquals(Notice.MAX_BODY, notice.getBody().length());
    }

    @Test
    void externalLinksAreRejected() {
        for (String link : List.of("https://exemplo.com", "//exemplo.com", "javascript:alert(1)")) {
            assertThrows(IllegalArgumentException.class,
                    () -> service.notifyAll(List.of(ana.id()), NoticeKind.LESSON_ADDED, "Aviso", null, link));
        }
    }

    @Test
    void listReturnsOnlyOwnNoticesNewestFirst() {
        Notice read = notice(ana.id());
        read.markRead(NOW);
        when(repository.findByUserId(eq(ana.id()), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(notice(ana.id()), read)));

        PageResponse<NoticeResponse> page = service.list(ana, -1);

        assertFalse(page.content().get(0).read());
        assertTrue(page.content().get(1).read());

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findByUserId(eq(ana.id()), pageable.capture());
        assertEquals(0, pageable.getValue().getPageNumber());
        assertEquals(NoticeService.PAGE_SIZE, pageable.getValue().getPageSize());
        assertEquals(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")), pageable.getValue().getSort());
    }

    @Test
    void unreadCountIsScopedToTheUser() {
        when(repository.countByUserIdAndReadAtIsNull(ana.id())).thenReturn(3L);

        assertEquals(3, service.unreadCount(ana));
    }

    @Test
    void markReadKeepsTheFirstReadDate() {
        UUID id = UUID.randomUUID();
        Notice notice = notice(ana.id());
        notice.markRead(NOW.minusSeconds(60));
        when(repository.findByIdAndUserId(id, ana.id())).thenReturn(Optional.of(notice));

        service.markRead(id, ana);

        assertEquals(NOW.minusSeconds(60), notice.getReadAt());
    }

    @Test
    void markReadSetsTheReadDate() {
        UUID id = UUID.randomUUID();
        Notice notice = notice(ana.id());
        when(repository.findByIdAndUserId(id, ana.id())).thenReturn(Optional.of(notice));

        service.markRead(id, ana);

        assertEquals(NOW, notice.getReadAt());
    }

    @Test
    void noticeFromAnotherUserIsNotFound() {
        UUID id = UUID.randomUUID();
        when(repository.findByIdAndUserId(id, ana.id())).thenReturn(Optional.empty());

        ApiException ex = assertThrows(ApiException.class, () -> service.markRead(id, ana));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
    }

    @Test
    void markAllReadTouchesOnlyTheUser() {
        service.markAllRead(ana);

        verify(repository).markAllRead(ana.id(), NOW);
    }

    @Test
    void purgeRemovesNoticesReadMoreThanNinetyDaysAgo() {
        service.purgeRead();

        verify(repository).deleteReadBefore(NOW.minus(Duration.ofDays(90)));
    }
}
