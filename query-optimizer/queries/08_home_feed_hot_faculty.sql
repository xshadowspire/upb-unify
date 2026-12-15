-- Feed-ul „My faculty” al unui student ACS, sortat HOT: scorul împărțit la vârsta postării, ca pe Reddit.
-- Din PostRepository.findHomeFeedIds (sort = HOT, facultyId = 3). Scorul se adună din post_votes pentru fiecare
-- postare a facultății la fiecare cerere. Complexitate: mare.
SELECT p.id FROM posts p
JOIN subreddits s ON s.id = p.subreddit_id
WHERE p.deleted_at IS NULL AND p.status = 'PUBLISHED'
  AND p.created_at <= TIMESTAMPTZ '2026-12-01 00:00:00+00' AND p.created_at > TIMESTAMPTZ '1970-01-01 00:00:00+00'
  AND ('' = '' OR p.type = '')
  AND (3 = 0 OR s.faculty_id = 3)
  AND (0 = 0 OR EXISTS (SELECT 1 FROM community_follows f
                        WHERE f.community_id = p.subreddit_id AND f.account_id = 0))
ORDER BY CASE 'HOT'
           WHEN 'HOT' THEN (SELECT COALESCE(SUM(v.vote_type), 0) FROM post_votes v WHERE v.post_id = p.id)
                           / power(EXTRACT(EPOCH FROM (TIMESTAMPTZ '2026-12-01 00:00:00+00' - p.created_at)) / 3600 + 2, 1.5)
           WHEN 'TOP' THEN (SELECT COALESCE(SUM(v.vote_type), 0) FROM post_votes v WHERE v.post_id = p.id)
         END DESC,
         p.created_at DESC, p.id DESC
LIMIT 20 OFFSET 0;
