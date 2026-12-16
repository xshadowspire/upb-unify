-- Capul comunității ACS: postările fixate, apoi anunțurile din ultima săptămână.
-- Din PostRepository.findCommunityTop. Complexitate: mică.
SELECT p.id, p.title, p.type, p.pinned_at, p.created_at, a.username AS author
FROM posts p
LEFT JOIN accounts a ON a.id = p.author_id
JOIN subreddits s ON s.id = p.subreddit_id
WHERE s.name = 'acs'
  AND p.deleted_at IS NULL AND p.status = 'PUBLISHED'
  AND (p.pinned_at IS NOT NULL
       OR (p.type = 'ANNOUNCEMENT' AND p.created_at > TIMESTAMPTZ '2026-11-24 00:00:00+00'))
ORDER BY p.pinned_at DESC NULLS LAST, p.created_at DESC, p.id DESC;
