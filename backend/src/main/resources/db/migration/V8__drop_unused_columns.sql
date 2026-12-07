-- Două coloane care spuneau mereu același lucru și pe care frontend-ul nu le citea:
-- image_status era 'COMPLETED' exact când există image_url, iar member_count era 1 la orice comunitate.
-- Urmăritorii unei comunități vin în Faza 3, ca follower_count (architecture.md §5.2).
ALTER TABLE public.posts DROP COLUMN image_status;
ALTER TABLE public.subreddits DROP COLUMN member_count;
