-- Faza 3, blocul 1: fiecare facultate are o comunitate principală (/c/acs), cu sub-comunități sub ea
-- (an, materie, club). Maximum 2 niveluri. O comunitate fără facultate e deschisă tuturor (GENERAL).
-- Numele rămân unice în tot site-ul (V5), deci linkurile vechi merg.

-- Comunitatea principală nu e creată de nimeni.
ALTER TABLE public.subreddits ALTER COLUMN creator_id DROP NOT NULL;
ALTER TABLE public.subreddits ADD COLUMN parent_id UUID REFERENCES public.subreddits (id);
ALTER TABLE public.subreddits ADD COLUMN kind VARCHAR(10) NOT NULL DEFAULT 'GENERAL'
    CHECK (kind IN ('FACULTY', 'YEAR', 'COURSE', 'CLUB', 'GENERAL'));
CREATE INDEX idx_subreddits_parent_id ON public.subreddits (parent_id);
-- O singură comunitate principală pe facultate.
CREATE UNIQUE INDEX subreddits_faculty_main_key ON public.subreddits (faculty_id) WHERE kind = 'FACULTY';

-- Toate codurile cu majuscule, ca ACS și ETTI (până acum Transporturi era „Tr”).
UPDATE public.faculties SET code = 'TR' WHERE code = 'Tr';

-- Numele e slug-ul facultății. Numele afișat e numele întreg, ca editarea să nu dea de minimul de 3 litere
-- (IE, TR, IA, IM au două); ETTI și FAIMA au nume de peste 50 de caractere, deci rămân la cod.
INSERT INTO public.subreddits (id, name, display_name, description, post_count, faculty_id, kind, created_at)
SELECT gen_random_uuid(), f.slug,
       CASE WHEN char_length(f.name) <= 50 THEN f.name ELSE f.code END,
       'Facultatea de ' || f.name, 0, f.id, 'FACULTY', now()
FROM public.faculties f;

-- Comunitățile de până acum trec sub facultatea lor. Cele 3 demo au tipul lor; restul, făcute de studenți, sunt cluburi.
UPDATE public.subreddits s
SET parent_id = main.id,
    kind = CASE s.name WHEN 'acs_an2' THEN 'YEAR' WHEN 'pl' THEN 'COURSE' ELSE 'CLUB' END
FROM public.subreddits main
WHERE main.kind = 'FACULTY' AND main.faculty_id = s.faculty_id AND s.kind <> 'FACULTY';

-- Urmăririle: poți urmări și comunități din alte facultăți (feed-ul „Following” vine în blocul 4).
CREATE TABLE public.community_follows (
    community_id UUID NOT NULL REFERENCES public.subreddits (id) ON DELETE CASCADE,
    account_id   BIGINT NOT NULL REFERENCES public.accounts (id),
    created_at   TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    PRIMARY KEY (community_id, account_id)
);
CREATE INDEX idx_community_follows_account_id ON public.community_follows (account_id);

-- Ca la celelalte tabele: API-ul REST Supabase nu are ce citi, doar backend-ul (rolul postgres) le folosește.
ALTER TABLE public.community_follows ENABLE ROW LEVEL SECURITY;
