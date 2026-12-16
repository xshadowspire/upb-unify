-- Biblioteca de materiale a facultății ACS: cele mai noi 200 de materiale din toate comunitățile ei.
-- Din PostRepository.findFacultyMaterials. Complexitate: medie.
SELECT p.id, p.title, p.material_course, p.material_year, p.material_semester, p.material_kind, p.created_at,
       a.username AS author, s.name AS community
FROM posts p
LEFT JOIN accounts a ON a.id = p.author_id
JOIN subreddits s ON s.id = p.subreddit_id
JOIN faculties f ON f.id = s.faculty_id
WHERE f.slug = 'acs'
  AND p.type = 'MATERIAL'
  AND p.deleted_at IS NULL AND p.status = 'PUBLISHED'
ORDER BY p.created_at DESC, p.id DESC
LIMIT 200;
