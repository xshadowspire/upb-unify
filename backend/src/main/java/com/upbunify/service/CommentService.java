package com.upbunify.service;

import com.upbunify.dto.CommentResponse;
import com.upbunify.dto.CreateCommentRequest;
import com.upbunify.dto.UpdateCommentRequest;
import com.upbunify.dto.VoteRequest;
import com.upbunify.dto.VoteResponse;

import java.util.List;
import java.util.UUID;

public interface CommentService {

    CommentResponse getComment(UUID commentId);

    CommentResponse createComment(UUID postId, CreateCommentRequest request);

    CommentResponse updateComment(UUID commentId, UpdateCommentRequest request);

    void deleteComment(UUID commentId);

    VoteResponse vote(UUID commentId, VoteRequest request);

    List<CommentResponse> getCommentsByPostId(UUID postId);
}
