-- V5: numele comunității apare în link (/c/acs), deci „ACS” și „acs” nu pot fi două comunități diferite.
CREATE UNIQUE INDEX IF NOT EXISTS subreddits_name_lower_key ON public.subreddits (lower(name));

-- Cheile străine căutate la ștergerea unui cont și la „comunitățile create de X”: fără index, Postgres citește tot tabelul.
CREATE INDEX IF NOT EXISTS idx_posts_author ON public.posts (author_id);
CREATE INDEX IF NOT EXISTS idx_comments_author ON public.comments (author_id);
CREATE INDEX IF NOT EXISTS idx_subreddits_creator ON public.subreddits (creator_id);
