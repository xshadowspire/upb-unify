-- Faza 2, partea 4: fiecare comunitate ține de o facultate, iar adminul numește moderatori pe facultate.
-- Postezi, comentezi și votezi doar în comunitățile facultății tale; citești tot.
-- O comunitate fără facultate (făcută de admin sau de un cont vechi, fără email UPB) e deschisă tuturor
-- studenților și o moderează doar adminul.
ALTER TABLE public.subreddits ADD COLUMN faculty_id SMALLINT REFERENCES public.faculties (id);
UPDATE public.subreddits s SET faculty_id = a.faculty_id FROM public.accounts a WHERE a.id = s.creator_id;
CREATE INDEX idx_subreddits_faculty_id ON public.subreddits (faculty_id);

-- Moderatorul poate șterge postările și comentariile oricui din comunitățile facultății lui.
CREATE TABLE public.faculty_moderators (
    faculty_id   SMALLINT NOT NULL REFERENCES public.faculties (id),
    account_id   BIGINT NOT NULL REFERENCES public.accounts (id),
    appointed_by BIGINT REFERENCES public.accounts (id),
    created_at   TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    PRIMARY KEY (faculty_id, account_id)
);
CREATE INDEX idx_faculty_moderators_account_id ON public.faculty_moderators (account_id);

-- Ca la celelalte tabele: API-ul REST Supabase nu are ce citi, doar backend-ul (rolul postgres) le folosește.
ALTER TABLE public.faculty_moderators ENABLE ROW LEVEL SECURITY;
