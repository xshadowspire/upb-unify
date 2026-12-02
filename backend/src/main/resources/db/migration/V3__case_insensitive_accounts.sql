-- V3: un student = un cont, indiferent de literele mari sau mici din nume ori din email.
-- Emailurile se salvează de acum cu litere mici (AccountService); aducem și rândurile vechi la aceeași formă.
UPDATE public.accounts SET email = lower(email) WHERE email <> lower(email);

CREATE UNIQUE INDEX IF NOT EXISTS accounts_username_lower_key ON public.accounts (lower(username));
CREATE UNIQUE INDEX IF NOT EXISTS accounts_email_lower_key ON public.accounts (lower(email));
