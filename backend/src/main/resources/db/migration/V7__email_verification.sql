-- Faza 2, partea 2: un cont nou intră abia după codul de 6 cifre trimis pe email.
-- În modul demo emailul nu pleacă: ajunge în demo_inbox_messages, pe care îl arată pagina /verify.

ALTER TABLE public.accounts ADD COLUMN email_verified_at TIMESTAMP(6) WITH TIME ZONE;

-- Conturile de până acum au intrat deja cu adresa UPB; nu le cerem cod după ce au folosit aplicația.
UPDATE public.accounts SET email_verified_at = now() WHERE NOT deleted;

-- Un singur cod activ pe cont; id-ul (aleator) e verificationId-ul pe care îl primește frontend-ul.
CREATE TABLE public.email_verifications (
    id         UUID PRIMARY KEY,
    account_id BIGINT NOT NULL UNIQUE REFERENCES public.accounts (id),
    code_hash  VARCHAR(100) NOT NULL,
    attempts   SMALLINT NOT NULL DEFAULT 0,
    sent_at    TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    expires_at TIMESTAMP(6) WITH TIME ZONE NOT NULL
);

CREATE TABLE public.demo_inbox_messages (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    request_id UUID NOT NULL,
    to_email   VARCHAR(100) NOT NULL,
    subject    VARCHAR(200) NOT NULL,
    body       TEXT NOT NULL,
    created_at TIMESTAMP(6) WITH TIME ZONE NOT NULL DEFAULT now()
);
CREATE INDEX idx_demo_inbox_messages_request_id ON public.demo_inbox_messages (request_id);

-- Ca la celelalte tabele: API-ul REST Supabase nu are ce citi, doar backend-ul (rolul postgres) le folosește.
ALTER TABLE public.email_verifications ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.demo_inbox_messages ENABLE ROW LEVEL SECURITY;
