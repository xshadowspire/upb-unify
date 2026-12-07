-- Faza 2, partea 3: access token de 30 de minute, reînnoit cu un refresh token de 14 zile.
-- În baza de date stă doar hash-ul SHA-256 al tokenului: cine citește tabelul nu poate intra în nimeni.
-- Un token se folosește o singură dată (used_at). Folosit din nou în primul minut, e un răspuns pierdut și
-- primește alt token; mai târziu, înseamnă că a fost furat și șterge toate sesiunile contului.
-- Logout-ul, schimbarea parolei și ștergerea contului șterg rândurile.
CREATE TABLE public.refresh_tokens (
    token_hash VARCHAR(64) PRIMARY KEY,
    account_id BIGINT NOT NULL REFERENCES public.accounts (id),
    created_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    expires_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    used_at    TIMESTAMP(6) WITH TIME ZONE
);
CREATE INDEX idx_refresh_tokens_account_id ON public.refresh_tokens (account_id);

-- Ca la celelalte tabele: API-ul REST Supabase nu are ce citi, doar backend-ul (rolul postgres) le folosește.
ALTER TABLE public.refresh_tokens ENABLE ROW LEVEL SECURITY;
