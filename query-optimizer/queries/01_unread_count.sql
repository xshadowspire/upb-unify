-- Câte notificări necitite are un student: clopoțelul din antet, cerut la fiecare 30 de secunde.
-- Din NotificationRepository.countUnread, pentru student6 (primul student ACS). Complexitate: mică.
SELECT count(*)
FROM notifications n
LEFT JOIN posts p ON p.id = n.post_id
LEFT JOIN comments c ON c.id = n.comment_id
WHERE n.recipient_id = 6 AND n.read_at IS NULL
  AND (p.id IS NULL OR p.deleted_at IS NULL) AND (c.id IS NULL OR c.deleted_at IS NULL)
  AND (n.type = 'CONTENT_MODERATED'
       OR ((p.id IS NULL OR p.status = 'PUBLISHED') AND (c.id IS NULL OR c.status = 'PUBLISHED')));
