-- V4: feed-ul se citeste pe pagini, cele mai noi primele (created_at, id), fara postarile sterse.
-- Indexurile partiale servesc direct ordinea paginii, fara sa sorteze toate postarile la fiecare cerere.
CREATE INDEX IF NOT EXISTS idx_posts_feed
    ON public.posts (created_at DESC, id DESC) WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_posts_subreddit_feed
    ON public.posts (subreddit_id, created_at DESC, id DESC) WHERE deleted_at IS NULL;
