-- V13: fișierele unui material (PDF, Word, PowerPoint, Excel, ZIP). Se urcă întâi singure (post_id gol) și se
-- leagă de postare la publicare; cele nelegate în 24 de ore le șterge un job zilnic.
CREATE TABLE public.attachments (
    id            UUID PRIMARY KEY,
    post_id       UUID REFERENCES public.posts (id),
    owner_id      BIGINT NOT NULL REFERENCES public.accounts (id),
    object_key    VARCHAR(300) NOT NULL UNIQUE,
    original_name VARCHAR(150) NOT NULL,
    mime_type     VARCHAR(100) NOT NULL,
    size_bytes    BIGINT NOT NULL CHECK (size_bytes > 0),
    created_at    TIMESTAMP(6) WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_attachments_post_id ON public.attachments (post_id);
CREATE INDEX idx_attachments_owner_id ON public.attachments (owner_id, created_at);
CREATE INDEX idx_attachments_unused ON public.attachments (created_at) WHERE post_id IS NULL;

ALTER TABLE public.attachments ENABLE ROW LEVEL SECURITY;
