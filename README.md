# UPB Unify

Platformă de comunitate pentru studenții Universității Politehnica din București. Fiecare facultate are comunitatea ei, cu sub-comunități pe an, materie sau club. Acolo apar anunțurile oficiale, materialele de curs și discuțiile dintre studenți.

> Proiect studențesc, neafiliat oficial cu Universitatea Politehnica din București.

## De ce

Pe grupurile de WhatsApp, un anunț oficial dispare sub mesajele de după el. UPB Unify separă lucrurile:

- **Anunțurile nu se pierd.** Le publică doar moderatorii facultății, se pot fixa sus și rămân vizibile pentru toată facultatea.
- **Identitate verificată.** Contul se face doar cu adresa `@stud.<facultate>.upb.ro`, iar facultatea se deduce din email.
- **Vezi tot, participi la facultatea ta.** Orice student citește toate facultățile, dar postează, comentează și votează doar în a lui.

Detaliile de produs sunt în [PRODUCT.md](PRODUCT.md).

## Stare

Proiectul pornește de la o clonă de Reddit (Spring Boot + React) și o transformă pe faze. Fazele 0–3 sunt gata, iar Faza 4 e în lucru. Aplicația e online la https://upb-unify.netlify.app, cu deploy automat din `main`. În baza de date, comunitățile stau încă în tabelul `subreddits` moștenit din clonă; în API sunt `/communities`.

| Fază | Conținut | Stare |
|---|---|---|
| 0. Fundație | Flyway, BCrypt, secrete în variabile de mediu, stocare pe disc sau S3, Docker Compose local | ✅ Gata |
| 1. Infra și conturi | Azure for Students, Supabase, Netlify, Caddy, DuckDNS, GitHub Actions și GHCR, API `/api/v1` | ✅ Gata |
| 2. Identitate | Facultăți și domenii de email, înregistrare cu verificare în Inbox demo, sesiuni cu refresh token, date demo, permisiuni | ✅ Gata |
| 3. Comunități și postări | Sub-comunități, cele trei tipuri de postare, biblioteca de materiale, feed cu sortări | ✅ Gata |
| 4. Social și moderare | Notificări, rapoarte, coadă de moderare, panou de admin | În lucru: notificările, rapoartele și acțiunile moderatorilor sunt gata; urmează coada de moderare cu jurnalul și panoul de admin |
| 5. Frontend final | Design system, RO/EN, temă întunecată, accesibilitate | Planificat |
| 6. AI | Moderare și rezumate cu un model local Ollama | Planificat |

Planul complet e în [docs/architecture.md §13](docs/architecture.md).

## Ce funcționează acum

- **Conturi:** înregistrare doar cu adresa de student UPB (`@stud.<facultate>.upb.ro`), din care se deduce facultatea, confirmată cu un cod de 6 cifre. În modul demo codul nu pleacă pe email, ci apare în Inbox-ul demo din aplicație. Parolă de 8–64 caractere, cu o literă mare și o cifră. Login cu username sau email, sesiune de 14 zile cu refresh token, profil, schimbarea parolei, ștergerea contului.
- **Facultăți și comunități:** cele 15 facultăți UPB, fiecare cu comunitatea ei principală. Studenții își fac sub-comunități pe an, materie sau club și pot urmări orice comunitate.
- **Permisiuni:** oricine citește tot, dar un student postează, comentează și votează doar în comunitățile facultății lui și în cele deschise tuturor. Adminul numește moderatorii fiecărei facultăți din pagina `/admin`.
- **Postări:** discuții, anunțuri și materiale de curs. Anunțurile le publică doar moderatorii și ajung ca notificare la toată facultatea. Un material are materia, anul, semestrul, tipul și până la 5 fișiere PDF, Word, PowerPoint, Excel sau ZIP, și apare în biblioteca de materiale a facultății. Orice postare are text formatat și o imagine opțională, optimizată la upload, cu un filtru la alegere: grayscale, sepia, invert, sketch sau pixel. Moderatorii fixează cel mult 3 postări sus în comunitate.
- **Feed:** facultatea mea, comunitățile urmărite sau tot, sortat după New, Hot sau Top din ultima săptămână, opțional doar cu un tip de postare.
- **Comentarii** pe fire, cu răspunsuri imbricate, și **voturi** pe postări și pe comentarii.
- **Notificări:** clopoțel cu numărul celor necitite, pentru comentarii la postările tale, răspunsuri, anunțuri, deciziile moderatorilor și numirea ca moderator.
- **Rapoarte și moderare:** orice student logat raportează o postare sau un comentariu, iar după 10 rapoarte ținta se ascunde singură până o vede un moderator. Moderatorii facultății ascund, scot (cu un motiv pe care autorul îl primește) sau restaurează conținutul, iar fiecare decizie rămâne într-un jurnal.
- **Protecții:** limită de cereri pe IP sau pe utilizator, filtru de conținut, verificarea lungimii după formatare, limite de mărime pentru imagini și fișiere. Filtrele acceptă doar imagini JPEG și PNG.
- **Documentația API-ului** în Swagger UI.

## Arhitectură

```mermaid
flowchart LR
    browser([Browser]) --> spa["SPA React<br/>(Netlify)"]
    spa -->|"REST · JWT"| api["API Spring Boot"]
    api --> pg[("PostgreSQL")]
    api --> st[("Fișiere<br/>disc local sau Supabase Storage")]
    api -.->|opțional| img["Serviciu .NET<br/>filtre pe imagini"]
    api -.->|Faza 6| ai["Ollama local<br/>Gemini ca rezervă"]
```

- **API-ul Spring Boot** conține toată logica: conturi, permisiuni, postări, upload, voturi.
- **Serviciul .NET** e opțional. Dacă e oprit, imaginea se publică fără filtru.
- **AI-ul** e dezactivat implicit. În Faza 6, un model Ollama de pe serverul propriu va face moderarea și rezumatele, cum a cerut coordonatorul de licență. Gemini rămâne rezervă dacă modelul local e prea lent.

Deciziile de arhitectură, fiecare cu motivul ei, sunt în [docs/architecture.md §2](docs/architecture.md).

## Tehnologii

| Zonă | Tehnologii |
|---|---|
| Backend | Java 25, Spring Boot 4.1, Spring Security cu JWT, Spring Data JPA, Flyway, Bucket4j, springdoc-openapi |
| Bază de date | PostgreSQL 17 local, Supabase Postgres în producție |
| Fișiere | Disc local sau Supabase Storage prin API-ul compatibil S3 (AWS SDK v2) |
| Filtre pe imagini | .NET 10, SixLabors.ImageSharp 3.1 |
| Frontend | React 19, Vite 6, React Router 7, Tailwind CSS 3, Axios |
| Teste | JUnit 5, Mockito, Testcontainers, xUnit |
| Producție | VM Azure for Students cu Docker Compose și Caddy (`upb-unify.duckdns.org`), Netlify, Supabase. Cost de rulare 0 € (VM-ul e în oferta gratuită pentru studenți) |

Versiunile exacte și limitele free tier sunt în [docs/techstack.md](docs/techstack.md).

## Structura repo-ului

| Cale | Ce conține |
|---|---|
| `backend/` | API-ul Spring Boot |
| `frontend/` | SPA-ul React + Vite (se publică pe Netlify) |
| `imageProcessor/` | Serviciul .NET care aplică filtre pe imagini |
| `imageProcessor.Tests/` | Testele xUnit ale serviciului de filtre |
| `scripts/` | Smoke testul end-to-end al API-ului, local sau pe serverul live |
| `query-optimizer/` | Optimizatorul de interogări (Python): generatorul de date sintetice, apoi LLM-ul local și compararea timpilor |
| `deploy/` | Docker Compose de producție, configurația Caddy și backup-ul săptămânal al bazei |
| `docs/` | Arhitectură, fluxuri, design, tehnologii |
| `docker-compose.yml` | Baza de date și serviciile pentru dezvoltare locală |
| `Dockerfile` | Imaginea backend-ului (și pentru arm64) |
| `.env.example` | Variabilele de mediu pentru producție |

## Rulare locală

Nu ai nevoie de niciun cont extern: baza de date rulează în Docker, iar fișierele urcate se salvează pe disc.

**Cerințe:** Docker Desktop (pornit), JDK 25 sau mai nou, Node.js 24 LTS.

1. Pornește baza de date și serviciul de filtre (din rădăcina repo-ului):
   ```powershell
   docker compose up -d db image-processor
   ```
2. Pornește backend-ul cu profilul `local`:
   ```powershell
   cd backend
   .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=local"
   ```
   La prima pornire, Flyway creează automat tabelele. API-ul rulează la http://localhost:8080:
   - rutele API: http://localhost:8080/api/v1/… (erorile vin în format ProblemDetail, RFC 9457)
   - documentația interactivă: http://localhost:8080/swagger-ui.html
   - starea aplicației: http://localhost:8080/actuator/health
3. Pornește frontend-ul:
   ```powershell
   cd frontend
   npm install
   npm run dev
   ```
   Aplicația se deschide la http://localhost:5173. Vite trimite cererile către backend.

**Variante:**

- Tot proiectul în Docker, inclusiv backend-ul:
  ```powershell
  docker compose --profile full up -d --build
  ```
- Modelul AI local (pentru Faza 6):
  ```powershell
  docker compose --profile ai up -d ollama
  ```

Porturile sunt legate doar de `127.0.0.1`, deci nu sunt accesibile din rețea.

## Teste

```powershell
cd backend
.\mvnw.cmd test
```
Testele unitare. Nu au nevoie de Docker.

```powershell
cd backend
.\mvnw.cmd verify
```
Rulează în plus testele de integrare (`*IT`), care pornesc un Postgres în Docker prin Testcontainers. Docker Desktop trebuie să fie pornit.

```powershell
dotnet test imageProcessor.Tests
```
Testele serviciului de filtre (.NET 10 SDK). Fără SDK instalat local, le poți rula în containerul `mcr.microsoft.com/dotnet/sdk:10.0`.

```powershell
bash scripts/smoke-test.sh
```
Smoke testul trece prin tot API-ul pornit local (vezi [Rulare locală](#rulare-locală), pașii 1 și 2): conturi, comunități, postări cu imagine și filtru, comentarii, voturi, paginare, cereri simultane. Prinde ce testele de integrare nu pot: ele rulează fiecare test într-o tranzacție, așa că o asociere lazy citită în controller merge acolo și pică doar pe serverul real (`open-in-view` e oprit). Creează conturi, comunități și postări de test și le șterge la final; rămâne doar comunitatea fixă `smoke_test`, refolosită la fiecare rulare. După un deploy, același test rulează pe serverul live:
```powershell
bash scripts/smoke-test.sh https://upb-unify.duckdns.org
```

## Configurare pentru producție

Backend-ul citește secretele doar din variabile de mediu. Lista completă, cu explicații, e în [`.env.example`](.env.example). Fișierele de producție sunt în [`deploy/`](deploy), iar pașii de deploy pe VM sunt în [docs/architecture.md §12.2](docs/architecture.md).

Fișierul `.env` cu valorile reale nu se pune niciodată în git (e deja în `.gitignore`).

## Modificarea bazei de date

Schema e definită de migrările Flyway din `backend/src/main/resources/db/migration`. Pentru o modificare adaugi o migrare nouă, cu numărul următor după cea mai mare existentă (`V<n+1>__descriere.sql`). Nu modifica o migrare care a rulat deja.

## Documentație

| Document | Conținut |
|---|---|
| [PRODUCT.md](PRODUCT.md) | Utilizatori, scop, poziționare, principii de produs |
| [docs/architecture.md](docs/architecture.md) | Componente, decizii, model de date, permisiuni, API, securitate, deploy, plan pe faze |
| [docs/userflow.md](docs/userflow.md) | Fluxurile utilizatorilor, ecrane, stări, mesaje de eroare |
| [docs/DESIGN.md](docs/DESIGN.md) | Culori, tipografie, componente, schițe de ecrane |
| [docs/techstack.md](docs/techstack.md) | Tehnologii, versiuni, limite free tier, conturi necesare |
