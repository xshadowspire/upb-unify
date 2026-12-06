-- V6: cele 15 facultăți UPB și domeniile lor de email (docs/architecture.md §5.3).
-- Facultatea unui cont se deduce din domeniul adresei; o facultate poate avea mai multe domenii.

CREATE TABLE IF NOT EXISTS public.faculties (
    id SMALLINT PRIMARY KEY,
    code VARCHAR(10) NOT NULL UNIQUE,
    slug VARCHAR(10) NOT NULL UNIQUE,
    name VARCHAR(100) NOT NULL
);

CREATE TABLE IF NOT EXISTS public.faculty_email_domains (
    domain VARCHAR(100) PRIMARY KEY,
    faculty_id SMALLINT NOT NULL REFERENCES public.faculties(id)
);
CREATE INDEX IF NOT EXISTS idx_faculty_email_domains_faculty ON public.faculty_email_domains (faculty_id);

-- id = ordinea din §5.3. Interfața folosește doar codul lung (ENERG, nu EN).
INSERT INTO public.faculties (id, code, slug, name) VALUES
    (1, 'IE', 'ie', 'Inginerie Electrică'),
    (2, 'ENERG', 'energ', 'Energetică'),
    (3, 'ACS', 'acs', 'Automatică și Calculatoare'),
    (4, 'ETTI', 'etti', 'Electronică, Telecomunicații și Tehnologia Informației'),
    (5, 'IMM', 'imm', 'Inginerie Mecanică și Mecatronică'),
    (6, 'FIIR', 'fiir', 'Inginerie Industrială și Robotică'),
    (7, 'ISB', 'isb', 'Ingineria Sistemelor Biotehnice'),
    (8, 'Tr', 'tr', 'Transporturi'),
    (9, 'IA', 'ia', 'Inginerie Aerospațială'),
    (10, 'SIM', 'sim', 'Știința și Ingineria Materialelor'),
    (11, 'ICB', 'icb', 'Inginerie Chimică și Biotehnologii'),
    (12, 'ILS', 'ils', 'Inginerie în Limbi Străine'),
    (13, 'FSA', 'fsa', 'Științe Aplicate'),
    (14, 'IM', 'im', 'Inginerie Medicală'),
    (15, 'FAIMA', 'faima', 'Antreprenoriat, Ingineria și Managementul Afacerilor')
ON CONFLICT (id) DO NOTHING;

-- Sigure sunt doar ACS și ETTI; restul urmează tiparul. Un domeniu greșit nu strică nimic (nu se trimit emailuri),
-- iar unul corect sau vechi se adaugă ca rând nou.
INSERT INTO public.faculty_email_domains (domain, faculty_id)
SELECT 'stud.' || slug || '.upb.ro', id FROM public.faculties
ON CONFLICT (domain) DO NOTHING;

-- Null doar la conturile șterse (adresa lor devine deleted-<id>).
ALTER TABLE public.accounts ADD COLUMN IF NOT EXISTS faculty_id SMALLINT REFERENCES public.faculties(id);
CREATE INDEX IF NOT EXISTS idx_accounts_faculty ON public.accounts (faculty_id);

UPDATE public.accounts a SET faculty_id = d.faculty_id
FROM public.faculty_email_domains d
WHERE NOT a.deleted AND d.domain = split_part(a.email, '@', 2);

-- Contul se face de acum doar cu adresa de student UPB. Conturile vechi fără una se șterg ca din „Delete account”:
-- postările și comentariile lor apar ca [deleted], iar comunitățile lor fără nicio postare pleacă.
-- Pozele lor rămân în storage: SQL-ul nu ajunge la fișiere (pe live nu e niciun astfel de cont).
UPDATE public.posts SET deleted_at = now()
WHERE deleted_at IS NULL
  AND author_id IN (SELECT id FROM public.accounts WHERE NOT deleted AND faculty_id IS NULL);

UPDATE public.comments SET deleted_at = now()
WHERE deleted_at IS NULL
  AND author_id IN (SELECT id FROM public.accounts WHERE NOT deleted AND faculty_id IS NULL);

UPDATE public.subreddits s
SET post_count = (SELECT count(*) FROM public.posts p WHERE p.subreddit_id = s.id AND p.deleted_at IS NULL);

DELETE FROM public.subreddits s
WHERE s.creator_id IN (SELECT id FROM public.accounts WHERE NOT deleted AND faculty_id IS NULL)
  AND NOT EXISTS (SELECT 1 FROM public.posts p WHERE p.subreddit_id = s.id);

UPDATE public.accounts
SET deleted = true, username = 'deleted-' || id, email = 'deleted-' || id
WHERE NOT deleted AND faculty_id IS NULL;

-- Ca la celelalte tabele (V1): aplicația nu folosește Data API-ul Supabase.
ALTER TABLE public.faculties ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.faculty_email_domains ENABLE ROW LEVEL SECURITY;
