-- Faza 4, blocul 2 (architecture §5.2, §8.4): starea conținutului, rapoartele și jurnalul moderatorilor.
ALTER TABLE public.posts ADD COLUMN status VARCHAR(10) NOT NULL DEFAULT 'PUBLISHED';
ALTER TABLE public.comments ADD COLUMN status VARCHAR(10) NOT NULL DEFAULT 'PUBLISHED';

-- Ținta e o postare sau un comentariu, cu cheie străină (în plan era target_type + target_id, fără cheie).
CREATE TABLE public.reports (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    reporter_id BIGINT NOT NULL REFERENCES public.accounts (id),
    post_id UUID REFERENCES public.posts (id),
    comment_id UUID REFERENCES public.comments (id),
    faculty_id SMALLINT REFERENCES public.faculties (id),
    reason VARCHAR(20) NOT NULL,
    details VARCHAR(500),
    status VARCHAR(10) NOT NULL DEFAULT 'OPEN',
    created_at TIMESTAMP(6) WITH TIME ZONE NOT NULL DEFAULT now(),
    CONSTRAINT reports_one_target CHECK ((post_id IS NULL) <> (comment_id IS NULL)));
-- Un cont raportează o țintă o singură dată.
CREATE UNIQUE INDEX uq_reports_post ON public.reports (reporter_id, post_id) WHERE post_id IS NOT NULL;
CREATE UNIQUE INDEX uq_reports_comment ON public.reports (reporter_id, comment_id) WHERE comment_id IS NOT NULL;
-- Rapoartele deschise ale unei ținte și, din blocul 3, coada fiecărei facultăți.
CREATE INDEX idx_reports_post ON public.reports (post_id) WHERE post_id IS NOT NULL;
CREATE INDEX idx_reports_comment ON public.reports (comment_id) WHERE comment_id IS NOT NULL;
CREATE INDEX idx_reports_faculty ON public.reports (faculty_id, status, id DESC);

-- Jurnalul moderatorilor, doar adăugare. actor_id e null când ascunderea a venit automat, după rapoarte.
CREATE TABLE public.moderation_actions (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    actor_id BIGINT REFERENCES public.accounts (id),
    action VARCHAR(20) NOT NULL,
    post_id UUID REFERENCES public.posts (id),
    comment_id UUID REFERENCES public.comments (id),
    faculty_id SMALLINT REFERENCES public.faculties (id),
    reason VARCHAR(500),
    created_at TIMESTAMP(6) WITH TIME ZONE NOT NULL DEFAULT now(),
    CONSTRAINT moderation_actions_one_target CHECK ((post_id IS NULL) <> (comment_id IS NULL)));
CREATE INDEX idx_moderation_actions_faculty ON public.moderation_actions (faculty_id, id DESC);

-- O notificare CONTENT_MODERATED arată acțiunea și motivul din jurnal.
ALTER TABLE public.notifications ADD COLUMN moderation_action_id BIGINT REFERENCES public.moderation_actions (id);
