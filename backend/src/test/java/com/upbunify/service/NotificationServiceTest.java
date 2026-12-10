package com.upbunify.service;

import com.upbunify.repository.AccountRepository;
import com.upbunify.repository.CommentRepository;
import com.upbunify.repository.NotificationRepository;
import com.upbunify.repository.PostRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.transaction.PlatformTransactionManager;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {
    @Mock
    private NotificationRepository notificationRepository;
    @Mock
    private AccountRepository accountRepository;
    @Mock
    private CommentRepository commentRepository;
    @Mock
    private PostRepository postRepository;
    @Mock
    private PlatformTransactionManager transactionManager;

    // Comentariul sau anunțul e deja salvat: un 500 aici l-ar face pe student să-l trimită încă o dată.
    @Test
    void failedWritesStayInTheLog() {
        NotificationService service = new NotificationService(
                notificationRepository, accountRepository, commentRepository, postRepository, transactionManager);
        UUID id = UUID.randomUUID();
        when(commentRepository.findById(id)).thenThrow(new DataAccessResourceFailureException("db down"));
        when(postRepository.findByIdWithAuthorAndSubreddit(id)).thenThrow(new DataAccessResourceFailureException("db down"));

        assertDoesNotThrow(() -> service.commentCreated(id));
        assertDoesNotThrow(() -> service.announcementPosted(id));
        verify(transactionManager, times(2)).rollback(any());
        verifyNoInteractions(notificationRepository);
    }
}
