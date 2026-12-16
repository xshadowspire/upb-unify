-- Prima pagină din lista de notificări a unui student, cu cine a făcut acțiunea și postarea la care duce.
-- Din NotificationRepository.findPage, pentru student6. Complexitate: medie.
SELECT n.id, n.type, n.created_at, n.read_at, actor.username AS actor, p.title, s.name AS community
FROM notifications n
LEFT JOIN accounts actor ON actor.id = n.actor_id
LEFT JOIN posts p ON p.id = n.post_id
LEFT JOIN subreddits s ON s.id = p.subreddit_id
LEFT JOIN comments c ON c.id = n.comment_id
WHERE n.recipient_id = 6
  AND (p.id IS NULL OR p.deleted_at IS NULL) AND (c.id IS NULL OR c.deleted_at IS NULL)
  AND (n.type = 'CONTENT_MODERATED'
       OR ((p.id IS NULL OR p.status = 'PUBLISHED') AND (c.id IS NULL OR c.status = 'PUBLISHED')))
ORDER BY n.id DESC
LIMIT 20;
