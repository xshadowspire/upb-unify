-- V2: post_count creștea la fiecare postare, dar nu scădea la ștergere.
-- Îl recalculăm o dată din postările neșterse; de acum îl ține la zi PostService.
UPDATE public.subreddits s
SET post_count = (
    SELECT count(*)
    FROM public.posts p
    WHERE p.subreddit_id = s.id
      AND p.deleted_at IS NULL
);
