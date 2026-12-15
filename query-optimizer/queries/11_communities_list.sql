-- Pagina „Communities”: toate comunitățile, cu facultatea, comunitatea de deasupra și numărul de urmăritori.
-- Din SubredditRepository.findAll și CommunityFollowRepository.countByCommunityIds, într-o singură interogare.
-- Complexitate: medie.
SELECT s.name, s.display_name, s.kind, s.post_count, f.code AS faculty, parent.name AS parent,
       count(cf.account_id) AS followers
FROM subreddits s
LEFT JOIN faculties f ON f.id = s.faculty_id
LEFT JOIN subreddits parent ON parent.id = s.parent_id
LEFT JOIN community_follows cf ON cf.community_id = s.id
GROUP BY s.id, f.code, parent.name
ORDER BY s.name;
