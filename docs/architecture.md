# UPB Unify — Arhitectură

> **Status:** v0.2, fazele 0 și 1 sunt gata, Faza 2 e în lucru · **Actualizat:** 2026-12-07
> **Documente înrudite:** [userflow.md](userflow.md) · [DESIGN.md](DESIGN.md) · [techstack.md](techstack.md)

---

## 1. Context și obiective

UPB Unify este o platformă de comunitate pentru studenții Universității Politehnica din București. Pornește de la clona de Reddit existentă (Spring Boot + React) și o transformă:

- **subreddit-urile** devin **comunități de facultate**, fiecare cu **sub-comunități** (an de studiu, materie, club);
- **postările** devin de trei tipuri: **anunțuri oficiale**, **materiale de curs** și **discuții cu poze**;
- **accesul** e doar pentru studenți UPB, identificați după emailul instituțional `@stud.<facultate>.upb.ro`.

**Obiective**

| Obiectiv | Ce înseamnă concret |
|---|---|
| Proiect de portofoliu / licență | Arhitectură curată și explicabilă; fiecare decizie e documentată (§2) |
| Cost de rulare 0 € | VM-ul gratuit din Azure for Students + Supabase Free + Netlify Free |
| Doar studenți UPB | Validare pe domeniul emailului; facultatea se deduce din subdomeniu |
| Fără emailuri reale | Verificarea folosește un „Inbox demo” în aplicație, înlocuibil ulterior cu SMTP |
| Ușor de prezentat | Oricine își face cont cu o adresă UPB inventată (codul vine în Inbox demo), comunități seed, cont de admin, Swagger UI |

**Non-obiective (deocamdată):** scalare la mii de utilizatori simultan, aplicație mobilă nativă, SSO cu Microsoft 365, trimitere de emailuri reale, căutare full-text (post-MVP).

---

## 2. Decizii principale (ADR-lite)

| # | Subiect | Decizie | Alternative respinse | Motiv |
|---|---|---|---|---|
| D1 | Structura comunităților | 15 facultăți oficiale (create de admin) + sub-comunități (an, materie, club) create de moderatori | Doar facultăți · comunități libere | Ordine clară, dar permite organizare pe an/materie |
| D2 | Identitate | Email `@stud.<fac>.upb.ro`; facultatea se deduce din subdomeniu prin tabelul `faculty_email_domains` | SSO Microsoft · cont deschis oricui | Nu depinde de IT-ul UPB; maparea se editează din panoul de admin |
| D3 | Verificare email | Cod de 6 cifre livrat în **Inbox demo**, prin interfața `MailSender` | Doar validare de domeniu · Mailpit | Arată fluxul complet fără SMTP; trecerea la email real înseamnă o singură clasă nouă |
| D4 | Vizibilitate | Orice student **vede** tot; **participă** (postare, comentariu, vot) doar în facultatea lui | Totul deschis · facultăți închise | Schimb de informații între facultăți, fără spam din afară |
| D5 | Roluri | `STUDENT`, `MODERATOR` (per facultate, numit de admin), `ADMIN` | Profesori `@upb.ro` cu rol automat | Simplu; rolul de profesor poate fi adăugat ulterior |
| D6 | Autentificare | JWT emis de Spring (BCrypt + access/refresh token) | Supabase Auth | Se potrivește cu D3 și cu regulile pe domeniu; mai mult cod propriu în portofoliu |
| D7 | Bază de date | Supabase Postgres, schemă gestionată cu **Flyway** | `ddl-auto=update` | Migrări versionate și reproductibile |
| D8 | Fișiere | **Supabase Storage** prin API-ul compatibil S3 (AWS SDK păstrat, se schimbă doar endpoint-ul) | Cloudflare R2 · AWS S3 | Un singur furnizor pentru DB și fișiere; cod existent refolosit |
| D9 | Hosting backend | **Azure for Students**: VM `Standard_B2ats_v2`, gratuit 12 luni, cu Docker Compose și Caddy | Oracle Cloud Always Free (VM-ul A1 nu s-a putut crea: „Out of host capacity” în Frankfurt) · Render · Cloud Run | Fără cold start și fără card. Are doar 1 GB RAM, deci Ollama va rula pe un VM mai mare, plătit din credit, doar în perioada prezentării (§12.2) |
| D10 | Hosting frontend | **Netlify** (SPA static) | — | Configurația există deja |
| D11 | Serviciul .NET de filtre | Păstrat ca serviciu separat, **opțional** (dacă e oprit, imaginea se publică fără filtru) | Integrat în Java · eliminat | Arată o arhitectură poliglotă fără să devină punct unic de eșec |
| D12 | Design | Instituțional uniform (albastru UPB), temă light și dark | Accent per facultate · stil „social dark” | Vezi [DESIGN.md](DESIGN.md) |
| D13 | Limbă | Română + engleză (i18n) | Doar RO · doar EN | Studenți ILS/Erasmus și recrutori |
| D14 | AI | **Hibrid:** **Ollama local** pe serverul propriu e furnizorul principal pentru cenzură și rezumate (cerința coordonatorului de licență); **Gemini** rămâne ca rezervă dacă modelul local e prea lent sau indisponibil. Ambele în spatele interfeței `AiProvider` | Doar Gemini API · doar Ollama | Ollama: 0 €, textele rămân pe server. Gemini acoperă riscul de viteză al unui model local pe CPU. Vezi §9 |
| D15 | Limbaj frontend | **TypeScript**, din Faza 5 | Rămâne JavaScript · migrare acum | Tipuri pentru DTO-uri. Migrarea se face odată cu redesign-ul din Faza 5; până atunci frontend-ul rămâne JavaScript |

---

## 3. Vedere de ansamblu

```mermaid
flowchart LR
    user([Student<br/>browser desktop / mobil])

    subgraph NET["Netlify"]
        spa["SPA React<br/>upb-unify.netlify.app"]
    end

    subgraph VM["VM Azure · Belgium Central · Docker Compose"]
        caddy["Caddy<br/>HTTPS + reverse proxy"]
        api["Spring Boot API<br/>:8080"]
        img[".NET Image Processor<br/>:5000 (intern)"]
        ollama[("Ollama<br/>model AI local")]
    end

    subgraph SB["Supabase"]
        pg[("PostgreSQL")]
        st[("Storage<br/>API S3")]
    end

    user -->|HTML/JS| spa
    spa -->|"HTTPS /api/v1 · JWT"| caddy --> api
    api -->|"JDBC · session pooler"| pg
    api -->|"S3 PUT/GET · presign"| st
    api -->|HTTP intern| img
    api -.->|"HTTP intern · AI în fundal"| ollama
    user -->|"imagini publice<br/>+ URL-uri semnate"| st
```

| Componentă | Responsabilitate | Unde rulează |
|---|---|---|
| **SPA React** | Interfața, rutare, cache de date, i18n, temă | Netlify (CDN) |
| **Caddy** | Certificat HTTPS automat (Let's Encrypt), reverse proxy, compresie, limită de mărime a request-ului | VM Azure |
| **Spring Boot API** | Toată logica de business: auth, permisiuni, comunități, postări, upload, notificări, moderare | VM Azure |
| **Image Processor (.NET)** | Aplică filtre pe imagini (grayscale, sepia, invert, sketch, pixel). Nu e expus public | VM Azure |
| **Ollama** | Model AI local pentru moderare și rezumate (§9). Nu e expus public | VM Azure de 8 GB, în perioada prezentării (§12.2) |
| **Supabase Postgres** | Sursa de adevăr pentru toate datele | Supabase (eu-central-1) |
| **Supabase Storage** | Imagini (bucket public) și materiale (bucket privat) | Supabase |

**Domenii:**

- Frontend: `https://upb-unify.netlify.app`
- API: `https://upb-unify.duckdns.org` (DuckDNS e gratuit; Caddy obține singur certificatul, iar adresa goală duce la site). Poate fi înlocuit cu un domeniu din GitHub Student Pack.
- Imagini publice: `https://<project-ref>.supabase.co/storage/v1/object/public/media/...`

---

## 4. Backend — organizare internă

### 4.1 Pachete pe straturi

Codul e în `com.upbunify`, organizat pe straturi, ca în clona inițială. Decizie (2026-12-06): rămâne așa. Mutarea pe funcționalități ar atinge tot codul fără să schimbe ce face aplicația.

```
com.upbunify
├── controller/      endpoint-uri REST, GlobalExceptionHandler (ProblemDetail)
├── service/         conturi, comunități, postări, comentarii, voturi, imagini, AI
├── repository/      Spring Data JPA
├── model/           entitățile JPA
├── dto/             cereri și răspunsuri (record)
├── mapper/          entitate → DTO
├── storage/         StorageService: disc local sau Supabase S3
├── config/          securitate, JWT, async, prefixul /api/v1
├── aspect/          limita de cereri (@RateLimit)
├── validator/       @ValidPassword
├── exception/       excepțiile mapate pe coduri HTTP
└── util/            formatarea textului
```

Funcționalitățile noi (facultăți, Inbox demo, notificări, moderare, AI) intră în aceleași straturi, de exemplu `FacultyService` și `FacultyRepository`. Fluxul rămâne `XController` → `XService` → `XRepository`, cu DTO-uri (`record`) separate de entități.

### 4.2 Principii

1. **Permisiunile se verifică în servicii, nu doar în controllere.** Un singur `PermissionService` (`canParticipate`, `isModerator`, `canModerate`) e folosit peste tot și se testează ușor cu teste unitare.
2. **Efectele secundare pleacă din evenimente de domeniu.** De exemplu: `PostCreatedEvent`, `CommentCreatedEvent`, `ReportCreatedEvent`, `PostModeratedEvent`. Ascultătorii (`@TransactionalEventListener(phase = AFTER_COMMIT)` + `@Async`) trimit notificări și apelează AI-ul **fără să blocheze request-ul**. Azi, crearea unei postări așteaptă 3 apeluri Gemini (`.join()`).
3. **Erorile urmează standardul RFC 9457.** Se folosește `ProblemDetail` din Spring, cu un câmp `code` stabil (`EMAIL_DOMAIN_NOT_ALLOWED`, `NOT_FACULTY_MEMBER`...) pe care frontend-ul îl traduce prin i18n.
4. **Răspunsurile de succes nu mai au anvelopă.** Se trimite direct DTO-ul sau `{ items, nextCursor }` pentru liste, în locul `ApiResponse { data }` de acum.
5. **Integrările externe stau în spatele unor interfețe:** `StorageService`, `MailSender`, `ImageFilterClient`, `AiProvider`. Pot fi înlocuite din configurare și au variante „fake” pentru teste.

### 4.3 Ce se păstrează din codul actual

| Existent | Ce se întâmplă |
|---|---|
| `RateLimitAspect` + `@RateLimit` (Bucket4j + Caffeine) | Se păstrează; se adaugă limite pentru `/auth/verify`, `/uploads`, `/reports` |
| `ImageOptimizationService` (Thumbnailator) | Se păstrează (reîncodarea elimină și metadatele EXIF, inclusiv GPS) |
| `ImageEditService` → `ImageFilterClient` | Se păstrează, cu timeout de 5 s și fallback fără filtru |
| `ImageUploadService` (AWS SDK S3) | Devine interfața `StorageService`, cu două implementări: `S3StorageService` pentru Supabase (`endpointOverride` + `forcePathStyle`) și `LocalFileStorageService` pentru dezvoltare |
| Logica de comentarii în arbore, voturi | Se păstrează și se adaptează la noile permisiuni |
| `FastContentFilterService` (regex) | Rămâne primul filtru, sincron, înainte de AI |
| Teste cu Testcontainers | Se păstrează; schema vine acum din Flyway |
| `NoOpPasswordEncoder` | **Se înlocuiește cu BCrypt.** Acum parolele sunt salvate în clar |
| `jwt.secret` scris în `application.properties` | Se mută în variabila de mediu `JWT_SECRET` |
| CORS `*` + `allowCredentials(true)` | Se înlocuiește cu o listă explicită de origini |
| `/logs` accesibil oricărui utilizator logat | Eliminat, împreună cu `CustomLogger`. Logurile merg prin SLF4J/Logback în `logs/app.log` (cu rotație) și în `docker compose logs` |
| `spring.jpa.hibernate.ddl-auto=update` | Devine `validate`; schema e gestionată de Flyway |
| Clientul `cli/` | Șters: nu mai era întreținut, iar rutele API se schimbă în Faza 2. Rămâne în istoricul git |

---

## 5. Model de date

Pentru că trecem pe o bază de date nouă (Supabase), **nu migrăm datele vechi**. `V1__baseline_schema.sql` (Faza 0) conține modelul moștenit din clona de Reddit; modelul de mai jos se construiește peste el prin migrările următoare (`V2__…`, `V3__…`), în Fazele 2–4.

### 5.1 Diagrama entităților

```mermaid
erDiagram
    FACULTIES ||--|{ FACULTY_EMAIL_DOMAINS : "accepta"
    FACULTIES ||--o{ USERS : "inmatriculeaza"
    FACULTIES ||--|{ COMMUNITIES : "contine"
    FACULTIES ||--o{ FACULTY_MODERATORS : "are"
    USERS ||--o{ FACULTY_MODERATORS : "este"
    COMMUNITIES ||--o{ COMMUNITIES : "parinte"
    COMMUNITIES ||--o{ POSTS : "contine"
    COMMUNITIES ||--o{ COMMUNITY_FOLLOWS : "urmarita"
    USERS ||--o{ COMMUNITY_FOLLOWS : "urmareste"
    USERS ||--o{ POSTS : "scrie"
    POSTS ||--o| MATERIAL_DETAILS : "are"
    POSTS ||--o{ ATTACHMENTS : "are"
    POSTS ||--o{ COMMENTS : "are"
    COMMENTS ||--o{ COMMENTS : "raspuns"
    POSTS ||--o{ POST_VOTES : "primeste"
    COMMENTS ||--o{ COMMENT_VOTES : "primeste"
    USERS ||--o{ NOTIFICATIONS : "primeste"
    USERS ||--o{ REPORTS : "trimite"
    USERS ||--o{ MODERATION_ACTIONS : "executa"
    USERS ||--o{ EMAIL_VERIFICATIONS : "are"
    USERS ||--o{ REFRESH_TOKENS : "are"
```

### 5.2 Tabele

Convenții: `id` de tip `UUID` (excepție: `users.id` rămâne `BIGINT IDENTITY`, ca acum). Toate datele calendaristice sunt `timestamptz`. Ștergerea e soft (`deleted_at`) acolo unde contează istoricul.

**Identitate și facultăți**

| Tabel | Coloane principale | Note |
|---|---|---|
| `faculties` | `id` (ordinea din §5.3), `code` (`ACS`), `slug` (`acs`), `name` | ✅ V6, cu cele 15 facultăți (§5.3) |
| `faculty_email_domains` | `domain` (`stud.acs.upb.ro`, cheie primară), `faculty_id` | ✅ V6; o facultate poate avea mai multe domenii. Un domeniu se dezactivează ștergându-i rândul |
| `users` | `id`, `username`, `email`, `password_hash`, `display_name`, `avatar_key`, `faculty_id`, `role` (`STUDENT`/`ADMIN`), `status` (`PENDING_VERIFICATION`/`ACTIVE`/`SUSPENDED`/`DELETED`), `suspended_until`, `email_verified_at`, `study_year` (`1–4`, `M1`, `M2`), `locale` (`ro`/`en`), `theme` (`light`/`dark`/`system`), `created_at`, `deleted_at` | ✅ V16: `accounts.suspended_until` (null = nu e suspendat, 9999-12-31 = permanent), fără coloana `status`. Înlocuiește `accounts`. `MODERATOR` nu e o coloană: se deduce din `faculty_moderators` |
| `faculty_moderators` | `faculty_id`, `user_id`, `appointed_by`, `created_at` | PK compus; moderatorul acoperă și sub-comunitățile. ✅ V10, cu `account_id` în loc de `user_id`; rândurile pleacă la ștergerea contului |
| `email_verifications` | `id`, `user_id`, `purpose` (`VERIFY_EMAIL`/`RESET_PASSWORD`), `code_hash`, `expires_at`, `attempts`, `consumed_at`, `created_at` | Codul nu se salvează în clar. ✅ V7, mai simplu: `id` (= `verificationId`), `account_id` (unic), `code_hash`, `attempts`, `sent_at`, `expires_at`; doar pentru verificarea emailului, rândul se șterge după cod. `purpose` vine cu resetarea parolei |
| `demo_inbox_messages` | `id`, `request_id`, `to_email`, `subject`, `body`, `created_at` | ✅ V7. Mereu activ: `app.mail.provider` vine odată cu `SmtpMailSender` |
| `refresh_tokens` | `id`, `user_id`, `token_hash`, `expires_at`, `revoked_at`, `replaced_by` | Rotație la fiecare refresh; revocare la logout (suspendarea nu revocă sesiunile: contul doar citește, blocul 4). ✅ V9, mai simplu: cheia e `token_hash` (SHA-256 al tokenului), plus `account_id`, `created_at`, `expires_at`, `used_at`. Un token se folosește o singură dată. Folosit din nou în primul minut (F5 în timpul cererii, Wi-Fi pierdut), primește alt token; mai târziu, înseamnă că a fost copiat și șterge toate sesiunile contului. Logout-ul, parola nouă și ștergerea contului șterg rândurile, deci nu trebuie `revoked_at`/`replaced_by`. Rândurile expirate ale unui cont pleacă la următorul lui login |

**Comunități și conținut**

| Tabel | Coloane principale | Note |
|---|---|---|
| `communities` | `id`, `faculty_id`, `parent_id` (null = comunitatea principală a facultății), `kind` (`FACULTY`/`YEAR`/`COURSE`/`CLUB`/`GENERAL`), `slug`, `name`, `description`, `icon_key`, `banner_key`, `created_by`, `post_count`, `follower_count`, `archived_at`, `created_at` | Maximum 2 niveluri (facultate → sub-comunitate). `UNIQUE(faculty_id, slug)`. ✅ V10 adaugă doar `subreddits.faculty_id`: facultatea creatorului; null (comunitate făcută de admin sau de un cont fără email UPB) = deschisă tuturor, moderată doar de admin. ✅ V11 adaugă `parent_id` și `kind` (tabelul și clasa `Subreddit` își păstrează numele; în API e „communities”). Migrarea face cele 15 comunități principale (`name` = slug-ul facultății, numele afișat = numele întreg al facultății sau codul, când numele trece de 50 de caractere, ca la ETTI și FAIMA; fără creator) și pune comunitățile existente sub ele. Diferențe decise pe 8 decembrie: numele rămân unice global, nu `UNIQUE(faculty_id, slug)`, ca linkurile `/c/acs_an2` să meargă; orice student își face sub-comunitatea sub facultatea lui (an, materie, club; fără tip = club), iar a adminului e `GENERAL`, fără părinte; comunitatea principală nu se șterge; `follower_count` nu e coloană, se numără la cerere |
| `community_follows` | `community_id`, `user_id`, `created_at` | Pentru feed și notificări; poți urmări și comunități din alte facultăți. ✅ V11, cu `account_id`; urmăririle pleacă odată cu contul sau cu comunitatea |
| `posts` | `id`, `community_id`, `author_id`, `type` (`DISCUSSION`/`ANNOUNCEMENT`/`MATERIAL`), `title`, `body` (Markdown), `status` (`PUBLISHED`/`HIDDEN`/`REMOVED`), `pinned_at`, `pinned_by`, `score`, `comment_count`, `ai_summary`, `created_at`, `updated_at`, `edited_at`, `deleted_at` | `score` și `comment_count` sunt denormalizate și se actualizează în aceeași tranzacție cu votul/comentariul. Plus `ai_status`, `ai_checked_at` (§9.3). ✅ V12 adaugă `type` (implicit `DISCUSSION`) și `pinned_at`, fără `pinned_by`: cine a fixat va apărea în jurnalul de moderare (Faza 4). ✅ V15 adaugă `status` (implicit `PUBLISHED`): o postare ascunsă sau scoasă iese din feed-uri, din `post_count` și din locurile fixate |
| `material_details` | `post_id` (PK), `course_name`, `study_year`, `semester` (1/2), `material_kind` (`CURS`/`LABORATOR`/`SEMINAR`/`EXAMEN`/`ALTELE`) | Doar pentru `type = MATERIAL`; alimentează biblioteca de materiale. ✅ V12, altfel decât în plan: coloanele `material_course`, `material_year` (1–6), `material_semester`, `material_kind` (`LECTURE`/`LAB`/`SEMINAR`/`EXAM`/`OTHER`, în engleză ca restul codului) stau pe `posts`, nu într-un tabel separat; un `CHECK` cere toate patru la un material și niciuna la celelalte |
| `attachments` | `id`, `post_id` (null până la publicare), `owner_id`, `kind` (`IMAGE`/`FILE`), `bucket`, `object_key`, `original_name`, `mime_type`, `size_bytes`, `width`, `height`, `filter_id`, `sort_order`, `created_at` | Înlocuiește `posts.image_url`. Permite galerii și mai multe fișiere. ✅ V13, doar pentru fișierele materialelor: `id`, `post_id`, `owner_id`, `object_key`, `original_name`, `mime_type`, `size_bytes`, `created_at`; poza unei postări rămâne în `posts.image_url` până vine galeria, iar `kind`, `bucket`, dimensiunile, filtrul și `sort_order` vin odată cu ea (ordinea e cea a urcării) |
| `comments` | ca acum + `status` (`PUBLISHED`/`HIDDEN`/`REMOVED`), `score`, `ai_status`, `ai_checked_at` | ✅ V15 adaugă `status` (implicit `PUBLISHED`) |
| `post_votes`, `comment_votes` | ca acum | |
| `filters` | ca acum | Lista de filtre pentru serviciul .NET |

**Interacțiune și moderare**

| Tabel | Coloane principale | Note |
|---|---|---|
| `notifications` | `id`, `recipient_id`, `type`, `actor_id`, `community_id`, `post_id`, `comment_id`, `data` (jsonb), `read_at`, `created_at` | Index pe `(recipient_id, read_at, created_at DESC)`. ✅ V14, mai simplu: `faculty_id` în loc de `community_id` și `data` (comunitatea vine din postare), id-ul e și cursorul, deci indexul e `(recipient_id, id DESC)`; notificările pleacă odată cu contul care le primește |
| `reports` | `id`, `reporter_id`, `target_type` (`POST`/`COMMENT`), `target_id`, `faculty_id`, `reason` (`SPAM`/`HARASSMENT`/`INAPPROPRIATE`/`OFF_TOPIC`/`OTHER`), `details`, `status` (`OPEN`/`RESOLVED`/`DISMISSED`), `resolved_by`, `resolution_note`, `created_at`, `resolved_at` | `UNIQUE(reporter_id, target_type, target_id)`; `faculty_id` denormalizat pentru coada fiecărui moderator. ✅ V15, cu `post_id` sau `comment_id` (exact unul, cu cheie străină) în loc de `target_type` + `target_id`, deci două indexuri unice parțiale în loc de `UNIQUE`; `resolved_by`, `resolution_note` și `resolved_at` vin cu coada (blocul 3) |
| `moderation_actions` | `id`, `actor_id`, `action` (`HIDE`/`REMOVE`/`RESTORE`/`PIN`/`UNPIN`/`SUSPEND_USER`/`APPOINT_MOD`/`REVOKE_MOD`/...), `target_type`, `target_id`, `reason`, `created_at` | Jurnal de audit, doar adăugare (append-only). ✅ V15 cu `HIDE`/`REMOVE`/`RESTORE` (și `DISMISS` din blocul 3, fără migrare); V16 adaugă `account_id` și `until` pentru acțiunile adminului pe conturi (`SUSPEND`/`UNSUSPEND`/`APPOINT_MOD`/`REVOKE_MOD`), care apar doar în Audit, aceeași țintă ca `reports` și `faculty_id` pentru jurnalul fiecărei facultăți; `actor_id` e null la ascunderea automată. `notifications.moderation_action_id` duce la acțiune, pentru motiv |

### 5.3 Date inițiale (seed)

- **15 facultăți**, fiecare cu comunitatea ei principală (`kind = FACULTY`).
- **Domenii de email**: toate cele 15 facultăți sunt active din Faza 2, cu domeniul din tabelul de mai jos. Sigur reale sunt `stud.acs.upb.ro` și `stud.etti.upb.ro`; celelalte urmează tiparul `stud.<cod>.upb.ro`. Un domeniu greșit nu strică nimic, pentru că nu se trimit emailuri reale (codurile ajung în Inbox demo). Tabelul permite mai multe domenii pe facultate, deci unul corect sau vechi se adaugă oricând.
- **Filtrele** existente (`None`, `Grayscale`, `Sepia`, `Invert`, `Sketch`, `Pixel`).
- **Date demo** (doar cu profilul `demo`, `DemoDataSeeder`): contul de admin (parola din `ADMIN_PASSWORD`, știută doar de proprietar, pusă din nou la fiecare pornire) și comunitățile `acs_an2`, `pl`, `lsac` cu postări și comentarii de la 4 studenți inventați (`ana_popescu`, `andrei_ionescu`, `vlad_stan`, `maria_dumitru`, cu adrese `@seed.upb-unify.invalid`), în conturile cărora nu se poate intra. La fiecare pornire se adaugă ce lipsește; ce au scris vizitatorii rămâne. Comunitățile sunt deocamdată simple; în Faza 3 trec sub ACS.
- **Decis pe 7 decembrie:** fără conturi demo comune (`student.acs`, `mod.acs`) și fără `POST /auth/demo-login`. Vizitatorii își fac cont cu o adresă inventată pe domeniul unei facultăți (de exemplu `mihai.marcu@stud.etti.upb.ro`) și iau codul din Inbox demo, ca un student adevărat.

| Cod (în interfață) | Slug | Facultatea de… | Domeniu email |
|---|---|---|---|
| IE | `ie` | Inginerie Electrică | `stud.ie.upb.ro` după tipar |
| ENERG | `energ` | Energetică | `stud.energ.upb.ro` după tipar |
| ACS | `acs` | Automatică și Calculatoare | `stud.acs.upb.ro` ✅ |
| ETTI | `etti` | Electronică, Telecomunicații și Tehnologia Informației | `stud.etti.upb.ro` ✅ |
| IMM | `imm` | Inginerie Mecanică și Mecatronică | `stud.imm.upb.ro` după tipar |
| FIIR | `fiir` | Inginerie Industrială și Robotică | `stud.fiir.upb.ro` după tipar |
| ISB | `isb` | Ingineria Sistemelor Biotehnice | `stud.isb.upb.ro` după tipar |
| TR | `tr` | Transporturi | `stud.tr.upb.ro` după tipar |
| IA | `ia` | Inginerie Aerospațială | `stud.ia.upb.ro` după tipar |
| SIM | `sim` | Știința și Ingineria Materialelor | `stud.sim.upb.ro` după tipar |
| ICB | `icb` | Inginerie Chimică și Biotehnologii | `stud.icb.upb.ro` după tipar |
| ILS | `ils` | Inginerie în Limbi Străine | `stud.ils.upb.ro` după tipar |
| FSA | `fsa` | Științe Aplicate | `stud.fsa.upb.ro` după tipar |
| IM | `im` | Inginerie Medicală | `stud.im.upb.ro` după tipar |
| FAIMA | `faima` | Antreprenoriat, Ingineria și Managementul Afacerilor | `stud.faima.upb.ro` după tipar |

- Interfața folosește doar codurile din prima coloană. Când o facultate are două abrevieri, se folosește cea mai lungă: ENERG (nu EN), ACS (nu AC), TR (nu T), FSA (nu SA), FAIMA (nu AIMA). Variantele scurte nu apar nicăieri. Toate codurile sunt cu majuscule: V6 scria `Tr`, V11 l-a făcut `TR` (decis pe 8 decembrie).
- FIIR și ICB au avut alte denumiri (IMST, CASM). Dacă unii studenți au încă adrese pe un domeniu vechi, se adaugă și acela în `faculty_email_domains`, pentru că tabelul permite mai multe domenii per facultate.

---

## 6. Autorizare

### 6.1 Matricea de permisiuni

| Acțiune | Vizitator | Student (altă facultate) | Student (facultatea comunității) | Moderator (facultatea) | Admin |
|---|:-:|:-:|:-:|:-:|:-:|
| Vede landing page | ✅ | ✅ | ✅ | ✅ | ✅ |
| Vede comunități, postări, materiale | ❌ (până în Faza 5: ✅, decis pe 7 decembrie, ca demo-ul să se poată vedea fără cont) | ✅ | ✅ | ✅ | ✅ |
| Urmărește o comunitate | ❌ | ✅ | ✅ | ✅ | ✅ |
| Raportează o postare sau un comentariu | ❌ | ✅ | ✅ | ✅ | ✅ |
| Postează o discuție sau un material | ❌ | ❌ | ✅ | ✅ | ✅ |
| Comentează, votează | ❌ | ❌ | ✅ | ✅ | ✅ |
| Postează un **anunț** | ❌ | ❌ | ❌ | ✅ | ✅ |
| Fixează postări (max. 3 per comunitate) | ❌ | ❌ | ❌ | ✅ | ✅ |
| Creează, editează, arhivează sub-comunități | ❌ | ❌ | ❌ | ✅ | ✅ |
| Ascunde, șterge, restaurează conținut; rezolvă rapoarte | ❌ | ❌ | ❌ | ✅ | ✅ |
| Editează sau șterge propriul conținut | ❌ | — | ✅ | ✅ | ✅ |
| Suspendă utilizatori, numește moderatori | ❌ | ❌ | ❌ | ❌ | ✅ |
| Gestionează facultăți și domenii de email | ❌ | ❌ | ❌ | ❌ | ✅ |

**Reguli suplimentare**

- Un cont `PENDING_VERIFICATION` se poate loga, dar e redirecționat la verificare și nu are acces la conținut. Construit (V7): login-ul cu parola corectă răspunde `403 EMAIL_NOT_VERIFIED`, iar contul nu primește token până la cod (§8.1).
- Un cont `SUSPENDED` poate citi, dar nu poate participa până la `suspended_until`. ✅ Blocul 4 al Fazei 4: `PermissionService.requireActive` refuză (403, cu data) postarea, comentariul, votul, raportul, editarea propriei postări sau comentariu, comunitățile noi și deciziile moderatorului; ștergerea propriului conținut (și a comunității goale) rămâne voie. Ștergerea contului așteaptă sfârșitul suspendării, pentru că eliberează emailul pentru un cont nou.
- Rolul de moderator se verifică prin `faculty_moderators`, cu cache Caffeine de 1 minut. Construit (V10): fără cache, o căutare pe cheia primară, deci numirea și scoaterea au efect imediat.
- Construit în Faza 2 (partea 4): participarea pe facultate, moderatorii numiți de admin pe pagina `/admin`, ștergerea de către moderator sau admin (apare tot ca `[deleted]`) și editarea comunităților facultății. ✅ Din blocul 2 al Fazei 4, ștergerea rămâne a autorului: moderatorul sau adminul ascunde, scoate (cu motiv) și restaurează (§8.4). ✅ Anunțurile și fixarea (Faza 3, blocul 2): un anunț îl postează doar un moderator al facultății comunității sau adminul (într-o comunitate deschisă tuturor, doar adminul), iar fixarea are aceeași regulă. Ascunderea și restaurarea au venit în blocul 2 al Fazei 4.
- Rolul `ADMIN` nu se poate obține din interfață; se setează direct în DB sau prin seed.

### 6.2 Implementare

```java
// în servicii, nu în controllere
permissionService.requireParticipation(account, community);  // 403 FORBIDDEN: „Only ACS students can ...”
if (!author && !permissionService.canModerate(account, community)) throw new ForbiddenException(...);
```

În controllere se poate folosi și `@PreAuthorize("@perm.canModerate(#slug)")` pentru claritate, dar verificarea care contează e cea din serviciu.

Construit: `PermissionService` (`isAdmin`, `canParticipate`, `canModerate`, `requireParticipation`, `requireAdmin`) e chemat din `PostService`, `PostVoteService`, `CommentService`, `SubredditService` și `ModeratorService`. Postarea și comentariul se verifică înaintea pozei și a AI-ului. Retragerea unui vot vechi (`none`) nu se verifică. Frontend-ul are aceleași reguli în `utils/permissions.js`, doar ca să știe ce butoane arată (`/auth/me` dă `role` și `moderatorOf`, postările și comunitățile dau `faculty`).

---

## 7. API v1 — rezumat

Toate rutele au prefixul `/api/v1`. Listele folosesc paginare pe cursor: `?cursor=<opac>&limit=20` → `{ items, nextCursor }`. Documentația completă e generată automat cu springdoc la `/swagger-ui.html`.

| Zonă | Metodă și rută | Cine |
|---|---|---|
| **Meta** | `GET /meta` → `{ demoMode, faculties, filters }` | public; vine odată cu `SmtpMailSender`, când modul demo devine opțional. Până atunci, `GET /faculties` și `GET /filters` |
| **Auth** | `POST /auth/register` → `201 { verificationId, email }` ✅ | public |
| | `POST /auth/verify` `{ verificationId, code }` → `{ accessToken, refreshToken, user }` ✅ | public, rate limit |
| | `POST /auth/resend-code` `{ verificationId }` → `204` ✅ | public, rate limit |
| | `POST /auth/login` ✅ · `POST /auth/refresh` `{ refreshToken }` → tokeni noi ✅ · `POST /auth/logout` `{ refreshToken }` → `204` ✅ | public (refresh și logout merg și cu access token-ul expirat) |
| | `POST /auth/forgot-password` → `{ requestId }` · `POST /auth/reset-password` | public |
| **Inbox demo** | `GET /demo-inbox?requestId=…` → `[{ to, subject, body, createdAt }]` ✅ | doar în mod demo (azi mereu, până la `SmtpMailSender`) |
| **Eu** | `GET/PATCH /me` · `PUT /me/password` · `PUT /me/avatar` · `DELETE /me` | logat |
| **Facultăți** | `GET /faculties` → `[{ code, slug, name, domains }]` ✅ · `GET /faculties/{slug}` | public (pagina de înregistrare arată facultatea dedusă din email) · logat |
| **Comunități** | `GET /communities` ✅ (toate, cu `kind`, `parent`, `followerCount`, `following`) · `GET /communities/{name}` ✅ · `GET /communities/by-creator/{username}` ✅ | public |
| | `POST /communities` `{ name, displayName, description, iconUrl?, kind? }` ✅ · `PUT/DELETE /communities/{name}` ✅ | student (sub facultatea lui) / creator sau moderator |
| | `PUT/DELETE /communities/{name}/follow` → comunitatea, cu numărul nou ✅ | logat |
| **Feed** | ✅ `GET /posts?scope=ALL\|FACULTY\|FOLLOWING&sort=NEW\|HOT\|TOP&type=&cursor=` (în loc de `/feed`; valorile cu majuscule, ca `type`), câte 20 | public; `FACULTY` și `FOLLOWING` cer login (401), adminul n-are facultate și primește o listă goală |
| **Postări** | `GET /communities/{name}/posts` ✅ · `GET /posts/{id}` ✅ (câmpul `community`; `POST /posts` primește `community` în formular) | public |
| | `POST /communities/{id}/posts` · `PATCH/DELETE /posts/{id}` | membru facultate / autor |
| | `PUT /posts/{id}/vote` `{ value: -1\|0\|1 }` | membru facultate |
| | `POST /posts` primește și `type` (`DISCUSSION` implicit, `MATERIAL`, `ANNOUNCEMENT`), iar la material `courseName`, `studyYear`, `semester`, `materialKind` ✅; răspunsul are `type`, `pinned`, `material` ✅ | membru facultate; anunț: moderator |
| | `PUT/DELETE /posts/{id}/pin` → postarea ✅ | moderator |
| **Materiale** | `GET /faculties/{slug}/materials?year=&course=&kind=`. ✅ Fără filtre pe server: cele mai noi 200 de materiale ale facultății, filtrate în pagină; 404 la o facultate necunoscută | public până în Faza 5 |
| **Upload** | `POST /uploads` (multipart, `kind`, `filterId?`) → `{ attachmentId, previewUrl }`. ✅ Deocamdată doar fișiere de material: `POST /uploads` (multipart `file`) → 201 `{ id, name, size, mimeType }`; `POST /posts` primește `attachmentIds` (max. 5, doar la `MATERIAL`, doar fișierele tale încă nefolosite), iar postările au `attachments` | logat |
| | `GET /attachments/{id}/download` → 302 către URL semnat (5 min) ✅; 404 la un fișier încă nepublicat sau al unei postări șterse | public până în Faza 5 (decis pe 7 dec.) |
| **Comentarii** | `GET /posts/{id}/comments` · `POST /posts/{id}/comments` | logat / membru |
| | `PATCH/DELETE /comments/{id}` · `PUT /comments/{id}/vote` | autor / membru |
| **Notificări** | `GET /notifications` · `GET /notifications/unread-count` | logat |
| | `POST /notifications/read` `{ ids \| all }` | logat |
| **Rapoarte** | `POST /reports` ✅ `{ targetType: POST\|COMMENT, targetId, reason, details? }` → `201`; `409 ALREADY_REPORTED` la al doilea raport, 400 pe propriul conținut sau pe unul care nu mai e public; 20 pe oră | logat, și din altă facultate |
| **Moderare** | `GET /mod/{cod}/reports` ✅ coada facultății: rapoartele deschise, o intrare pe țintă, cu motivele numărate | moderator |
| | `POST /mod/{targetType}/{id}/hide\|remove\|restore\|dismiss` ✅ ca `/mod/posts/{id}/…` și `/mod/comments/{id}/…`, cu `{ reason? }` (obligatoriu la remove) → `204`; 400 la o trecere care nu e permisă (§11.2 din userflow). `dismiss` e „Păstrează” din coadă și ține locul lui `POST /mod/reports/{id}/resolve` | moderator |
| | `GET /mod/{cod}/log?cursor=` ✅ jurnalul facultății, câte 20, cele mai noi primele | moderator |
| **Admin** | `GET/POST/PATCH /admin/faculties` · `…/domains` | admin |
| | `PUT/DELETE /admin/faculties/{id}/moderators/{userId}` | admin |
| | ✅ `GET /admin/moderators` · `PUT/DELETE /admin/faculties/{cod}/moderators/{username}` → `204` (construit așa, cu codul și numele, pentru pagina `/admin`) | admin |
| | ✅ `GET /admin/users?q=` · `POST /admin/users/{username}/suspend\|unsuspend` (corpul `{ days: 1\|7\|30 sau lipsă = permanent, reason }`) | admin |
| | ✅ `GET /admin/audit?actor=&action=&faculty=&from=&to=&cursor=` (construit ca `/audit`) | admin |
| **Health** | `GET /actuator/health` | public (pentru monitorizare) |

---

## 8. Fluxuri tehnice cheie

### 8.1 Înregistrare și verificare (Inbox demo)

```mermaid
sequenceDiagram
    autonumber
    actor S as Student
    participant FE as SPA
    participant API as Spring API
    participant DB as Postgres

    S->>FE: email, username, nume afișat, parolă
    FE->>API: POST /auth/register
    API->>DB: caută domeniul în faculty_email_domains
    alt domeniu necunoscut sau inactiv
        API-->>FE: 422 EMAIL_DOMAIN_NOT_ALLOWED
    else domeniu valid
        API->>DB: INSERT users (PENDING_VERIFICATION, faculty_id din domeniu)
        API->>DB: INSERT email_verifications (hash cod, expiră în 15 min)
        API->>DB: MailSender → INSERT demo_inbox_messages
        API-->>FE: 201 { verificationId }
        FE-->>S: pagina „Verifică-ți emailul” + buton „Deschide Inbox demo”
        S->>FE: deschide Inbox demo
        FE->>API: GET /demo-inbox?requestId=verificationId
        API-->>FE: emailul cu codul
        S->>FE: introduce codul
        FE->>API: POST /auth/verify { verificationId, code }
        API->>DB: verifică hash, expirare, încercări → ACTIVE
        API-->>FE: 200 { accessToken, refreshToken, user }
    end
```

**Reguli pentru cod:** 6 cifre generate cu `SecureRandom`, salvate ca hash, valabile 15 minute, maximum 5 încercări. Retrimiterea are un cooldown de 60 s și o limită de 5 pe oră.

**Trecerea la email real:** se adaugă `SmtpMailSender implements MailSender`, se setează `app.mail.provider=smtp` și se dezactivează endpoint-ul `/demo-inbox`. Restul codului rămâne neschimbat.

**Securitatea Inbox-ului demo:** `verificationId`/`requestId` e un UUID aleator, primit doar de browserul care a făcut cererea, așa că nimeni nu poate citi inbox-ul altcuiva ghicind un email. `forgot-password` răspunde mereu cu `202 { requestId }`, chiar dacă emailul nu există, ca să nu dezvăluie ce conturi există.

**Cum e construit (V7, Faza 2 partea 2):**

- Starea contului e `accounts.email_verified_at` (null = așteaptă codul), nu o coloană `status`. Conturile existente la migrare au fost marcate verificate.
- `POST /auth/register` → `201 { verificationId, email }`, fără token. `POST /auth/verify` → `200 { accessToken, refreshToken, user }`, ca login-ul.
- Login cu parola corectă pe un cont neverificat → `403 EMAIL_NOT_VERIFIED` cu `verificationId` și `email`, iar frontend-ul merge la `/verify`. Verificarea e după parolă, nu în `UserDetails.isEnabled()`: Spring verifică `isEnabled` înaintea parolei, deci oricine ar afla ce conturi sunt neverificate și le-ar putea trimite coduri.
- `email_verifications` are un singur rând pe cont (`id` = `verificationId`). Un cod cerut din nou în primul minut (de exemplu la încă un login) nu pleacă; rămâne cel vechi. Rândul se șterge după cod.
- Încercarea se numără cu un singur `UPDATE ... WHERE attempts < 5` înainte de comparare, ca cereri trimise în paralel să nu primească fiecare câte 5. Coduri de eroare: `INVALID_CODE` (cu încercările rămase), `CODE_EXPIRED` (15 minute trecute sau 5 greșeli), `404` dacă codul a fost deja folosit.
- `POST /auth/resend-code` → `204`; în primul minut `429`. `/auth/verify` și `/auth/resend-code` au și limită pe IP (30/min).
- Scurtături, cu pragul de schimbare: limita de 5 retrimiteri pe oră nu există (vine cu emailul real, când un email chiar costă); conturile neconfirmate își țin numele și emailul (cine revine se loghează și primește alt cod; cu email real, un job le șterge după o zi); mesajele din `demo_inbox_messages` nu se șterg.

### 8.2 Upload și publicare

Upload-ul e separat de publicare. Fișierele se urcă pe rând (cu bară de progres), iar publicarea leagă doar ID-urile.

```mermaid
sequenceDiagram
    autonumber
    actor S as Student
    participant FE as SPA
    participant API as Spring API
    participant IMG as Image Processor
    participant ST as Supabase Storage
    participant DB as Postgres

    loop pentru fiecare poză / fișier
        FE->>API: POST /uploads (multipart, kind, filterId?)
        API->>API: validare (magic bytes, mărime, dimensiuni)
        opt IMAGE cu filtru
            API->>IMG: POST /api/filter (timeout 5 s)
            IMG-->>API: imagine filtrată (la eroare: fără filtru)
        end
        API->>API: redimensionare + optimizare, fără EXIF
        API->>ST: PutObject (media/ sau materials/)
        API->>DB: INSERT attachments (post_id = NULL)
        API-->>FE: { attachmentId, previewUrl }
    end
    S->>FE: Publică
    FE->>API: POST /communities/{id}/posts { type, title, body, attachmentIds, material? }
    API->>API: permisiuni + filtru rapid (regex)
    API->>DB: o tranzacție: INSERT post, UPDATE attachments, post_count++
    API-->>FE: 201 PostDto
    API-)API: PostCreatedEvent (după commit, async)
    Note over API: notificări + moderare AI (Ollama, §9)
```

Un job programat (`@Scheduled`, zilnic) șterge atașamentele care nu au fost legate de nicio postare în 24 de ore, atât din DB cât și din Storage.

✅ Făcut în blocul 3 al Fazei 3, pentru fișierele materialelor: formularul urcă fiecare fișier imediat ce e ales (starea „Uploading…”, fără procente) și ține Publish oprit până termină. Legarea e un singur `UPDATE ... WHERE post_id IS NULL AND owner_id = autor`, în tranzacția postării: dacă nu se leagă toate, postarea nu se salvează. Jobul rulează la 03:30. Ștergerea unei postări sau a unui cont șterge rândurile cu `DELETE ... RETURNING object_key`, iar obiectele din bucket după commit. Cote: 50 MB pe cont pe zi și 500 MB în total pe demo (planul Free are 1 GB).

### 8.3 Notificări

- **Fan-out la scriere.** Un anunț în comunitatea principală a facultății creează câte o notificare pentru fiecare membru `ACTIVE` al facultății, cu un singur `INSERT … SELECT`. Un anunț într-o sub-comunitate notifică doar urmăritorii ei. Pentru volumul unui demo e simplu și rapid. La scară mare s-ar trece la fan-out la citire.
- **Livrare prin polling:** `GET /notifications/unread-count` la fiecare 30 s, doar cât tab-ul e vizibil (TanStack Query). Trecerea la SSE e o îmbunătățire post-MVP.
- Tipurile de notificări și destinatarii sunt în [userflow.md §7](userflow.md#7-notificări).

✅ Făcut în blocul 1 al Fazei 4. Notificările pentru comentarii și anunțuri se scriu după commit, din `CommentService` și `PostService`, în tranzacția lor: dacă scrierea lor cade, doar se scrie în log. Numirea unui moderator își scrie notificarea în aceeași tranzacție (un singur rând). Anunțul ajunge la studenții cu email verificat ai facultății și la urmăritorii comunității. Polling-ul e un `setInterval` în `NotificationBell` (TanStack Query n-a intrat în proiect), iar pagina care marchează citite trimite un eveniment ca clopoțelul să renumere imediat. Notificările despre o postare sau un comentariu șters nu se mai arată și nu se numără. Shortcut: notificările vechi nu se șterg; la un demo tabelul rămâne mic.

### 8.4 Raportare și moderare

1. `POST /reports` creează un raport `OPEN` (un utilizator poate raporta o țintă o singură dată).
2. De la **10 rapoarte distincte** (decis pe 13 decembrie, în loc de 5), ținta e ascunsă automat (`HIDDEN`) până o vede un moderator.
3. Moderatorul facultății vede raportul în coadă și alege: **păstrează** (`DISMISSED`), **ascunde** (`HIDDEN`, reversibil) sau **șterge** (`REMOVED`, cu motiv).
4. Fiecare acțiune scrie în `moderation_actions` și notifică autorul și raportorul.

✅ Blocul 2 al Fazei 4: rapoartele, ascunderea automată la 10 și Hide / Remove / Restore direct din pagina postării. Ținta se citește blocată (`SELECT … FOR UPDATE`), ca un raport și o decizie simultane să nu schimbe de două ori starea sau `post_count`. Ascunderea și scoaterea închid rapoartele deschise ca `RESOLVED`, restaurarea ca `DISMISSED`; ascunderea automată le lasă deschise pentru coadă. `HIDDEN` îl văd autorul și moderatorii (cu un banner), `REMOVED` nimeni: ceilalți văd `[removed]`, iar comentariile rămân. Fișierele unei postări ascunse le descarcă doar autorul și moderatorii. Autorul primește `CONTENT_MODERATED`, fără numele moderatorului. Pragul e același pentru postări și comentarii și numără doar conturile mai vechi de 3 zile: în demo oricine își face cont pe loc, iar 10 conturi noi ar putea ascunde orice. Rapoartele conturilor noi se păstrează pentru coadă. Remove șterge și poza și fișierele postării, ca ștergerea autorului, pentru că nu se mai restaurează. Coada `/mod`, jurnalul și `REPORT_RESOLVED` pentru raportor vin în blocul 3.

✅ Blocul 3 al Fazei 4: coada `/mod/{cod}` și jurnalul (userflow §8.2). Coada se citește dintr-o singură interogare, cu ținta, autorul și comunitatea încărcate odată, și se grupează pe țintă în serviciu; ce a șters autorul nu mai apare. Shortcut: coada nu e paginată, pentru că moderatorii o golesc; de paginat dacă ajunge la mii de rapoarte. „Păstrează” e acțiunea `DISMISS`: merge doar pe ce e publicat și are rapoarte deschise, le închide ca `DISMISSED` și scrie în jurnal, fără notificare pentru autor. Orice decizie care închide rapoarte (și cele din pagina postării) trimite `REPORT_RESOLVED` raportorilor, după commit. Jurnalul e paginat cu cursor, pe indexul `(faculty_id, id DESC)` din V15.

✅ Blocul 4 al Fazei 4: panoul de admin (userflow §9). Suspendarea e o coloană (`accounts.suspended_until`, V16), nu o stare: expiră singură, fără job. Numirile și scoaterile de moderatori, suspendările și ridicările lor se scriu tot în `moderation_actions`, cu ținta `account_id`; jurnalul `/mod` le lasă deoparte (`account_id IS NULL`), iar Audit-ul le citește pe toate, cu filtre opționale și același cursor. Datele din filtrul de interval sunt zile în ora României; fără interval, limitele sunt 1970 și 9999, pentru că Postgres nu știe tipul unui parametru dată null. Căutarea conturilor ia literal `_` și `%`. `Account` are `@DynamicUpdate`, ca o salvare de profil simultană să nu rescrie `suspended_until`. Shortcut: căutarea întoarce primele 20 de potriviri, fără paginare.

### 8.5 Sortarea feed-ului

| Sortare | Formula | Index |
|---|---|---|
| **Noi** | `ORDER BY created_at DESC, id DESC` | `(community_id, created_at DESC)` |
| **Populare** | `score / power(ore_de_la_publicare + 2, 1.5)` (stil Hacker News, calculat în query) | Se calculează la cerere; suficient pentru volumul unui demo |
| **Top** | `ORDER BY score DESC`, cu filtrul `created_at > now() - interval '7 days'` | `(community_id, score DESC)` |

✅ Construit în Faza 3, blocul 4, pentru feed-ul principal: scorul se adună din `post_votes` la fiecare cerere (încă fără coloana `posts.score`), iar cursorul ține momentul primei pagini și câte postări au venit. Postările noi nu mută paginile; un vot dat între două pagini poate muta o postare, iar pagina n-o arată de două ori. Indexurile din tabel vin odată cu `posts.score`, când volumul o cere. Feed-ul unei comunități rămâne pe Noi, cu cursorul (createdAt, id).

Postările fixate și anunțurile recente (sub 7 zile) apar mereu primele în comunitate. ✅ Construit în V12: prima pagină a comunității începe cu ele (cele fixate, cea fixată ultima sus, apoi anunțurile, cel mai nou sus), iar paginile cu cursor nu le mai repetă. Cel mult 3 fixate per comunitate; două fixări simultane se așteaptă una pe alta (blocare pe rândul comunității).

---

## 9. Stratul AI (Ollama)

> **Decizie:** **Ollama**, rulat local pe serverul propriu, e furnizorul principal pentru cenzură și rezumate, cum a cerut coordonatorul de licență. **Gemini** rămâne ca rezervă (variantă hibridă), pentru cazul în care modelul local e prea lent sau cade. Ambii furnizori stau în spatele interfeței `AiProvider`. Codul Gemini actual din `AiService` rămâne în proiect până devine `GeminiProvider`. Doar când se folosește rezerva, textul pleacă la un furnizor extern.

### 9.1 Situația actuală

`AiService` apelează `gemini-3.5-flash-lite` pentru:

1. un **rezumat** al postării, la creare;
2. **cenzurarea** titlului și a conținutului (LLM-ul rescrie textul cu `*`), la postări și comentarii.

**Probleme:**

- Apelurile sunt sincrone (`.join()`), așa că crearea unei postări așteaptă 3 apeluri externe.
- LLM-ul **rescrie** textul utilizatorului, deci poate altera conținut legitim.
- Cheia API e trimisă în query string (`?key=`), deci poate ajunge în loguri.
- Promptul complet, cu conținutul utilizatorului, e logat la nivel INFO.
- Furnizorul e scris direct în cod.

### 9.2 Ce se schimbă

```java
public interface AiProvider {
    AiResult generate(AiRequest request); // system, prompt, maxTokens, temperature, jsonSchema
}
// ai.provider = ollama | none   (none = fără AI, doar filtrul regex)
```

| Caz de utilizare | Comportament propus |
|---|---|
| **Moderare** | **Clasifică** textul și nu-l mai rescrie: `{ verdict: OK \| FLAG \| BLOCK, categories[], confidence }`, cu ieșire JSON structurată. `FLAG` creează un raport automat pentru moderatori. `BLOCK` ascunde conținutul și notifică autorul. Rulează asincron, după filtrul regex sincron |
| **Rezumat (TL;DR)** | Doar pentru postări de peste ~800 de caractere, asincron. Apare în UI când e gata |
| **Fallback** | Dacă AI-ul cade, conținutul rămâne publicat (filtrul regex a rulat deja). Erorile se loghează fără conținutul utilizatorului |

### 9.3 Ollama în practică

| Subiect | Decizie |
|---|---|
| Rulare | Container `ollama/ollama` în același Docker Compose, doar în rețeaua internă. **Ollama nu are autentificare**, deci portul 11434 nu se expune niciodată public |
| Model | Model mic multilingv, 3–4B parametri, cuantizat Q4 (~3 GB RAM). Se alege prin testul din §9.4, dintre modelele disponibile atunci în biblioteca Ollama |
| Resurse | `cpus: 2`, `mem_limit: 8g`, `OLLAMA_NUM_PARALLEL=1` (o cerere pe rând, restul așteaptă la coadă) |
| Model ținut în memorie | `OLLAMA_KEEP_ALIVE=-1`, ca să nu se reîncarce modelul la fiecare cerere |
| Apel | `POST /api/chat`, `stream: false`, `format` = JSON Schema (ieșire structurată), `temperature: 0` la moderare |
| Timeout | 60 s per cerere; la depășire sau eroare, ținta rămâne `PENDING` |
| Reîncercare | Coloanele `ai_status` (`PENDING`/`OK`/`FLAGGED`/`BLOCKED`/`FAILED`) și `ai_checked_at` pe `posts` și `comments`. Un job `@Scheduled` reia la 5 min tot ce e `PENDING` de peste 5 min, de maximum 3 ori, apoi marchează `FAILED` |
| Executor în Spring | Pool dedicat cu 1–2 fire pentru AI, separat de cel general, ca un val de postări să nu întârzie notificările |
| Viteză așteptată | Pe CPU ARM, câteva secunde până la zeci de secunde per cerere. Acceptabil, pentru că totul rulează în fundal |
| Prompt injection | Textul utilizatorului stă într-un bloc delimitat în prompt, iar răspunsul se validează cu JSON Schema. Un răspuns invalid devine `FAILED` și nu declanșează nicio acțiune. În cel mai rău caz conținutul rămâne publicat (filtrul regex a rulat deja) și poate fi raportat |

### 9.4 Alegerea modelului (mini-benchmark)

1. Un set de 30–50 de texte în română: normale, toxice, la limită, cu leetspeak sau ironie, plus câteva postări lungi pentru rezumat. Fiecare primește manual verdictul corect.
2. 2–3 modele candidate de 3–4B, rulate pe VM cu promptul final.
3. Pentru fiecare: acuratețea verdictului față de etichetarea manuală, timpul mediu și p95, RAM-ul folosit, calitatea rezumatelor (notă 1–5).
4. Se alege cel mai bun compromis. Tabelul cu rezultate intră în lucrarea de licență, ca justificare.

---

## 10. Stocarea fișierelor

| Bucket | Acces | Conținut | Limite |
|---|---|---|---|
| `media` | **public** (citire prin URL direct) | poze din postări, avatare, iconuri și bannere de comunitate | imagine ≤ 5 MB, ≤ 10 per postare; redimensionată la max. 1000 px. Bucket-ul primește doar JPEG și PNG de max. 5 MB |
| `materials` | **privat** | PDF, DOCX, PPTX, XLSX, ZIP, imagini | fișier ≤ 25 MB, ≤ 5 per postare (Supabase Free acceptă max. 50 MB per fișier). ✅ Deocamdată ≤ 10 MB și fără imagini: o poză merge în câmpul de imagine al postării, care îi scoate EXIF-ul |

- **Chei:** `media/posts/{yyyy}/{mm}/{uuid}.jpg` (sau `.png` dacă imaginea are transparență), `materials/{facultySlug}/{uuid}/{nume-original-sanitizat}`. ✅ Cheia unui material e `materials/{uuid}.{ext}`: numele original stă în `attachments.original_name` și ajunge în `Content-Disposition`, iar o postare mutată nu cere mutarea fișierului.
- **Descărcare materiale:** `GET /attachments/{id}/download` verifică dacă utilizatorul e logat și răspunde cu `302` către un URL semnat valabil 5 minute. ✅ Până în Faza 5 descarcă și vizitatorii, ca la citire. Linkul e semnat cu `S3Presigner` (SigV4, path style), cu `response-content-disposition=attachment; filename*=UTF-8''...`. Local (`app.storage.provider=local`) linkul e unul simplu, sub `/files/`.
- **Validare:** tipul se verifică după magic bytes, nu după extensie sau `Content-Type`. Arhivele ZIP nu se dezarhivează pe server.
- **Configurare SDK:** `S3Client.builder().endpointOverride(URI.create(STORAGE_ENDPOINT)).forcePathStyle(true)`. Dacă după actualizarea AWS SDK apar erori de checksum la upload, se setează `requestChecksumCalculation(WHEN_REQUIRED)`.

---

## 11. Securitate

| Zonă | Măsură |
|---|---|
| Parole | **BCrypt** (cost 12). `@ValidPassword` cere 8–64 caractere, cu cel puțin o literă mare și o cifră. În plus, parola are max. 72 de bytes în UTF-8, cât citește BCrypt (litere ca ă sau ș ocupă câte 2) |
| Tokeni | Access JWT de 30 min (HS256, `JWT_SECRET` ≥ 256 biți din env) + refresh token opac de 14 zile, cu rotație, salvat ca hash în DB. ✅ V9. Frontend-ul cere un access token nou la 90% din viața lui (un GET cu token expirat primește răspunsul anonim, fără 401) și, ca plasă, la un 401. Taburile fac refresh pe rând (`navigator.locks`), pentru că împart refresh token-ul și serverul ar lua o a doua folosire drept furt. Logout-ul într-un tab îi deloghează și pe celelalte (evenimentul `storage`) |
| Stocare tokeni în browser | Access token în memorie, refresh token în `localStorage`. *Compromis acceptat pentru demo; cu un domeniu propriu comun pentru frontend și API se poate trece la cookie `httpOnly`* |
| CORS | Doar `https://upb-unify.netlify.app` și `http://localhost:5173` |
| Rate limiting | `register` 5/oră/IP · `verify` 10/15 min · `login` 10/min · `uploads` 30/oră · `reports` 20/oră |
| Supabase | **Data API dezactivat** (Settings → API), pentru că aplicația nu-l folosește. În plus, migrarea V1 activează RLS fără politici pe tabelele aplicației. Tabelul `flyway_schema_history` nu poate primi RLS dintr-o migrare (Flyway îl ține blocat), de aceea contează dezactivarea Data API. Spring se conectează cu rolul `postgres` și ocolește RLS. Cheile `service_role` și cele S3 stau doar pe server |
| Conținut | Markdown randat cu `react-markdown` **fără HTML brut**; React face escaping implicit; CSP pe Netlify |
| Fișiere | Validare după magic bytes, reîncodarea imaginilor (elimină EXIF/GPS), materiale servite prin URL semnat cu `Content-Disposition: attachment` |
| Loguri | Fără parole, tokeni, coduri sau conținutul complet al postărilor |
| AI | Ollama rulează doar în rețeaua internă Docker (nu are autentificare proprie); răspunsurile modelului se validează cu JSON Schema (§9.3) |
| Secrete | Fișier `.env` pe VM (deja în `.gitignore`); secrete GitHub Actions pentru CI |
| Ștergere cont | Cere parola. Rândul contului rămâne (postările îl referă), dar e marcat șters, iar numele și emailul devin `deleted-<id>`. Postările și comentariile lui se marchează șterse și apar ca `[deleted]` (postările ies din feed), iar răspunsurile celorlalți rămân la locul lor. Pozele lui se șterg din storage, iar comunitățile lui în care nu s-a postat niciodată se șterg și ele. Numele și emailul se pot folosi din nou |
| Disclaimer | În footer: *„Proiect studențesc, neafiliat oficial cu Universitatea Politehnica din București.”* |

---

## 12. Infrastructură și deploy

### 12.1 Medii

| Mediu | Frontend | Backend | DB și Storage |
|---|---|---|---|
| **Local** | `npm run dev` (proxy Vite către `:8080`) | `mvnw spring-boot:run` (profilul `local`) | Postgres 17 în Docker · fișiere pe disc (`LocalFileStorageService`, folderul `./data/uploads`) · Ollama în Docker, opțional |
| **Teste** | Vitest | JUnit + Testcontainers (Postgres local) | container efemer |
| **Producție (demo)** | Netlify | VM Azure | Supabase `unify-prod` (Postgres + Storage) |

**Dezvoltarea locală nu are nevoie de niciun cont**: totul rulează în Docker pe calculatorul tău.

- Supabase e tot Postgres, deci aceleași migrări Flyway rulează identic. Trecerea pe Supabase înseamnă doar alte variabile de mediu.
- `StorageService` are două implementări: `LocalFileStorageService` (local) și `S3StorageService` (Supabase). Calea S3 se testează când conectăm Supabase.
- Un proiect Supabase `unify-dev` rămâne opțional, dacă vrei să încerci Storage-ul real înainte de deploy.

### 12.2 VM-ul (Azure for Students)

- **Mărime:** `Standard_B2ats_v2` (2 vCPU, 1 GB RAM, x64), Ubuntu 24.04, disc Premium SSD P6 de 64 GB, regiunea **Belgium Central**. Mărimea și discul intră în serviciile gratuite ale contului de student (750 de ore pe lună, 12 luni); IP-ul public, ~3,65 $ pe lună, se plătește din credit.
- **De ce Azure:** VM-ul Oracle A1 nu s-a putut crea („Out of host capacity” în Frankfurt). Abonamentul de student permite doar 5 regiuni, iar mărimile gratuite există doar în Belgium Central și Sweden Central. Belgium e mai aproape de Supabase (Frankfurt).
- **Memorie:** 1 GB RAM plus un fișier swap de 2 GB. Backend-ul rulează cu `-Xmx384m`, serviciul .NET cu o limită de 384 MB.
- **Rețea:** grupul de securitate `upb-unify-nsg` lasă deschise doar porturile 22 (SSH, doar cu cheie), 80 și 443.
- **Doar Caddy e expus public.** Backend-ul și procesorul de imagini comunică prin rețeaua internă Docker.
- **Ollama** nu încape în 1 GB. În ultimele săptămâni dinaintea prezentării, VM-ul trece pe `Standard_B2s_v2` (8 GB, ~70 $ pe lună din credit), sau modelul rulează pe un VM Oracle A1, dacă se eliberează capacitate.

Fișierele de producție sunt în `deploy/`, iar pe server stau în `~/upb-unify`, lângă `.env` (§12.3):
- `docker-compose.prod.yml`: Caddy, backend și procesorul de imagini;
- `Caddyfile`: HTTPS automat și cereri de maximum 12 MB (peste plafonul Spring de 11 MiB, ca eroarea de mărime să vină de la Spring, cu mesajul ei). Doar rutele aplicației ajung la backend, iar adresa goală duce la site. Cât timp backend-ul repornește după un deploy (~16 s), cererile așteaptă până la 30 s în loc să primească 502;
- `backup.sh`: copia săptămânală a bazei (§12.5).

**Deploy** e automat (§12.4): un merge pe `main` urcă imaginile în GHCR, iar VM-ul le trage singur la 5 minute. Configurarea se face o singură dată, și din nou doar când se schimbă fișierele din `deploy/`:

```bash
# Pe calculatorul tău, din rădăcina repo-ului
scp deploy/docker-compose.prod.yml azureuser@upb-unify.duckdns.org:upb-unify/docker-compose.yml
scp deploy/Caddyfile azureuser@upb-unify.duckdns.org:upb-unify/Caddyfile
scp deploy/backup.sh azureuser@upb-unify.duckdns.org:upb-unify/backup.sh

# Pe server
cd ~/upb-unify && docker compose pull && docker compose up -d
crontab -e                     # liniile de cron din capul docker-compose.prod.yml și backup.sh
docker compose restart caddy   # doar dacă s-a schimbat Caddyfile: Compose nu vede modificările din fișierele montate
```

Pachetele `upb-unify-backend` și `upb-unify-image-processor` din GHCR se fac publice o dată (GitHub → Packages → Package settings → Change visibility); altfel VM-ul are nevoie de `docker login ghcr.io` cu un token `read:packages`.

### 12.3 Variabile de mediu (backend)

```dotenv
SPRING_PROFILES_ACTIVE=demo            # contul de admin și comunitățile de exemplu; nu există profil prod (fără variabilă: default)
ADMIN_PASSWORD=…                       # doar cu profilul demo: parola contului admin (ADMIN_USERNAME, implicit admin), pusă din nou la fiecare pornire
DB_URL=jdbc:postgresql://<pooler-host>:5432/postgres?sslmode=require
DB_USER=postgres.<project-ref>
DB_PASS=…
JWT_SECRET=…                           # min. 32 bytes aleatori, base64
STORAGE_ENDPOINT=https://<project-ref>.supabase.co/storage/v1/s3
STORAGE_REGION=eu-central-1
STORAGE_ACCESS_KEY=…
STORAGE_SECRET_KEY=…
STORAGE_PUBLIC_BASE_URL=https://<project-ref>.supabase.co/storage/v1/object/public
STORAGE_MATERIALS_BUCKET=materials     # privat, creat de mână în Supabase; implicit materials
CORS_ALLOWED_ORIGINS=https://upb-unify.netlify.app,http://localhost:5173
IMAGE_PROCESSOR_URL=http://image-processor:5000
APP_MAIL_PROVIDER=demo
AI_PROVIDER=ollama                     # ollama | none
OLLAMA_BASE_URL=http://ollama:11434
OLLAMA_MODEL=…                         # ales după testul din §9.4
```

Spring se conectează prin **session pooler-ul** Supabase (Supavisor, port 5432). Conexiunea directă e doar IPv6, iar transaction pooler-ul (6543) nu merge bine cu prepared statements din Hibernate.

### 12.4 CI/CD (GitHub Actions)

```mermaid
flowchart LR
    pr[Pull request] --> ci["CI: mvn verify (Testcontainers)<br/>npm ci, build<br/>dotnet test<br/>build imagini Docker"]
    main[Push pe main] --> img["Testele, apoi imaginile Docker<br/>push în GHCR"] --> deploy["Cron pe VM, la 5 minute:<br/>docker compose pull && up -d"]
    main --> netlify["Netlify build automat"]
    pr --> preview["Netlify Deploy Preview"]
```

- VM-ul trage imaginile, nu le primește: GitHub nu are nevoie de cheia SSH a serverului și nici de alte secrete în afară de `GITHUB_TOKEN`. Erorile de deploy ajung în `~/upb-unify/deploy.log`.
- Pe PR-uri imaginile doar se construiesc, ca un Dockerfile stricat să pice înainte de merge.
- Flyway aplică migrările la pornirea backend-ului.

### 12.5 Monitorizare, backup, limitări

| Subiect | Soluție |
|---|---|
| Uptime | UptimeRobot (gratuit) verifică `/actuator/health` la 5 min. Health check-ul atinge DB-ul, așa că **ține și proiectul Supabase activ** (pe Free se pune pe pauză după 7 zile fără activitate) |
| Loguri | `docker compose logs`, cu rotație în configurația daemon-ului Docker |
| Backup DB | Free Supabase nu oferă backup-uri descărcabile. `deploy/backup.sh` face duminică la 4 un `pg_dump` al schemei `public` în `~/backups` pe VM și păstrează ultimele 8 copii. Din când în când o copie se descarcă local (`scp`), ca să nu stea totul pe același VM. Pozele nu intră în copie: rămân în Supabase Storage |
| Netlify | Planul Free are 300 de credite pe lună, iar o publicare costă 15, deci ~20 de publicări. `netlify.toml` sare peste build când commit-ul nu schimbă nimic în `frontend/` sau în `netlify.toml` |
| Credit Azure | VM-ul și discul sunt gratuite 12 luni. Lunar se verifică în portal, la „Free services” și „Cost analysis”, că nu apar costuri neașteptate |
| Regiuni | Abonamentul de student permite doar 5 regiuni. Dacă Belgium Central nu mai are mărimea, Sweden Central e rezerva |

---

## 13. Plan de implementare pe faze

| Fază | Conținut | Rezultat |
|---|---|---|
| **0. Fundație** ✅ | Redenumire pachet (`com.upbunify`), Flyway `V1__baseline_schema.sql`, BCrypt, secrete în env, CORS, Actuator, springdoc. `StorageService` (disc local + S3), AI dezactivat implicit, `docker-compose` local cu Postgres 17, .NET 10 | Backend-ul rulează local, fără niciun cont extern |
| **1. Infra și conturi** ✅ | Conturile (Supabase, Azure, DuckDNS, Netlify), VM, Docker Compose de producție, Caddy, GHCR, GitHub Actions, Netlify cu `VITE_API_BASE_URL`. API `/api/v1` cu erori `ProblemDetail` (RFC 9457) și răspunsuri fără anvelopă, feed paginat cu cursor | Aplicația e online (https://upb-unify.netlify.app), cu deploy automat din `main` |
| **2. Identitate** | ✅ Toate cele 15 facultăți și domeniile lor, facultatea setată la înregistrare, login cu username sau email, ștergerea conturilor fără email UPB (V6). ✅ Verificarea emailului cu cod de 6 cifre în Inbox demo (V7, §8.1). ✅ V8 scoate `posts.image_status` și `subreddits.member_count`, pe care nu le citea nimic. ✅ Refresh tokens și logout (V9, §11). ✅ Contul de admin și datele demo (profilul `demo`, §5.3). ✅ `PermissionService` (V10, §6): postezi, comentezi și votezi doar la facultatea ta, moderatori numiți de admin pe `/admin`. Anunțurile vin în Faza 3, cu tipurile de postare | Doar studenți UPB, cu facultatea setată automat |
| **3. Comunități și postări** ✅ | ✅ Ierarhia de comunități și urmăririle (V11, §5.2), API-ul redenumit în `/communities`. ✅ Cele 3 tipuri de postare, anunțurile doar de la moderatori și fixarea (V12, §5.2, §8). ✅ Fișierele materialelor și biblioteca de materiale a facultății (V13, §5.2, §8.2, §10). ✅ Feed-ul principal cu tab-urile Facultatea mea / Urmărite / Toate, sortările Noi / Populare / Top săptămâna și filtrul de tip (§8.5) | Funcționalitatea de bază a platformei |
| **4. Social și moderare** ✅ | ✅ Notificările: clopoțelul, pagina `/notifications`, comentarii, răspunsuri, anunțuri și numiri (V14, §8.3). ✅ Rapoartele, ascunderea și scoaterea (V15, §8.4). ✅ Coada de moderare și jurnalul (§8.4). ✅ Panoul de admin: utilizatori, suspendări și Audit (V16, §8.4) | Platformă moderabilă |
| **5. Frontend final** | Design system, i18n complet RO/EN, dark mode, accesibilitate, responsive, stări goale și de încărcare | Gata de prezentat |
| **6. AI** | Container Ollama, testul de modele (§9.4), `OllamaProvider`, moderare și rezumate în fundal, job de reîncercare | Moderare automată fără costuri și fără date trimise în afară |

Frontend-ul se face **în paralel cu fiecare fază** (fiecare funcționalitate livrată cap-coadă), nu la final. Faza 5 e pentru finisare.

---

## 14. Întrebări deschise

1. **Modelul Ollama** exact, după testul din §9.4.
2. **Domeniu**: DuckDNS (gratuit) sau un domeniu propriu (ex. din GitHub Student Pack, care permite și cookie `httpOnly` pentru refresh token).
3. ~~**Resetarea datelor demo**~~: decis pe 7 decembrie, fără job nocturn. La fiecare pornire (deci la fiecare deploy) se adaugă ce lipsește din datele seed.
