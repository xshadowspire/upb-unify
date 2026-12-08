-- V12: tipurile de postare (discuție, anunț, material), postările fixate și detaliile unui material.
ALTER TABLE public.posts ADD COLUMN type VARCHAR(12) NOT NULL DEFAULT 'DISCUSSION'
    CHECK (type IN ('DISCUSSION', 'ANNOUNCEMENT', 'MATERIAL'));
ALTER TABLE public.posts ADD COLUMN pinned_at TIMESTAMP(6) WITH TIME ZONE;

-- Detaliile stau pe postare, nu într-un tabel separat: un material are mereu exact un set, iar celelalte niciunul.
ALTER TABLE public.posts ADD COLUMN material_course VARCHAR(100);
ALTER TABLE public.posts ADD COLUMN material_year SMALLINT CHECK (material_year BETWEEN 1 AND 6);
ALTER TABLE public.posts ADD COLUMN material_semester SMALLINT CHECK (material_semester IN (1, 2));
ALTER TABLE public.posts ADD COLUMN material_kind VARCHAR(10)
    CHECK (material_kind IN ('LECTURE', 'LAB', 'SEMINAR', 'EXAM', 'OTHER'));
ALTER TABLE public.posts ADD CONSTRAINT posts_material_details_check CHECK (
    num_nonnulls(material_course, material_year, material_semester, material_kind)
        = CASE type WHEN 'MATERIAL' THEN 4 ELSE 0 END);

-- Datele demo deja create (DemoDataSeeder) primesc ce primește și o bază nouă.
UPDATE public.posts p
SET type = 'MATERIAL', material_course = 'Proiectare Logică', material_year = 1, material_semester = 1, material_kind = 'EXAM'
FROM public.subreddits s
WHERE p.subreddit_id = s.id AND s.name = 'pl' AND p.title = 'Subiecte de anul trecut pentru parțial';

UPDATE public.posts p
SET pinned_at = now()
FROM public.subreddits s
WHERE p.subreddit_id = s.id AND s.name = 'acs_an2' AND p.title = 'Orarul pentru semestrul 2 e pe site-ul facultății';
