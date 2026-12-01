package com.upbunify.service;

import com.upbunify.dto.VoteResponse;
import com.upbunify.exception.ResourceNotFoundException;
import com.upbunify.model.Account;
import com.upbunify.model.Post;
import com.upbunify.repository.AccountRepository;
import com.upbunify.repository.PostRepository;
import com.upbunify.repository.PostVoteRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyShort;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Contains a unit test for the voteOnPost() method in PostVoteService.
 */
@ExtendWith(MockitoExtension.class)
public class PostVoteServiceTest {
    @InjectMocks
    private PostVoteService postVoteService;
    @Mock
    private PostVoteRepository postVoteRepository;
    @Mock
    private PostRepository postRepository;
    @Mock
    private AccountRepository accountRepository;

    /**
     * Leave a vote on an existing post, existing vote is an upvote.
     * Expected result: returns a VoteResponse, where new vote is "down" with no errors.
     */
    @Test
    public void testVoteOnPost_ExistingVoteIsUp() {
        Account mockAccount = new Account();
        mockAccount.setId(1L);
        mockAccount.setUsername("test_user");
        mockAccount.setPassword("test_password");
        mockAccount.setEmail("test@email.com");

        Post mockPost = new Post();
        mockPost.setId(UUID.randomUUID());
        mockPost.setTitle("Test post");
        mockPost.setContent("This post is for testing");
        mockPost.setAuthor(mockAccount);

        when(accountRepository.findIdByUsername("test_user")).thenReturn(Optional.of(1L));
        when(postVoteRepository.findVoteTypeByPostIdAndAccountId(mockPost.getId(), 1L)).thenReturn(Optional.of((short) 1));
        when(postRepository.existsByIdAndDeletedAtIsNull(mockPost.getId())).thenReturn(true);

        VoteResponse response = postVoteService.voteOnPost(mockPost.getId(), "test_user", "down");

        assertNotNull(response);
        assertEquals("down", response.userVote());
        verify(postVoteRepository).upsertVote(1L, mockPost.getId(), (short) -1);
    }

    /**
     * Vote on a soft-deleted post.
     * Expected result: ResourceNotFoundException, and no vote is written.
     */
    @Test
    public void testVoteOnPost_DeletedPostIsRejected() {
        UUID postId = UUID.randomUUID();
        when(accountRepository.findIdByUsername("test_user")).thenReturn(Optional.of(1L));
        when(postVoteRepository.findVoteTypeByPostIdAndAccountId(postId, 1L)).thenReturn(Optional.empty());
        when(postRepository.existsByIdAndDeletedAtIsNull(postId)).thenReturn(false);

        assertThrows(ResourceNotFoundException.class,
                () -> postVoteService.voteOnPost(postId, "test_user", "up"));
        verify(postVoteRepository, never()).upsertVote(anyLong(), any(), anyShort());
    }
}
