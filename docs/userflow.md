# UPB Unify — User flows

> **Status:** v0.2 · **Actualizat:** 2026-12-06
> **Documente înrudite:** [architecture.md](architecture.md) · [DESIGN.md](DESIGN.md) · [techstack.md](techstack.md)

---

## 1. Personaje

| Personaj | Cine e | Ce vrea | Ce o frustrează |
|---|---|---|---|
| **Andrei** — student | ACS, anul 2 | Materiale pentru examene, anunțuri despre orar, răspunsuri rapide la teme | Info împrăștiată pe 10 grupuri de WhatsApp |
| **Ioana** — moderator | Reprezentant al studenților, ETTI | Anunțuri pe care le vede toată lumea, comunități ordonate, puțin spam | Anunțuri pierdute între mesaje |
| **Admin** — tu | Autorul platformei | Control asupra facultăților, domeniilor și moderatorilor | — |
| **Evaluator** — profesor sau recrutor | Fără email de student UPB | Să vadă repede ce face aplicația | Formulare de înregistrare care nu-l lasă să intre |

---

## 2. Harta aplicației

```mermaid
flowchart LR
    subgraph PUB["Public"]
        landing["/ — Landing"]
        login["/login"]
        register["/register"]
        verify["/verify"]
        inbox["/demo-inbox"]
        reset["/forgot-password<br/>/reset-password"]
    end
    subgraph USR["Student logat"]
        onboarding["/welcome — onboarding"]
        feed["/feed — Facultatea mea"]
        explore["/explore — toate facultățile"]
        fac["/f/:fac — comunitatea facultății"]
        sub["/f/:fac/:sub — sub-comunitate"]
        mat["/f/:fac/materiale"]
        post["/p/:id"]
        submit["/submit"]
        notif["/notifications"]
        profile["/u/:username"]
        settings["/settings"]
    end
    subgraph MOD["Moderator"]
        modp["/mod/:fac — rapoarte · jurnal"]
    end
    subgraph ADM["Admin"]
        admin["/admin — facultăți · domenii · moderatori · utilizatori · audit"]
    end

    landing --> login & register
    register --> verify --> inbox
    verify --> onboarding --> feed
    login --> feed
    feed --> fac --> sub --> post
    fac --> mat --> post
    explore --> fac
    feed --> submit --> post
```

**Navigarea principală**

- **Desktop:** bara de sus (logo, Explorează, + Postează, 🔔, avatar) și o coloană stângă cu Facultatea mea, sub-comunitățile urmărite și Materiale.
- **Mobil:** o bară de jos cu Feed · Explorează · ➕ · 🔔 · Profil.

---

## 3. Acces

### 3.1 Vizitator → demo (evaluator)

```mermaid
flowchart TD
    A["Landing page<br/>ce e UPB Unify + capturi"] --> B{"Are email de student UPB?"}
    B -- da --> C["Creează cont → §3.2"]
    B -- nu --> D["Inventează o adresă pe domeniul unei facultăți<br/>ex. mihai.marcu@stud.etti.upb.ro"]
    D --> C
```

- Decis pe 7 decembrie: fără persona demo și fără login dintr-un click. Pagina de înregistrare spune că emailurile nu pleacă nicăieri și că o adresă inventată merge; codul apare în Inbox demo (§3.2).
- Feed-ul nu e gol la prima vizită: profilul `demo` aduce comunitățile `acs_an2`, `pl` și `lsac`, cu postări și comentarii de la studenți inventați.
- Contul de admin e creat la pornire, cu parola din `ADMIN_PASSWORD`, știută doar de proprietar. La fiecare pornire parola devine iar `ADMIN_PASSWORD`, deci una schimbată din profil se pierde. Vizitatorii nu pot deveni admin.

### 3.2 Înregistrare și verificare

```mermaid
flowchart TD
    A["/register<br/>email · username · nume afișat · parolă"] --> B{"Domeniul emailului<br/>e în lista UPB?"}
    B -- nu --> B1["Eroare: Folosește adresa de student UPB<br/>ex. prenume.nume@stud.acs.upb.ro"] --> A
    B -- da --> C{"Email sau username<br/>deja folosit?"}
    C -- email --> C1["Ai deja cont → link spre Autentificare"]
    C -- username --> C2["Username indisponibil<br/>3 sugestii alternative"] --> A
    C -- nu --> D["Cont creat ca PENDING<br/>facultatea e dedusă din domeniu"]
    D --> E["/verify<br/>Am trimis un cod la …@stud.acs.upb.ro<br/>banner: Mod demo, nu trimitem emailuri reale"]
    E --> F["Buton: Deschide Inbox demo<br/>se deschide într-un panou lateral sau tab nou"]
    F --> G["Emailul cu codul de 6 cifre"]
    G --> H["Introduce codul<br/>6 căsuțe, se poate lipi tot codul"]
    H --> I{"Cod valid?"}
    I -- "greșit, sub 5 încercări" --> H
    I -- "expirat sau 5 încercări greșite" --> J["Retrimite codul<br/>activ după 60 s"] --> G
    I -- da --> K["Cont ACTIVE + login automat"] --> L["/welcome — onboarding §4"]
```

**Validări în formular (live, înainte de submit)**

| Câmp | Regulă | Mesaj |
|---|---|---|
| Email | Format valid; domeniul e verificat **la submit** (lista vine din `GET /faculties`, deci sub câmp apare facultatea detectată: „Faculty: ACS, Automatică și Calculatoare”) | „Folosește adresa de student UPB” |
| Username | 3–20 caractere, `a-z 0-9 _ .`, unic | „Doar litere mici, cifre, _ și .” |
| Nume afișat | 2–50 caractere | — |
| Parolă | 8–64 caractere, cu cel puțin o literă mare și o cifră; max. 72 de bytes, cât citește BCrypt (ă, ș etc. ocupă câte 2); indicator de putere | „Parola trebuie să aibă 8–64 caractere, cu o literă mare și o cifră” |

**Utilizator neverificat care încearcă să se logheze:** e trimis direct la `/verify`, cu un cod nou generat automat.

**Cum e construit (Faza 2, partea 2):**

- Codul se scrie într-un singur câmp cu cifre mari, nu în 6 căsuțe: lipirea merge direct (și „481 920”, spațiile se scot), iar telefonul propune codul (`autocomplete="one-time-code"`).
- Inbox-ul demo se deschide ca panou lângă formular pe desktop și sub el pe telefon. Butonul „Use this code” de la ultimul email completează câmpul.
- După cod, studentul e logat și ajunge în feed; `/welcome` vine odată cu onboarding-ul (§4).
- La login, un cod nou pleacă doar dacă ultimul are peste un minut; altfel rămâne cel din inbox.
- Codul în așteptare (`verificationId` și emailul) stă în `sessionStorage`: pe un calculator din laborator dispare odată cu tabul.
- Curățarea conturilor neverificate (§11.1) nu e făcută încă: un cont neconfirmat își ține numele și emailul, iar cine revine se loghează și primește alt cod.

### 3.3 Autentificare și sesiune

1. `/login`: username **sau** email + parolă, cu orice litere mari. Opțiunea „Ține-mă minte” e implicit activă (refresh token de 14 zile).
2. Când access token-ul (30 min) expiră, frontend-ul face refresh automat, fără ca utilizatorul să observe.
3. Dacă refresh token-ul e invalid sau revocat: mesajul „Sesiunea a expirat”, apoi `/login?next=<pagina curentă>`.
4. **Logout** revocă refresh token-ul curent. Din Setări → Securitate se poate face și „Deconectează toate dispozitivele”.

Construit (V9): refresh-ul automat (puțin înainte să expire access token-ul), logout-ul care revocă tokenul și îi deloghează și celelalte taburi, schimbarea parolei care închide celelalte sesiuni. Încă nu: bifa „Ține-mă minte” (sesiunea ține mereu 14 zile), mesajul „Sesiunea a expirat” cu `?next=` (o scriere fără sesiune duce la `/login`, o citire continuă fără cont) și „Deconectează toate dispozitivele”.

### 3.4 Resetare parolă

```mermaid
flowchart LR
    A["/forgot-password<br/>introduce emailul"] --> B["Mereu: Dacă există un cont,<br/>am trimis un cod<br/>+ Deschide Inbox demo"]
    B --> C["Inbox demo: cod de resetare"]
    C --> D["/reset-password<br/>cod + parolă nouă ×2"]
    D --> E["Parolă schimbată<br/>toate sesiunile revocate → /login"]
```

---

## 4. Onboarding (prima logare)

3 pași scurți. Fiecare se poate sări cu „Mai târziu”.

| Pas | Conținut |
|---|---|
| **1. Bun venit** | „Ești student la **Automatică și Calculatoare** ✓”, dedus din email. Dacă e greșit: „Contactează un admin”. Se aleg limba (RO/EN) și tema (Sistem / Luminos / Întunecat), cu valori implicite luate din browser |
| **2. Anul de studiu** | Chip-uri: An 1 · An 2 · An 3 · An 4 · Master 1 · Master 2 |
| **3. Urmărește** | Sub-comunități sugerate: anul tău, materiile anului, cluburi populare. Toate sunt bifate implicit și se pot debifa |

La final se ajunge pe `/feed`, cu un tooltip unic pe butonul „+ Postează”.

---

## 5. Navigare și consum de conținut

### 5.1 Feed

```mermaid
flowchart TD
    F["/feed"] --> T{"Tab"}
    T --> T1["Facultatea mea<br/>facultatea + toate sub-comunitățile ei"]
    T --> T2["Urmărite<br/>doar comunitățile urmărite, inclusiv din alte facultăți"]
    T --> T3["Toate<br/>toate facultățile"]
    T1 & T2 & T3 --> S["Sortare: Noi · Populare · Top săptămâna"]
    S --> Y["Filtru tip: Toate · Anunțuri · Materiale · Discuții"]
    Y --> L["Listă cu scroll infinit<br/>câte 20 de postări, paginare pe cursor"]
```

- **Anunțurile fixate** ale facultății tale apar primele, într-un bloc separat care se poate restrânge.
- Feed-ul își amintește ultimul tab, sortare și filtru (`localStorage`).
- ✅ Construit în Faza 3, blocul 4: tab-urile (vizitatorul vede doar Toate, adminul n-are Facultatea mea), sortarea, filtrul de tip și memoria lor. Altfel decât în schemă: paginile vin cu „Load more posts”, nu cu scroll infinit, iar blocul cu anunțurile fixate ale facultății nu există încă; ele stau în capul comunității lor.

### 5.2 Comunitatea facultății și sub-comunități

- **Header:** banner neutru, inițialele facultății (ex. `ACS`), nume complet, număr de membri, buton **Urmărește**.
- **Tab-uri:** Postări · Materiale · Despre.
- **Coloana dreaptă (desktop):** descriere, reguli, moderatori, lista de sub-comunități grupate pe tip (Ani · Materii · Cluburi).
- **Sub-comunitatea** are același layout, cu un breadcrumb: `ACS › An 2`.

### 5.3 Vizitarea altei facultăți (doar citire)

Când Andrei (ACS) intră pe `/f/etti`:

- Vede totul: postări, comentarii, materiale.
- Sub header apare un banner: *„Ești student ACS. Aici poți citi, urmări și raporta, dar doar studenții ETTI pot posta, comenta și vota.”*
- Butoanele de vot sunt dezactivate, cu tooltip. Câmpul de comentariu e înlocuit cu același mesaj.
- „+ Postează” din această pagină alege implicit o comunitate din **facultatea lui**, nu ETTI.
- Poate **urmări** o comunitate ETTI (ex. un club), care îi apare apoi în tab-ul „Urmărite”.

### 5.4 Biblioteca de materiale

```mermaid
flowchart LR
    A["/f/acs/materiale"] --> B["Filtre: An · Semestru · Materie · Tip<br/>Curs · Laborator · Seminar · Examen · Altele"]
    B --> C["Listă grupată pe materie<br/>titlu · tip · an/sem · fișiere · autor · ▲ voturi"]
    C --> D["Click pe fișier → descărcare<br/>URL semnat, 5 min"]
    C --> E["Click pe titlu → /p/:id<br/>discuția despre material"]
```

Filtrele se reflectă în URL (`?year=2&course=PL&kind=EXAMEN`), deci pot fi trimise colegilor ca link.

### 5.5 Pagina unei postări

- Tipul postării (badge), comunitatea, autorul cu **badge-ul facultății** (`ACS`) și cu badge de rol (`Moderator`), data (relativă, cu data exactă în tooltip), „editat”.
- Conținut Markdown, galerie de imagini (click → lightbox) sau listă de fișiere.
- **Rezumat AI**, doar la postările lungi: un bloc restrâns deasupra textului. Rezumatul e generat de Ollama în fundal și apare când e gata, fără să întârzie publicarea.
- Bara de acțiuni: ▲ scor ▼ · 💬 comentarii · 🔗 copiază link · ⋯ (Raportează · Editează · Șterge · Fixează).
- Comentarii în arbore: sortare Top / Noi; după nivelul 6 apare „Continuă firul”; un fir se poate restrânge cu click pe linia verticală.

---

## 6. Creare de conținut

### 6.1 Compunerea unei postări

```mermaid
flowchart TD
    A["+ Postează"] --> B["Alege comunitatea<br/>doar facultatea ta și sub-comunitățile ei"]
    B --> C{"Tip"}
    C -- Discuție --> D["Titlu + text Markdown<br/>+ până la 10 poze, filtru opțional per poză"]
    C -- Material --> E["Titlu + descriere<br/>+ până la 5 fișiere de max. 25 MB<br/>+ materie · an · semestru · tip"]
    C -- "Anunț, doar moderatori" --> F["Titlu + text<br/>opțiuni: Fixează sus · Notifică membrii"]
    D & E & F --> G["Fișierele se urcă imediat<br/>bară de progres per fișier"]
    G --> H["Previzualizare"]
    H --> I["Publică"]
    I --> J{"Filtru rapid de limbaj"}
    J -- "cuvinte din lista neagră" --> J1["Înlocuite cu ***"]
    J --> K["Redirect la postare<br/>toast: Postare publicată"]
    K -.-> L["în fundal: notificări + verificare AI cu Ollama"]
```

**Detalii UX**

- **Ciorna** se salvează automat în `localStorage` la fiecare 5 s. La revenire: „Ai o ciornă nesalvată. Continuă?”
- **Tipul Anunț** nu apare deloc pentru cine nu e moderator (nu doar dezactivat).
- **Material:** câmpul „Materie” are autocomplete din materiile folosite deja în facultate, ca să nu apară duplicate de tipul „PL” vs „Proiectare Logica”.
- **Poze:** se pot reordona prin drag & drop; filtrul se alege per poză, cu o previzualizare mică.
- **Erori de upload** (tip nepermis, prea mare): apar per fișier, cu buton de reîncercare. Restul fișierelor rămân.
- **Părăsirea paginii** cu modificări nesalvate cere confirmare.

### 6.2 Editare și ștergere

| Acțiune | Cine | Efect |
|---|---|---|
| Editează postarea | autorul | Titlul și textul se pot modifica; tipul și comunitatea nu. Apare eticheta „editat” |
| Șterge postarea | autorul | Soft delete; în feed dispare; link-ul direct arată „Postare ștearsă de autor”, iar comentariile rămân vizibile |
| Editează sau șterge un comentariu | autorul | Comentariul șters devine „[șters]”, iar răspunsurile rămân |
| Comentariile de sub o postare ștearsă | oricine le votează; doar autorul le editează | Postarea ștearsă nu mai primește comentarii noi. Postarea ștearsă și comentariul șters nu se mai pot vota |

### 6.3 Voturi și comentarii

- **Votul** e optimist (UI-ul se actualizează imediat și revine dacă serverul dă eroare). Click pe același vot îl anulează.
- **Comentariile** acceptă Markdown simplu, 1–1000 de caractere, cu `Ctrl+Enter` pentru trimitere.
- **„Răspunde”** deschide un câmp inline sub comentariu.

---

## 7. Notificări

| Tip | Declanșator | Destinatari | Text (RO) |
|---|---|---|---|
| `NEW_ANNOUNCEMENT` | Anunț în comunitatea principală a facultății | Toți studenții activi ai facultății | 📌 Anunț nou în **ACS**: {titlu} |
| `NEW_ANNOUNCEMENT` | Anunț într-o sub-comunitate | Urmăritorii sub-comunității | 📌 Anunț nou în **ACS › An 2**: {titlu} |
| `POST_COMMENT` | Comentariu la postarea ta | Autorul postării | **{user}** a comentat la „{titlu}” |
| `COMMENT_REPLY` | Răspuns la comentariul tău | Autorul comentariului | **{user}** ți-a răspuns în „{titlu}” |
| `CONTENT_MODERATED` | Conținutul tău a fost ascuns sau șters | Autorul | Postarea ta „{titlu}” a fost ascunsă de moderatori. Motiv: {motiv} |
| `REPORT_RESOLVED` | Raportul tău a fost rezolvat | Raportorul | Raportul tău a fost analizat. Mulțumim! |
| `MOD_APPOINTED` | Ai fost numit moderator | Utilizatorul | Acum ești moderator în **ETTI** |
| `ACCOUNT_SUSPENDED` | Suspendare | Utilizatorul | Contul tău e suspendat până pe {data}. Motiv: {motiv} |

**Reguli**

- Nu primești notificări pentru propriile acțiuni.
- 🔔 din header arată numărul de necitite (`9+` peste 9), actualizat la 30 s.
- Dropdown-ul arată ultimele 10 notificări, iar „Vezi toate” duce la `/notifications`.
- Click pe o notificare o marchează ca citită și te duce la țintă (cu scroll la comentariu, dacă e cazul). Există și „Marchează toate ca citite”.
- Moderatorii **nu** primesc o notificare pentru fiecare raport. Văd un badge cu numărul de rapoarte deschise lângă link-ul „Moderare”.

✅ Blocul 1 al Fazei 4: `POST_COMMENT`, `COMMENT_REPLY`, `NEW_ANNOUNCEMENT` și `MOD_APPOINTED`, cu textele în engleză, ca restul interfeței. Anunțul ajunge doar la conturile cu email verificat. ✅ Blocul 2: `CONTENT_MODERATED`, pentru ascundere, scoatere și restaurare, cu motivul și fără numele moderatorului (la ascunderea automată, motivul e „Reported by 10 students”). ✅ Blocul 3: `REPORT_RESOLVED` ajunge la raportor la orice decizie care îi închide raportul (din coadă sau din pagina postării), fără decizie și fără numele moderatorului. Badge-ul cu rapoartele deschise lângă „Moderare” n-a intrat: coada se deschide din meniul contului. ✅ Blocul 4: `ACCOUNT_SUSPENDED`, cu data de sfârșit (sau „permanently”) și motivul, fără numele adminului.

---

## 8. Raportare și moderare

### 8.1 Fluxul complet

```mermaid
flowchart TD
    R["Student: ⋯ → Raportează"] --> R1["Motiv: Spam · Hărțuire · Conținut nepotrivit<br/>· Nu e locul potrivit · Altceva + detalii"]
    R1 --> R2["Raport trimis<br/>toast: Mulțumim, un moderator va verifica"]
    R2 --> Q{"Cel puțin 10 rapoarte distincte,<br/>de la conturi mai vechi de 3 zile?"}
    Q -- da --> H["Ascuns automat până la verificare"] --> M
    Q -- nu --> M["Coada de moderare a facultății<br/>/mod/:fac"]
    M --> A{"Decizia moderatorului"}
    A -- Păstrează --> A1["Raport respins<br/>conținutul rămâne sau e restaurat"]
    A -- Ascunde --> A2["HIDDEN, reversibil<br/>autorul e notificat"]
    A -- Șterge --> A3["REMOVED + motiv obligatoriu<br/>autorul e notificat"]
    A1 & A2 & A3 --> L["Intrare în jurnalul de audit<br/>+ notificare către raportor"]
```

### 8.2 Panoul de moderare `/mod/:fac`

✅ Blocul 3 al Fazei 4, cu codul facultății în adresă (`/mod/ACS`, jurnalul la `/mod/ACS/log`). Un moderator își vede facultățile, adminul pe toate 15; link-ul „Moderation” e în meniul contului.

| Tab | Conținut |
|---|---|
| **Rapoarte** | Rapoartele deschise, o intrare pe țintă, cea raportată mai demult prima. Fiecare rând: conținutul, comunitatea, autorul, vechimea, motivele grupate („3× Spam, 1× Hărțuire”) și detaliile raportorilor. Acțiuni: Păstrează · Ascunde · Șterge, cu un câmp pentru motiv; la o țintă ascunsă automat, Restaurează · Șterge |
| **Jurnal** | Toate acțiunile moderatorilor facultății și ascunderile automate: cine, ce, când, motiv, cele mai noi primele |

Tăiate pe 9 decembrie: tab-urile **Sub-comunități** și **Fixate**, care se fac din paginile comunității și ale postării. Filtrul Deschise / Rezolvate n-a intrat: ce s-a decis apare în Jurnal. Păstrează închide rapoartele ca `DISMISSED` și scrie `DISMISS` în jurnal, fără să-l notifice pe autor. Rapoartele din comunitățile fără facultate (`GENERAL`, făcute doar de admin) nu intră în nicio coadă; adminul le rezolvă din pagina postării.

Acțiunile rapide (Fixează, Ascunde, Șterge) sunt disponibile și direct din meniul ⋯ al postării.

---

## 9. Administrare `/admin`

| Secțiune | Fluxuri |
|---|---|
| **Facultăți** | Listă → editare (nume, cod, slug, ordine) → **Domenii de email**: adaugă, activează sau dezactivează. Un domeniu dezactivat blochează conturile noi, nu și pe cele existente |
| **Moderatori** | Alegi facultatea → cauți un utilizator (doar din acea facultate) → Numește. Revocarea se face din aceeași listă. Ambele acțiuni intră în audit |
| **Utilizatori** | Căutare după username sau email → profil cu statusul contului → Suspendă (1 / 7 / 30 de zile / permanent + motiv) sau Ridică suspendarea. Admin-ul poate schimba și facultatea, de exemplu la un transfer |
| **Audit** | Jurnal global, cu filtre pe actor, acțiune, facultate și interval |

✅ Blocul 4 al Fazei 4, în trei tab-uri: Moderators (`/admin`), Users (`/admin/users`) și Audit (`/admin/audit`). Căutarea arată cel mult 20 de conturi (fără text, cele mai noi), cu facultatea, rolul, facultățile moderate și suspendarea. Un cont suspendat se loghează și citește, dar nu postează, nu comentează, nu votează, nu raportează, nu-și editează postările și, dacă e moderator, nu decide în coadă (o vede, cu un mesaj). Își poate șterge postările, comentariile și comunitatea goală, dar nu și contul până la sfârșitul suspendării: ștergerea i-ar elibera emailul pentru un cont nou. Sesiunile lui rămân, iar un banner îi spune până când; profilul se recitește când revine pe tab. O suspendare nouă o înlocuiește pe cea veche; ridicarea ei nu trimite notificare. Numirile, scoaterile de moderatori, suspendările și ridicările lor apar doar în Audit, nu și în jurnalul `/mod` al facultății. Nu au intrat: tab-ul Facultăți (editarea facultăților și a domeniilor, tăiată pe 9 decembrie) și schimbarea facultății la un transfer.

---

## 10. Profil și setări

**Profil public `/u/:username`:** avatar, nume afișat, badge-ul facultății, anul de studiu, badge de rol, data înscrierii. Tab-uri: Postări · Comentarii.

**Setări `/settings`**

| Tab | Conținut |
|---|---|
| Profil | Avatar (upload + decupare pătrată), nume afișat, an de studiu |
| Preferințe | Limbă (Română / English), temă (Sistem / Luminos / Întunecat) |
| Securitate | Schimbă parola (cere parola curentă), Deconectează toate dispozitivele |
| Cont | Șterge contul: confirmare cu parola și textul „ȘTERGE”. Explicație: postările și comentariile lui apar ca „[deleted]”, iar răspunsurile celorlalți rămân. Pozele lui se șterg din storage |

---

## 11. Stări

### 11.1 Contul

```mermaid
stateDiagram-v2
    [*] --> PENDING_VERIFICATION: înregistrare
    PENDING_VERIFICATION --> ACTIVE: cod corect
    PENDING_VERIFICATION --> [*]: neverificat 7 zile, curățare automată
    ACTIVE --> SUSPENDED: admin suspendă
    SUSPENDED --> ACTIVE: expiră sau admin ridică
    ACTIVE --> DELETED: utilizatorul își șterge contul
```

### 11.2 Postarea sau comentariul

```mermaid
stateDiagram-v2
    [*] --> PUBLISHED: publicare
    PUBLISHED --> HIDDEN: moderator, 10 rapoarte sau AI
    HIDDEN --> PUBLISHED: moderator restaurează
    HIDDEN --> REMOVED: moderator șterge
    PUBLISHED --> REMOVED: moderator șterge
    PUBLISHED --> DELETED_BY_AUTHOR: autorul șterge
```

Ce vede fiecare: `HIDDEN` e vizibil doar pentru autor (cu un banner explicativ) și pentru moderatori. `REMOVED` și `DELETED_BY_AUTHOR` apar ca placeholder, iar comentariile rămân.

### 11.3 Raportul

```mermaid
stateDiagram-v2
    [*] --> OPEN
    OPEN --> RESOLVED: ascuns sau șters
    OPEN --> DISMISSED: păstrat
```

---

## 12. Erori și mesaje

Backend-ul trimite un `code` stabil, iar frontend-ul îl traduce (`locales/ro.json`, `locales/en.json`).

| `code` | RO | EN |
|---|---|---|
| `EMAIL_DOMAIN_NOT_ALLOWED` | Folosește adresa de student UPB (ex. nume@stud.acs.upb.ro). | Use your UPB student email (e.g. name@stud.acs.upb.ro). |
| `EMAIL_TAKEN` | Există deja un cont cu acest email. | An account with this email already exists. |
| `USERNAME_TAKEN` | Username-ul e deja folosit. | That username is taken. |
| `VERIFICATION_CODE_INVALID` | Cod greșit. Mai ai {n} încercări. | Wrong code. {n} attempts left. |
| `VERIFICATION_CODE_EXPIRED` | Codul a expirat. Cere unul nou. | The code expired. Request a new one. |
| `RESEND_COOLDOWN` | Poți cere un cod nou în {s} secunde. | You can request a new code in {s} seconds. |
| `ACCOUNT_NOT_VERIFIED` | Verifică-ți emailul ca să continui. | Verify your email to continue. |
| `ACCOUNT_SUSPENDED` | Contul tău e suspendat până pe {date}. | Your account is suspended until {date}. |
| `NOT_FACULTY_MEMBER` | Doar studenții {faculty} pot participa aici. | Only {faculty} students can participate here. |
| `MODERATOR_REQUIRED` | Doar moderatorii pot face asta. | Only moderators can do this. |
| `PIN_LIMIT_REACHED` | Poți fixa maximum 3 postări. Scoate una mai întâi. | You can pin up to 3 posts. Unpin one first. |
| `FILE_TOO_LARGE` | Fișierul depășește {max} MB. | File exceeds {max} MB. |
| `FILE_TYPE_NOT_ALLOWED` | Tip de fișier nepermis. | File type not allowed. |
| `RATE_LIMITED` | Prea multe încercări. Mai încearcă în {s} s. | Too many attempts. Try again in {s}s. |
| `ALREADY_REPORTED` | Ai raportat deja acest conținut. | You already reported this. |

---

## 13. Post-MVP (idei pentru mai târziu)

Căutare full-text (Postgres FTS cu `unaccent`, ca „matematica” să găsească „matematică”) · notificări în timp real (SSE) · evenimente cu calendar și RSVP · postări salvate · PWA instalabilă · mențiuni `@user` · sondaje · rezumat AI pentru PDF-uri · rol de profesor pentru `@upb.ro`.
