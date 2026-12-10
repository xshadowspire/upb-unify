-- V14: notificările (Faza 4, blocul 1). Se scriu după ce comentariul, anunțul sau numirea s-au salvat;
-- le citește doar cel care le primește, cele mai noi primele.
CREATE TABLE public.notifications (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    recipient_id BIGINT      NOT NULL REFERENCES public.accounts (id),
    type         VARCHAR(20) NOT NULL,
    actor_id     BIGINT      REFERENCES public.accounts (id),
    post_id      UUID        REFERENCES public.posts (id),
    comment_id   UUID        REFERENCES public.comments (id),
    faculty_id   SMALLINT    REFERENCES public.faculties (id),
    read_at      TIMESTAMP(6) WITH TIME ZONE,
    created_at   TIMESTAMP(6) WITH TIME ZONE NOT NULL DEFAULT now()
);

-- Lista unui cont (cursorul e id-ul) și numărul de necitite.
CREATE INDEX idx_notifications_recipient ON public.notifications (recipient_id, id DESC);
