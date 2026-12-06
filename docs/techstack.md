# UPB Unify — Tech stack

> **Status:** v0.2, fazele 0 și 1 sunt gata · **Actualizat:** 2026-12-06
> **Documente înrudite:** [architecture.md](architecture.md) · [userflow.md](userflow.md) · [DESIGN.md](DESIGN.md)
>
> Versiunile sunt cele recomandate la data documentului. La implementare, folosește ultima versiune *patch* din fiecare linie.

---

## 1. Pe scurt

| Strat | Tehnologie | Găzduire | Cost |
|---|---|---|---|
| Frontend | React 19 + Vite + Tailwind CSS 3, în JavaScript (TypeScript din Faza 5) | Netlify | 0 € |
| API | Java 25 LTS + Spring Boot 4.1 | VM Azure (Docker) | 0 € |
| Procesare imagini | .NET 10 LTS + ImageSharp | VM Azure (Docker) | 0 € |
| Bază de date | PostgreSQL (Supabase) + Flyway | Supabase | 0 € |
| Fișiere | Supabase Storage (API S3) | Supabase | 0 € |
| Reverse proxy / HTTPS | Caddy 2 + Let's Encrypt | VM Azure | 0 € |
| DNS | DuckDNS (sau domeniu din GitHub Student Pack) | — | 0 € |
| CI/CD | GitHub Actions + GHCR | GitHub | 0 € |
| Monitorizare | Spring Actuator + UptimeRobot | — | 0 € |
| AI | **Ollama** + model mic multilingv (3–4B, cuantizat Q4) | VM Azure de 8 GB (Docker), doar în perioada prezentării | credit Azure |

---

## 2. Frontend

| Pachet | Rol | Stare |
|---|---|---|
| **React 19** | UI | existent |
| **TypeScript 5** | Tipuri pentru DTO-uri, props, rute | **nou, decis**: în Faza 5, odată cu redesign-ul |
| **Vite** (ultima majoră) | Dev server + build | existent (6.x), de actualizat |
| **React Router 7** (mod SPA / data) | Rutare, `loader`-e pentru gărzi de autentificare | existent |
| **TanStack Query 5** | Cache pentru date de la server, scroll infinit, polling notificări, vot optimist | **nou** |
| **axios** | Client HTTP + interceptor pentru refresh token | existent |
| **Tailwind CSS 3** | Stiluri; tokenii stau în variabile CSS | existent, fixat pe 3.4. Trecerea la 4 se decide în Faza 5 |
| **shadcn/ui** (Radix UI) | Componente accesibile: Dialog, Dropdown, Tabs, Tooltip, Toast | **nou** |
| **React Hook Form + Zod** | Formulare + validare (aceleași reguli ca backend-ul) | **nou** |
| **i18next + react-i18next** | RO / EN, plural românesc, detectare limbă | **nou** |
| **react-markdown + remark-gfm** | Randare Markdown **fără HTML brut** | **nou** |
| **lucide-react** | Iconuri | **nou** |
| **@fontsource-variable/archivo** | Font self-hosted, fără cereri către Google Fonts | **nou** |

**Structură propusă**

```
frontend/src/
├── app/            router, providers (Query, i18n, Theme, Auth), layout-uri
├── api/            http.ts (axios + refresh), endpoints pe zone, tipuri DTO
├── features/
│   ├── auth/           Login, Register, Verify, DemoInbox, ForgotPassword
│   ├── feed/
│   ├── communities/
│   ├── posts/          PostRow, PostPage, Composer, NoticeSheet, MaterialCartus
│   ├── comments/
│   ├── materials/
│   ├── notifications/
│   ├── moderation/
│   ├── admin/
│   └── settings/
├── components/ui/  componente shadcn (generate, apoi ajustate)
├── locales/        ro.json, en.json
└── styles/         theme.css (tokeni, vezi DESIGN.md §14)
```

---

## 3. Backend (Spring)

| Dependență | Rol | Stare |
|---|---|---|
| **Java 25 LTS** | Runtime | upgrade (acum `java.version=17`) |
| **Spring Boot 4.1** | Framework | existent |
| `spring-boot-starter-webmvc` | REST API | existent |
| `spring-boot-starter-security` | Autentificare, autorizare | existent |
| **jjwt 0.12.6** + `JwtAuthenticationFilter` | Emitere și validare JWT (HS256, cheia din `JWT_SECRET`) | existent; rămâne și după refresh tokens (decizie 2026-12-06) |
| `spring-boot-starter-data-jpa` | Hibernate 7 / JPA | existent |
| `spring-boot-starter-validation` | Bean Validation | existent |
| `spring-boot-starter-flyway` + `flyway-database-postgresql` | Migrări de schemă | **nou** |
| `spring-boot-starter-actuator` | `/actuator/health` pentru Caddy, Docker, UptimeRobot | **nou** |
| `springdoc-openapi-starter-webmvc-ui` (3.x, compatibil Boot 4) | Swagger UI la `/swagger-ui.html` | **nou** |
| `spring-boot-starter-restclient` | Apeluri către .NET și AI | existent |
| **Bucket4j 8** (`com.bucket4j`) | Rate limiting | upgrade (acum 7.6.0, groupId vechi) |
| **Caffeine** | Cache: bucket-uri rate limit, roluri de moderator | existent |
| **AWS SDK v2 – S3** (ultima 2.x) | Client către Supabase Storage (`endpointOverride`, `forcePathStyle`) | existent, de actualizat |
| **Thumbnailator** | Redimensionare și optimizare imagini | existent |
| **Apache Tika (`tika-core`)** | Detectarea tipului de fișier după magic bytes | **nou** |
| **Lombok** | Boilerplate pe entități | existent |
| PostgreSQL JDBC | Driver | existent |

**Testare:** JUnit 5, Mockito, AssertJ, `spring-security-test`, **Testcontainers** (Postgres), cu versiunile gestionate de Spring Boot. Opțional, **ArchUnit**, ca să impunem regulile de pachete (de ex. `post` nu importă din `admin`).

---

## 4. Serviciul de imagini (.NET)

| | Acum | Propus |
|---|---|---|
| Runtime | .NET 9 | **.NET 10 LTS**. .NET 9 a ieșit din suport în noiembrie 2026 |
| Bibliotecă | SixLabors.ImageSharp 3.1.6 | **3.1.12**, cu 6 vulnerabilități cunoscute (decodare TIFF, profiluri ICC), rezolvate în 3.2.0. **De la 3.2, ImageSharp cere o cheie de licență Six Labors la build.** Până alegem între licență și altă bibliotecă, decodorul acceptă doar JPEG/PNG și ignoră metadatele, deci codul vulnerabil nu rulează |
| Endpoint-uri | `POST /api/filter` | + `GET /health` |
| Imagine Docker | `dotnet/aspnet:9.0` | `mcr.microsoft.com/dotnet/aspnet:10.0` (are variantă arm64) |
| Expunere | port 5000 public în `docker-compose` | **doar în rețeaua internă Docker** |

---

## 5. Date și stocare

| Componentă | Alegere | Note |
|---|---|---|
| Bază de date | **Supabase Postgres** în producție; **Postgres 17 în Docker** local | Proiectul Supabase `unify-prod`; `unify-dev` e opțional |
| Conexiune | **Session pooler** (Supavisor, port 5432) | Conexiunea directă e doar IPv6; transaction pooler-ul (6543) se încurcă cu prepared statements |
| Migrări | **Flyway**: `V1__baseline_schema.sql` (Faza 0), apoi `V2__…` pentru modelul nou și `R__demo_data.sql` (doar profilul `demo`) | `ddl-auto=validate` |
| Securitate DB | Data API dezactivat + RLS fără politici pe tabelele aplicației (din V1) | Aplicația nu folosește PostgREST / supabase-js |
| Fișiere | **Supabase Storage** prin protocolul S3 în producție (bucket `media` public, `materials` privat); **disc local** în dezvoltare | Chei S3 generate din Dashboard → Storage → S3 |
| Extensii utile mai târziu | `unaccent`, `pg_trgm` | Pentru căutare (post-MVP) |

---

## 6. Infrastructură și DevOps

| Componentă | Alegere | Note |
|---|---|---|
| Server | **Azure for Students**: `Standard_B2ats_v2` (2 vCPU, 1 GB RAM), Ubuntu 24.04 x64, Belgium Central, disc P6 de 64 GB | Gratuit 12 luni; swap de 2 GB. Detalii în [architecture.md §12.2](architecture.md#122-vm-ul-azure-for-students) |
| Containere | Docker Engine + Docker Compose | `deploy/docker-compose.prod.yml` |
| Proxy / HTTPS | **Caddy 2** | Certificate automate; cereri de maximum 6 MB; doar rutele aplicației ajung la backend (`deploy/Caddyfile`) |
| DNS | **DuckDNS** (`upb-unify.duckdns.org`) | Alternativ: domeniu gratuit din GitHub Student Pack |
| Registry | **GitHub Container Registry** (GHCR) | `ghcr.io/<user>/upb-unify-backend`, `…-image-processor` |
| CI | **GitHub Actions**: `mvn verify`, `npm ci && npm run build`, `dotnet test`, build imagini Docker | Pe fiecare PR (`.github/workflows/ci.yml`) |
| CD backend | După merge pe main: imaginile în GHCR → cron pe VM la 5 minute: `docker compose pull && up -d` | Fără SSH din GitHub ([architecture.md §12.2](architecture.md#122-vm-ul-azure-for-students)) |
| CD frontend | Netlify, build automat din GitHub + Deploy Previews pe PR | `NODE_VERSION = "24"` |
| Monitorizare | Actuator + **UptimeRobot** (verificare la 5 min) | Ține și proiectul Supabase activ |
| Backup | `pg_dump` săptămânal (cron pe VM), cu o copie descărcată local | Supabase Free nu oferă backup-uri descărcabile |

---

## 7. AI (Ollama)

| Componentă | Alegere | Note |
|---|---|---|
| Runtime | **Ollama** (imaginea Docker `ollama/ollama`, are variantă arm64) | Doar în rețeaua internă; nu are autentificare proprie |
| Model | Model mic multilingv, 3–4B parametri, cuantizat Q4 | Se alege după testul din [architecture.md §9.4](architecture.md#94-alegerea-modelului-mini-benchmark) |
| Integrare în Spring | `OllamaProvider implements AiProvider`, cu `RestClient` către `POST /api/chat` | Ieșire structurată prin `format` (JSON Schema). Alternativ, Spring AI (are client Ollama), dacă e compatibil cu Boot 4.1 |
| Rezervă (hibrid) | **Gemini**, când Ollama e prea lent sau indisponibil | Codul Gemini actual rămâne. `GEMINI_API_KEY` e opțională: fără ea rulează doar Ollama |

Detalii: [architecture.md §9](architecture.md#9-stratul-ai-ollama).

---

## 8. Calitate și unelte

| Zonă | Unealtă |
|---|---|
| Teste backend | JUnit 5, Mockito, Testcontainers, MockMvc |
| Teste frontend | Vitest + React Testing Library + MSW (mock API) |
| E2E (opțional) | Playwright: înregistrare → Inbox demo → verificare → postare → comentariu |
| Lint / format | ESLint (flat config) + Prettier; Spotless sau Checkstyle în Maven (opțional) |
| Documentare API | springdoc / Swagger UI |
| Testare manuală API | Fișiere `.http` (IntelliJ) sau Bruno |
| IDE | IntelliJ IDEA (backend), VS Code (frontend), Rider / VS (pentru .NET) |

---

## 9. De la → la

| Zonă | Acum | După |
|---|---|---|
| Nume | Spring Reddit / UpbHub | **UPB Unify** |
| Pachet Java | `com.example.springreddit` | `com.upbunify` (organizat pe straturi, ca acum) |
| Parole | `NoOpPasswordEncoder` (**în clar**) | BCrypt |
| JWT | jjwt + filtru propriu, secretul în `application.properties`, 24 h | jjwt + filtru propriu, secret în env, access 30 min + refresh 14 zile |
| Schemă DB | `ddl-auto=update` | Flyway + `validate` |
| DB | Neon / Postgres local | Supabase Postgres |
| Fișiere | AWS S3 `packet-of-bugs-eu` | Supabase Storage (`media`, `materials`) |
| Hosting API | AWS | VM Azure + Caddy |
| Comunități | Subreddit-uri create de oricine | Facultăți + sub-comunități |
| Postări | Text + o imagine | Discuție / Material / Anunț, cu mai multe atașamente |
| Erori | `ApiResponse` propriu | `ProblemDetail` (RFC 9457) + `code` |
| AI | Gemini, sincron, rescrie textul | Ollama local, în fundal, clasifică |
| Frontend | JS, Tailwind 3, stare locală | TS (Faza 5), TanStack Query, i18n, dark mode |
| CLI | Client Java | Șters; rămâne în istoricul git |

---

## 10. Probleme găsite în configurația actuală

**Stare după Faza 0:**
- **Rezolvate:** 1, 3, 4, 5, 6, 7, 8, 10, 11.
- **9 (.NET 10):** verificat: imaginea se construiește și toate filtrele merg. ImageSharp rămâne pe 3.1.12 (vezi §4).
- **2 (jjwt):** versiunile sunt aliniate la 0.12.6. jjwt rămâne (decizie 2026-12-06), deci nu se mai trece pe oauth2-resource-server.
- **7:** `JWT_SECRET` vine din env, iar `open-in-view` e `false`. Testele de integrare rulează fiecare test într-o tranzacție, deci nu prind lazy loading în controllere; verificarea s-a făcut cu smoke testul pe backend-ul pornit local.

Lista inițială:

| # | Unde | Problemă | Rezolvare |
|---|---|---|---|
| 1 | `pom.xml` · `maven-compiler-plugin` | `<source>8</source><target>8</target>` contrazic `java.version=17` | Șterge blocul `<configuration>`; părintele Spring Boot setează `release` |
| 2 | `pom.xml` · jjwt | `jjwt-api` 0.12.3, `jjwt-impl` 0.12.6, `jjwt-jackson` 0.12.3: versiuni diferite. `jjwt-jackson` aduce Jackson 2, iar Boot 4 folosește Jackson 3 | Treci pe oauth2-resource-server (recomandat) sau aliniază versiunile |
| 3 | `pom.xml` · Testcontainers | Versiuni explicite diferite (2.0.5 / 2.0.1) | Scoate versiunile; le gestionează Spring Boot |
| 4 | `pom.xml` · Bucket4j | 7.6.0, groupId vechi | Bucket4j 8.x (`com.bucket4j`) |
| 5 | `pom.xml` · AWS SDK | 2.25.11 | Ultima 2.x; cu Supabase, `requestChecksumCalculation(WHEN_REQUIRED)` dacă apar erori de checksum |
| 6 | `SecurityConfig` | `NoOpPasswordEncoder`, CORS `*` cu credentials, `/logs` deschis oricărui utilizator logat | BCrypt, listă de origini, `/logs` doar ADMIN sau eliminat |
| 7 | `application.properties` | `jwt.secret` scris direct; `open-in-view=true` | `${JWT_SECRET}`; `open-in-view=false` |
| 8 | `Dockerfile` | `eclipse-temurin:17-jre-alpine`, `-Xmx512m` fix | `eclipse-temurin:25-jre` (multi-arch, include arm64) + `-XX:MaxRAMPercentage=75` |
| 9 | `imageProcessor` | .NET 9 (fără suport) | .NET 10 LTS |
| 10 | Netlify | `NODE_VERSION = "20"` (fără suport din aprilie 2026); două fișiere `netlify.toml` (rădăcină și `frontend/`) | Node 24 LTS; păstrează doar `netlify.toml` din rădăcină |
| 11 | `AiService` | Cheia Gemini în URL, promptul cu conținutul utilizatorului logat la INFO, apeluri blocante | Înlocuit de `OllamaProvider` cu procesare în fundal; vezi [architecture.md §9](architecture.md#9-stratul-ai-ollama) |

---

## 11. Limitele planurilor gratuite

Valori aproximative; verifică paginile de pricing înainte de lansare.

| Serviciu | Limite relevante | Impact pentru noi |
|---|---|---|
| **Supabase Free** | ~500 MB DB, ~1 GB Storage, max. 50 MB per fișier, 2 proiecte active, **pauză după 7 zile de inactivitate** | Limităm materialele la 25 MB; UptimeRobot ține proiectul activ |
| **Azure for Students** | 100 $ credit pe 12 luni, fără card. Gratuit: 750 h/lună de VM B2ats_v2 (sau B1s, B2pts_v2) și 2 discuri P6 de 64 GB. Doar 5 regiuni permise | VM-ul de 1 GB ajunge pentru API + .NET + Caddy. Ollama cere un VM de 8 GB, plătit din credit |
| **Netlify Free** | 300 de credite pe lună; o publicare în producție costă 15, deci ~20 pe lună | `netlify.toml` sare peste build-urile care nu ating `frontend/`, deci commit-urile doar pe backend nu consumă credite |
| **GitHub Actions** | Nelimitat pe repo public; ~2000 min/lună pe privat | — |
| **Ollama pe VM** | Model 3–4B Q4: ~3–5 GB RAM, deci VM-ul de 8 GB | O cerere pe rând; totul rulează în fundal |
| **DuckDNS** | Gratuit, max. 5 subdomenii | — |

---

## 12. Conturi de creat

**Niciun cont nu e necesar pentru dezvoltare.** Local rulează totul în Docker (vezi [architecture.md §12.1](architecture.md#121-medii)). Conturile devin necesare abia la Faza 1, când punem aplicația online.

Notează cheile și parolele în fișierul `.env` (deja în `.gitignore`) și în GitHub Secrets. Nu le pune niciodată în git sau în chat. Activează autentificarea în doi pași (2FA) peste tot unde e disponibilă.

**De instalat local:** Docker Desktop (pornit în timpul lucrului, inclusiv pentru teste), Node.js 24 LTS, un JDK ≥ 25 (Java 26 merge). Ollama nu trebuie instalat separat; rulează ca un container în `docker-compose`.

| # | Serviciu | Pentru ce | Când | Ce notezi | Observații |
|---|---|---|---|---|---|
| 1 | **GitHub** · github.com | Cod, CI (Actions), imagini Docker (GHCR); login în serviciile de mai jos | Acum | — | Probabil îl ai deja. Opțional: **GitHub Student Developer Pack**, cu emailul de student, pentru un domeniu gratuit și alte beneficii |
| 2 | **Supabase** · supabase.com | Baza de date Postgres + Storage pentru fișiere | Faza 1 (la deploy) | Parola DB, *project ref*, connection string-ul de tip **Session pooler**, cheile S3 (Storage → S3) | Login cu GitHub. Proiectul `unify-prod` (opțional și `unify-dev`), regiunea **Central EU (Frankfurt)** |
| 3 | **Azure for Students** · portal.azure.com | VM-ul pe care rulează API-ul, serviciul .NET și Caddy | Faza 1 | IP-ul public al VM-ului; cheia SSH | Se activează cu emailul de student, fără card. Abonamentul permite doar Italy North, Switzerland North, Belgium Central, Sweden Central și Germany West Central, iar mărimile gratuite există doar în Belgium Central și Sweden Central |
| 4 | **DuckDNS** · duckdns.org | Adresa publică a API-ului, `upb-unify.duckdns.org` | Faza 1 | Token-ul DuckDNS | Login cu GitHub; subdomeniul se leagă de IP-ul VM-ului |
| 5 | **Netlify** · netlify.com | Găzduirea frontend-ului | Faza 1 | URL-ul site-ului (pentru `CORS_ALLOWED_ORIGINS`) | Login cu GitHub, apoi importi repo-ul |
| 6 | **UptimeRobot** · uptimerobot.com | Monitorizare + ține proiectul Supabase activ | După primul deploy | — | Plan Free, un monitor pe `/actuator/health` |

**Nu e nevoie de cont pentru:** Ollama (rulează în Docker pe VM), imaginile publice de pe Docker Hub, Let's Encrypt (Caddy obține singur certificatele), GHCR (folosește contul GitHub), fontul Archivo (inclus în proiect prin fontsource).

**Opțional:** Google AI Studio, doar pentru cheia Gemini din varianta hibridă (vezi §7).

**Nu mai e nevoie de:** AWS, Neon. Pe AWS, după ce verifici că nu mai ai nevoie de imaginile din bucket-ul `packet-of-bugs-eu`, șterge bucket-ul și orice altă resursă rămasă, ca să nu apară costuri.
