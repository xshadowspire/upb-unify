-- Prima pagină din comunitatea ACS, cele mai noi primele, fără cele fixate și fără anunțurile din ultima săptămână
-- (acelea vin separat, în 04). Din PostRepository.findSubredditFeedPage, cu cursorul de start al aplicației.
-- Complexitate: medie.
SELECT p.id, p.title, p.type, p.created_at, a.username AS author
FROM posts p
LEFT JOIN accounts a ON a.id = p.author_id
JOIN subreddits s ON s.id = p.subreddit_id
WHERE s.name = 'acs'
  AND p.deleted_at IS NULL AND p.status = 'PUBLISHED'
  AND p.pinned_at IS NULL
  AND (p.type <> 'ANNOUNCEMENT' OR p.created_at <= TIMESTAMPTZ '2026-11-24 00:00:00+00')
  AND (p.created_at, p.id) < (TIMESTAMPTZ '9999-12-31 23:59:59+00', 'ffffffff-ffff-ffff-ffff-ffffffffffff'::uuid)
ORDER BY p.created_at DESC, p.id DESC
LIMIT 20;
