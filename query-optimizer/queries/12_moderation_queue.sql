-- Coada de moderare a facultății ACS (vine în Faza 4, blocul 3): postările cu rapoarte deschise, cele mai
-- raportate primele, cu motivul cel mai des. Complexitate: medie.
SELECT r.post_id, p.title, p.status, count(*) AS reports, min(r.created_at) AS first_report,
       mode() WITHIN GROUP (ORDER BY r.reason) AS main_reason
FROM reports r
JOIN posts p ON p.id = r.post_id
WHERE r.faculty_id = 3 AND r.status = 'OPEN' AND r.post_id IS NOT NULL
GROUP BY r.post_id, p.title, p.status
ORDER BY reports DESC, first_report, r.post_id
LIMIT 50;
