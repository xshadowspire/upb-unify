-- Toate comentariile unei postări, cu autorul și voturile fiecăruia: pagina postării.
-- Din CommentRepository.findAllByPostIdWithDetails și VoteRepository.countGroupedByCommentIds, într-o singură
-- interogare. Postarea p7733 a generatorului (cea mai comentată la 10 000 de postări). Complexitate: medie.
SELECT c.id, c.parent_comment_id, c.status, c.deleted_at, c.created_at, a.username AS author,
       count(v.vote_type) FILTER (WHERE v.vote_type = 1) AS upvotes,
       count(v.vote_type) FILTER (WHERE v.vote_type = -1) AS downvotes
FROM comments c
LEFT JOIN accounts a ON a.id = c.author_id
LEFT JOIN comment_votes v ON v.comment_id = c.id
WHERE c.post_id = '397aadfb-d7e8-9a27-0233-2b677d3bcc7d'
GROUP BY c.id, a.username
ORDER BY c.created_at, c.id;
