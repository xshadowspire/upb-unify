# UPB Unify

Platformă de comunitate pentru studenții Universității Politehnica din București: fiecare facultate are comunitatea ei, cu sub-comunități pe an, materie sau club, unde apar anunțuri oficiale, materiale de curs și discuții.

> Proiect studențesc, neafiliat oficial cu Universitatea Politehnica din București.

**Stare:** Faza 0 (fundația) e gata. Modelul de date e încă cel moștenit din clona de Reddit; comunitățile de facultate vin în fazele următoare.

## Documentație

| Document | Conținut |
|---|---|
| [docs/architecture.md](docs/architecture.md) | Componente, decizii, model de date, permisiuni, API, securitate, deploy, plan pe faze |
| [docs/userflow.md](docs/userflow.md) | Fluxurile utilizatorilor, ecrane, stări, mesaje de eroare |
| [docs/DESIGN.md](docs/DESIGN.md) | Culori, tipografie, componente, schițe de ecrane |
| [docs/techstack.md](docs/techstack.md) | Tehnologii, versiuni, limite free tier, conturi necesare |

## Structura repo-ului

| Folder | Ce conține |
|---|---|
| `backend/` | API Spring Boot 4.1 (Java 25) |
| `frontend/` | SPA React + Vite (se publică pe Netlify) |
| `imageProcessor/` | Serviciu .NET 10 care aplică filtre pe imagini |
| `imageProcessor.Tests/` | Testele xUnit ale serviciului de filtre |
| `docs/` | Documentația de mai sus |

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
   - documentația interactivă: http://localhost:8080/swagger-ui.html
   - starea aplicației: http://localhost:8080/actuator/health
3. Pornește frontend-ul:
   ```powershell
   cd frontend
   npm install
   npm run dev
   ```
   Aplicația se deschide la http://localhost:5173. Vite trimite cererile către backend.

Dacă serviciul de filtre nu rulează, postările cu imagini merg în continuare, doar fără filtru.

## Teste

```powershell
cd backend
.\mvnw.cmd test
```
Testele unitare nu au nevoie de Docker.

```powershell
cd backend
.\mvnw.cmd verify
```
Rulează în plus testele de integrare (`*IT`), care pornesc un Postgres în Docker prin Testcontainers. Docker Desktop trebuie să fie pornit.

```powershell
dotnet test imageProcessor.Tests
```
Testele serviciului de filtre (.NET 10 SDK). Fără SDK instalat local, le poți rula în containerul `mcr.microsoft.com/dotnet/sdk:10.0`.

## Configurare pentru producție

Backend-ul citește secretele doar din variabile de mediu. Lista completă, cu explicații, e în [`.env.example`](.env.example); detaliile de deploy sunt în [docs/architecture.md §12](docs/architecture.md).

Fișierul `.env` cu valorile reale nu se pune niciodată în git (e deja în `.gitignore`).

## Modificarea bazei de date

Schema e definită de migrările Flyway din `backend/src/main/resources/db/migration`. Pentru o modificare adaugi o migrare nouă (`V2__descriere.sql`, `V3__...`). Nu modifica o migrare care a rulat deja.
