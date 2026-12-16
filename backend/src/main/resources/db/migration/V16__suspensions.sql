-- Faza 4, blocul 4 (userflow §9): suspendările și acțiunile adminului în jurnal.
-- Până când e suspendat contul; null = nu e. O suspendare permanentă are data 9999-12-31.
ALTER TABLE public.accounts ADD COLUMN suspended_until TIMESTAMP(6) WITH TIME ZONE;

-- Jurnalul primește și ținte de tip cont (suspendări, numiri și scoateri de moderatori); until = până când
-- ține suspendarea. Rândurile vechi au post_id sau comment_id, deci trec și de noua regulă.
ALTER TABLE public.moderation_actions ADD COLUMN account_id BIGINT REFERENCES public.accounts (id);
ALTER TABLE public.moderation_actions ADD COLUMN until TIMESTAMP(6) WITH TIME ZONE;
ALTER TABLE public.moderation_actions DROP CONSTRAINT moderation_actions_one_target;
ALTER TABLE public.moderation_actions ADD CONSTRAINT moderation_actions_one_target
    CHECK (num_nonnulls(post_id, comment_id, account_id) = 1);
