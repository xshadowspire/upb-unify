# UPB Unify — Design

> **Status:** propunere v0.1 · **Actualizat:** 2026-11-24
> **Direcție aleasă:** instituțional uniform. Alb și gri deschis, albastru UPB, aceeași identitate pentru toate facultățile, care se disting doar prin cod (`ACS`, `ETTI`). Temă luminoasă și întunecată, interfață RO + EN.
> **Documente înrudite:** [architecture.md](architecture.md) · [userflow.md](userflow.md) · [techstack.md](techstack.md)

---

## 1. Concept: avizierul

Orice facultate din UPB are un **avizier**: panoul de pe hol cu foi A4 prinse în pioneze, unde apar orarul, sesiunea, cazarea și bursele. Restul informației circulă pe grupuri de WhatsApp. UPB Unify le adună pe amândouă: avizierul devine online, iar discuțiile de pe hol au un loc ordonat.

Din ideea asta vine **singurul element vizual „îndrăzneț”** al interfeței: **anunțurile fixate arată ca foi de avizier.** Sunt foi albe cu colțuri aproape drepte, o bandă subțire albastră sus, data în colț ca pe un document oficial și o umbră ușoară de hârtie. Restul interfeței rămâne disciplinat și liniștit, ca să nu concureze cu ele.

Un al doilea detaliu, mai discret, vine tot din lumea Politehnicii: **metadatele unui material de curs** (materie, an, semestru, tip) sunt așezate într-un grid cu chenar inspirat din **cartușul** (indicatorul) de la Desen tehnic. Gridul e o structură care chiar organizează informația, nu ornament.

---

## 2. Principii

1. **Conținutul e pe primul plan.** Interfața e un cadru neutru; culoarea apare doar unde înseamnă ceva (acțiune principală, anunț, stare).
2. **Un singur accent.** Albastrul UPB e singura culoare de brand. Facultățile nu primesc culori proprii.
3. **Structura transmite informație.** Chenarele, liniile și grid-urile apar doar unde separă lucruri cu adevărat diferite, nu ca decor.
4. **Același lucru arată mereu la fel.** Un tip de postare, un buton sau un mesaj de eroare au o singură formă în toată aplicația.
5. **Accesibil din start:** contrast AA, focus vizibil, ținte mari pe mobil, fără informație transmisă doar prin culoare.

---

## 3. Culori

### 3.1 Paleta de bază

| Token | Rol | Light | Dark |
|---|---|---|---|
| `background` | Fundalul paginii („peretele” pe care stă avizierul) | `#F5F6F8` | `#0E1420` |
| `surface` | Foi, panouri, meniuri | `#FFFFFF` | `#151D2B` |
| `surface-muted` | Zone secundare, hover, fundal pentru imagini | `#EEF1F5` | `#1B2536` |
| `foreground` | Text principal | `#18202E` | `#E7EBF2` |
| `muted-foreground` | Text secundar: dată, contoare, ajutor | `#5A6474` | `#9AA5B6` |
| `border` | Linii și chenare | `#DDE2EA` | `#2A3547` |
| `primary` | **Albastru UPB**: acțiuni, linkuri, banda avizierului | `#0B3D91` | `#8FB2F5` |
| `primary-hover` | Hover/apăsat pe `primary` | `#0A3478` | `#A9C4F8` |
| `primary-foreground` | Text pe fundal `primary` | `#FFFFFF` | `#0E1420` |
| `primary-soft` | Fundal pentru selecție, tab activ, vot activ | `#E7EEF9` | `#1C2A45` |

**Culori semantice** (doar pentru stări, niciodată decorativ)

| Token | Light | Dark | Folosire |
|---|---|---|---|
| `danger` | `#B42318` | `#F08A80` | Erori, ștergere, conținut eliminat |
| `success` | `#1F7A4D` | `#6FCF9C` | Confirmări, raport rezolvat |
| `warning` | `#9A5B00` | `#E8B65A` | Cont suspendat, mod demo, citire în altă facultate |

> `#0B3D91` e o aproximare a albastrului UPB. Dacă găsești manualul de identitate vizuală al universității, înlocuiește valoarea; restul paletei e construit în jurul ei.

### 3.2 Contraste verificate (WCAG 2.2)

| Combinație | Raport | Nivel |
|---|---|---|
| `primary` pe `surface` (light) | ~10 : 1 | AAA |
| `muted-foreground` pe `background` (light) | ~5,5 : 1 | AA |
| `primary` pe `surface` (dark) | ~7,9 : 1 | AAA |
| `primary-foreground` pe `primary` (dark) | ~8,6 : 1 | AAA |

### 3.3 Reguli

- Butonul principal (`primary`, plin) apare **o singură dată pe ecran**: „Postează”, „Publică”, „Creează cont”. Restul butoanelor sunt secundare (chenar) sau text.
- Votul activ: săgeata și scorul devin `primary`. Downvote-ul activ folosește `muted-foreground` îngroșat, nu roșu, ca să nu pară o eroare.
- Facultățile **nu** au culori. Diferența vine din cod (`ACS`), nume și conținut.

---

## 4. Tipografie

**Familie unică: [Archivo](https://fonts.google.com/specimen/Archivo)** (Google Fonts, font variabil cu axele `wght` 100–900 și `wdth` 62–125, subsetul `latin-ext` pentru ă â î ș ț).

De ce Archivo și nu Inter, cum e acum: e o grotescă cu rădăcini tehnice, iar axa de lățime ne lasă să folosim **variante ușor înguste pentru titluri și coduri de facultate**. Codurile arată ca etichetele de pe ușile laboratoarelor, iar textul lung rămâne în lățime normală, ușor de citit. Un singur font înseamnă și un singur fișier de încărcat.

> Înainte de adoptare, verifică randarea pentru ș și ț cu virgulă (U+0219, U+021B), nu cu sedilă.

### 4.1 Scara

Scară modulară cu raport ~1,2, bază 16 px.

| Token | Mărime / line-height | Greutate · lățime | Folosire |
|---|---|---|---|
| `display` | 40 / 44 | 700 · 88 | Doar titlul de pe landing |
| `h1` | 28 / 34 | 650 · 92 | Numele comunității, titlul postării pe pagina ei |
| `h2` | 23 / 30 | 600 · 95 | Secțiuni („Avizier”, „Comentarii”) |
| `h3` | 19 / 26 | 600 · 100 | Titlul postării în feed, titlul unei foi de avizier |
| `body` | 16 / 25 | 400 · 100 | Textul postărilor și comentariilor |
| `small` | 14 / 20 | 400–500 · 100 | Autor, dată, contoare, ajutor la formulare |
| `xs` | 12 / 16 | 500 · 100 | Badge-uri, contorul de notificări |
| `code` (facultate) | 13 / 16 | 700 · 80 | Codurile `ACS`, `ETTI` |

### 4.2 Reguli

- Textul postărilor are **maximum ~70 de caractere pe rând** (`max-w-[68ch]`).
- Titlurile folosesc **sentence case**: „Orarul pentru semestrul II e publicat”, nu „Orarul Pentru Semestrul II”.
- **Nimic scris integral cu majuscule** în afară de acronimele care sunt oricum majuscule (`ACS`, `PL`).
- Cifrele din contoare și scoruri folosesc `font-variant-numeric: tabular-nums`, ca să nu „sară” când se schimbă.

---

## 5. Spațiere, colțuri, umbre, iconuri

**Spațiere:** grilă de 4 px. Valorile folosite sunt 4 · 8 · 12 · 16 · 24 · 32 · 48 · 64.

**Colțurile urmează ierarhia**, nu o valoare unică peste tot:

| Element | Rază | De ce |
|---|---|---|
| Foaie de avizier, cartuș de material | 2 px | Hârtie și desen tehnic |
| Panouri (feed, coloane laterale, dialoguri) | 10 px | Containere mari |
| Butoane, câmpuri, meniuri | 6 px | Controale |
| Chip de facultate, badge | 4 px | Etichete mici |
| Avatar | rotund | Persoane |

**Umbre:** aproape deloc, structura vine din chenare de 1 px. Excepții:

- foile de avizier: `0 1px 0 border, 0 6px 16px -8px rgb(24 32 46 / .18)` (hârtie ușor ridicată);
- meniurile dropdown și dialogurile (straturi peste conținut).

**Iconuri:** [Lucide](https://lucide.dev), linie de 1,75 px, 18 px în text, 20 px în navigare. Iconurile apar **mereu împreună cu un text** (sau cu `aria-label` acolo unde spațiul nu permite).

| Concept | Icon |
|---|---|
| Anunț | `megaphone` |
| Fixat | `pin` |
| Material | `file-text` (PDF) · `file-archive` (ZIP) · `file` (altele) |
| Discuție | `message-square` |
| Comentarii | `message-circle` |
| Vot | `arrow-big-up` / `arrow-big-down` |
| Raportează | `flag` |
| Moderare | `shield` |

---

## 6. Layout

### 6.1 Breakpoint-uri

| Lățime | Layout |
|---|---|
| < 768 px (mobil) | O coloană + bară de navigare jos; avizierul se derulează orizontal |
| 768–1279 px (tabletă / laptop mic) | Navigare stângă de 72 px (doar iconuri, cu tooltip) + feed; info comunitate deasupra feed-ului |
| ≥ 1280 px (desktop) | 240 px navigare · max. 680 px feed · 300 px informații despre comunitate |

### 6.2 Aliniere

Totul e **aliniat la stânga**: titluri, text, metadate. Centrarea apare doar în stările goale și pe landing. Feed-ul nu se întinde pe toată lățimea; rămâne o coloană de citit.

### 6.3 Feed-ul e o listă, nu un teanc de carduri

Postările din feed sunt **rânduri într-un singur panou**, separate prin linii de 1 px, și nu carduri separate cu umbre. Așa feed-ul se citește ca o listă, iar foile de avizier de deasupra ies în evidență prin contrast.

---

## 7. Componente

| Componentă | Descriere |
|---|---|
| **AppShell** | TopBar + SideNav + `<main>` + RightRail; `BottomNav` pe mobil |
| **TopBar** | Logo, „Explorează”, „+ Postează” (singurul buton plin), 🔔 cu contor, avatar cu meniu (Profil, Setări, Moderare, Admin, Ieși) |
| **FacultyCode** | Chip cu chenar de 1 px, cod scris îngust și bold: `[ACS]`. Apare lângă autor peste tot, pentru că studenții citesc și în alte facultăți. Toate cele 15 facultăți au cod (`[ENERG]`, `[Tr]`…), în același stil |
| **NoticeSheet** (foaie de avizier) | Bandă `primary` de 3 px sus, data în dreapta sus („22 nov.”), titlu `h3`, primele 2 rânduri din text, autorul cu rolul. Pe desktop 3 pe un rând; pe mobil derulare orizontală cu snap |
| **PostRow** | Vot vertical în stânga; în dreapta tipul (icon + cuvânt), comunitatea, titlul, extras sau previzualizare, apoi autor, timp și comentarii |
| **VoteControl** | ▲ scor ▼; `aria-pressed`; scor cu `tabular-nums`; dezactivat cu tooltip în alte facultăți |
| **ImageGrid** | 1 imagine: lățime completă, max. 520 px înălțime, `object-contain` pe `surface-muted`. 2: două coloane. 3: una mare + două mici. 4+: 2×2 cu „+N” pe ultima |
| **MaterialCartus** | Lista de fișiere (icon, nume, mărime, „Descarcă”) + grid cu chenar: Materie · An · Semestru · Tip, cu autorul și data pe ultimul rând |
| **CommentThread** | Linie verticală de 1 px pe fiecare nivel (click = restrânge); indentare 16 px; după nivelul 6, „Continuă firul” |
| **Composer** | Selector de comunitate, tabs de tip (Discuție / Material / Anunț), câmpuri specifice tipului, zonă de upload cu progres per fișier, „Previzualizare” / „Publică” |
| **Banner** | Mesaj pe toată lățimea, cu icon și text. Variante: `info` (citești în altă facultate), `warning` (mod demo, cont suspendat), `danger` (conținut ascuns de moderatori) |
| **RoleBadge** | `Moderator` (icon `shield` + text, `primary-soft`), `Admin` |
| **EmptyState** | Icon mare în `muted-foreground`, o propoziție despre ce e aici, o acțiune |
| **Skeleton** | Aceeași formă ca rândul final, fără animație de tip „shimmer” când e activ `prefers-reduced-motion` |
| **Toast** | Jos-stânga pe desktop, sus pe mobil; dispare după 4 s; erorile rămân până sunt închise |

Componentele de bază (Dialog, DropdownMenu, Tabs, Tooltip, Popover) vin din **shadcn/ui** (Radix), stilizate cu tokenii de mai sus.

---

## 8. Ecrane

### 8.1 Landing

Prima impresie e chiar avizierul: un avizier cu foi reale de exemplu, lângă un titlu care spune direct ce e aplicația.

```
┌──────────────────────────────────────────────────────────────────────┐
│ ▣ UPB Unify                                   Autentificare          │
├──────────────────────────────────────────────────────────────────────┤
│                                                                      │
│  Avizierul facultății tale,            ┌──────────┐ ┌──────────┐     │
│  online                                │▀▀▀▀▀▀▀▀▀▀│ │▀▀▀▀▀▀▀▀▀▀│     │
│                                        │   22 nov.│ │   20 nov.│     │
│  Anunțuri de la reprezentanți,         │ Orarul   │ │ Restanțe │     │
│  materiale de la colegi și discuții    │ pentru   │ │ 1–7 sept.│     │
│  pe ani și materii. Doar pentru        │ sem. II  │ └──────────┘     │
│  studenții UPB.                        └──────────┘  ┌──────────┐    │
│                                                      │▀▀▀▀▀▀▀▀▀▀│    │
│  [ Creează cont cu emailul de student ]              │ Cazare:  │    │
│    Încearcă demo                                     │ lista    │    │
│                                                      └──────────┘    │
├──────────────────────────────────────────────────────────────────────┤
│  Anunțuri         Materiale            Discuții                      │
│  Fixate sus,      Organizate pe        Pe facultate, an, materie     │
│  cu notificare    an și materie        sau club                      │
├──────────────────────────────────────────────────────────────────────┤
│  Proiect studențesc, neafiliat oficial cu Universitatea Politehnica  │
│  din București.                                     Română | English │
└──────────────────────────────────────────────────────────────────────┘
```

Foile de pe landing sunt ușor rotite (±1°) și suprapuse, ca pe un avizier real. **Este singurul loc** unde apare rotația; în aplicație foile stau drept, aliniate în grid.

### 8.2 Feed (desktop ≥ 1280 px)

```
┌───────────────────────────────────────────────────────────────────────────┐
│ ▣ UPB Unify          Explorează          [ + Postează ]   🔔 3   (AP) ▾  │
├─────────────┬──────────────────────────────────────────┬──────────────────┤
│ Facultatea  │ Facultatea mea   Urmărite   Toate        │ [ACS]            │
│ mea   [ACS] │ Noi ▾    Toate tipurile ▾                │ Automatică și    │
│             │                                          │ Calculatoare     │
│ Urmărite    │ Avizier                                  │ 4 213 studenți   │
│  An 2       │ ┌────────────┐ ┌────────────┐ ┌────────┐ │                  │
│  PL         │ │▀▀▀▀▀▀▀▀▀▀▀▀│ │▀▀▀▀▀▀▀▀▀▀▀▀│ │▀▀▀▀▀▀▀▀│ │ Sub-comunități   │
│  LSAC       │ │     22 nov.│ │     20 nov.│ │ 18 nov.│ │ Ani    1 2 3 4   │
│             │ │ Orarul sem.│ │ Restanțe   │ │ Cazare │ │ Materii PL, SD   │
│ Materiale   │ │ II publicat│ │ 1–7 sept.  │ │ cămine │ │ Cluburi LSAC     │
│             │ └────────────┘ └────────────┘ └────────┘ │                  │
│ Moderare  2 │ ┌──────────────────────────────────────┐ │ Moderatori       │
│             │ │ ▲  Discuție în ACS › An 2            │ │ Ioana M.         │
│             │ │42  Cine are notițele de la cursul 5? │ │                  │
│             │ │ ▼  Andrei P. [ACS]  acum 2 ore   💬 12│ │                  │
│             │ ├──────────────────────────────────────┤ │                  │
│             │ │ ▲  Material în ACS › PL              │ │                  │
│             │ │87  Subiecte examen PL 2025           │ │                  │
│             │ │ ▼  📄 subiecte-pl-2025.pdf  1,2 MB   │ │                  │
│             │ │    Maria I. [ACS]  ieri          💬 5 │ │                  │
│             │ └──────────────────────────────────────┘ │                  │
└─────────────┴──────────────────────────────────────────┴──────────────────┘
```

### 8.3 Feed (mobil)

```
┌────────────────────────────┐
│ ▣ UPB Unify          🔔 3  │
│ Facultatea mea ▾    Noi ▾  │
├────────────────────────────┤
│ Avizier                 3  │
│ ┌───────────┐┌──────────   │  ← derulare orizontală
│ │▀▀▀▀▀▀▀▀▀▀▀││▀▀▀▀▀▀▀▀▀▀   │
│ │   22 nov. ││   20 nov.   │
│ │ Orarul    ││ Restanțe    │
│ └───────────┘└──────────   │
├────────────────────────────┤
│ Discuție în ACS › An 2     │
│ Cine are notițele de la    │
│ cursul 5?                  │
│ ▲ 42 ▼      💬 12   2 ore  │
├────────────────────────────┤
│ Material în ACS › PL       │
│ Subiecte examen PL 2025    │
│ 📄 subiecte-pl-2025.pdf    │
│ ▲ 87 ▼      💬 5    ieri   │
├────────────────────────────┤
│  Feed  Explorează  ➕  🔔  Eu │
└────────────────────────────┘
```

### 8.4 Postare (detaliu)

```
┌──────────────────────────────────────────────────────────┐
│ ACS › PL                                                 │
│ Material                                                 │
│ Subiecte examen PL 2025                          (h1)    │
│ Maria Ionescu [ACS]   18 nov. 2026, editat               │
│                                                          │
│ Am pus subiectele din iunie și rezolvările mele.         │
│ Verificați problema 3, nu sunt sigură de ea.             │
│                                                          │
│ ┌──────────────────────────────────────────────────────┐ │
│ │ 📄 subiecte-pl-2025.pdf          1,2 MB    Descarcă  │ │
│ │ 📄 rezolvari.pdf                 640 KB    Descarcă  │ │
│ ├──────────────────┬─────────┬────────────┬────────────┤ │
│ │ Materie          │ An      │ Semestru   │ Tip        │ │
│ │ Proiectare Logică│ 2       │ 1          │ Examen     │ │
│ └──────────────────┴─────────┴────────────┴────────────┘ │
│                                                          │
│ ▲ 87 ▼     💬 5 comentarii     Copiază linkul     ⋯      │
├──────────────────────────────────────────────────────────┤
│ Comentarii                     Top ▾                     │
│ [ Scrie un comentariu…                              ]    │
│ │ Andrei P. [ACS]  acum 3 ore                            │
│ │ La 3 cred că trebuia minimizat cu Karnaugh.            │
│ │ ▲ 4 ▼   Răspunde                                       │
│ │ │ Maria I. [ACS]  Moderator  acum 1 oră                │
│ │ │ Da, ai dreptate, corectez.                           │
└──────────────────────────────────────────────────────────┘
```

### 8.5 Compunere

```
┌──────────────────────────────────────────────────────────┐
│ Postare nouă                                             │
│ Comunitate  [ ACS › An 2                            ▾ ]  │
│                                                          │
│ ┌ Discuție ┐  Material   Anunț                           │
│                                                          │
│ Titlu       [                                        ]   │
│ Text        ┌─────────────────────────────────────────┐  │
│             │ B  I  Link  Listă  Cod      Markdown    │  │
│             │                                         │  │
│             └─────────────────────────────────────────┘  │
│ Poze        ┌──────┐ ┌──────┐ ┌ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ┐    │
│             │ img1 │ │ ▓▓▓▓ │   Trage pozele aici       │
│             │Sepia▾│ │ 64 % │ │ sau alege din fișiere │  │
│             └──────┘ └──────┘ └ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ┘    │
│                                                          │
│ Ciornă salvată acum 5 s     Previzualizare  [ Publică ]  │
└──────────────────────────────────────────────────────────┘
```

Tipul „Anunț” apare doar pentru moderatori. Pentru „Material”, zona de poze devine zonă de fișiere, iar sub ea apare cartușul de completat (Materie, An, Semestru, Tip).

### 8.6 Biblioteca de materiale

```
┌──────────────────────────────────────────────────────────┐
│ Materiale ACS                                            │
│ An [2 ▾]  Semestru [1 ▾]  Materie [Toate ▾]  Tip [Toate ▾]
├──────────────────────────────────────────────────────────┤
├──────────────────────────────────────────────────────────┤
│ Proiectare Logică                                   12   │
│   Examen    Subiecte examen PL 2025     2 fișiere  ▲ 87  │
│   Curs      Curs 5: circuite secvențiale  PDF      ▲ 31  │
│   Laborator Lab 3 rezolvat               ZIP      ▲ 12  │
├──────────────────────────────────────────────────────────┤
│ Structuri de Date                                    8   │
│   …                                                      │
└──────────────────────────────────────────────────────────┘
```

### 8.7 Verificare + Inbox demo

```
┌───────────────────────────────┐  ┌──────────────────────────────┐
│ Verifică-ți emailul           │  │ Inbox demo                   │
│                               │  │ ⚠ Mod demo: aici apar        │
│ Am trimis un cod de 6 cifre   │  │ emailurile pe care aplicația │
│ la andrei.popescu@stud.acs.   │  │ le-ar trimite.               │
│ upb.ro                        │  ├──────────────────────────────┤
│                               │  │ Către: andrei.popescu@stud…  │
│ ┌──┐┌──┐┌──┐ ┌──┐┌──┐┌──┐     │  │ Codul tău UPB Unify          │
│ │4 ││8 ││1 │ │  ││  ││  │     │  │                              │
│ └──┘└──┘└──┘ └──┘└──┘└──┘     │  │ Codul de verificare:         │
│                               │  │        481 920               │
│ [ Verifică ]                  │  │ Expiră în 15 minute.         │
│ Retrimite codul (în 42 s)     │  │                              │
│ Deschide Inbox demo           │  │ [ Copiază codul ]            │
└───────────────────────────────┘  └──────────────────────────────┘
```

Pe desktop, Inbox-ul demo se deschide ca **panou lateral** lângă formular, ca evaluatorul să vadă tot fluxul pe un singur ecran.

### 8.8 Panou de moderare

```
┌──────────────────────────────────────────────────────────┐
│ Moderare ACS                                             │
│ Rapoarte 2   Sub-comunități   Fixate   Jurnal            │
├──────────────────────────────────────────────────────────┤
│ Deschise ▾                                               │
│ ┌──────────────────────────────────────────────────────┐ │
│ │ Postare în ACS › An 2           acum 40 min          │ │
│ │ „Vând teme rezolvate, scrieți-mi în privat”           │ │
│ │ 3× Spam   1× Nu e locul potrivit                     │ │
│ │ Motiv [                         ]                    │ │
│ │ Păstrează     Ascunde     [ Șterge ]                 │ │
│ └──────────────────────────────────────────────────────┘ │
└──────────────────────────────────────────────────────────┘
```

---

## 9. Mișcare

- **Fără animații de intrare** pe secțiuni sau carduri și fără hover animat pe fiecare rând.
- Mișcarea apare doar **ca răspuns la o acțiune**: votul (scorul se schimbă cu un mic salt vertical, 120 ms), restrângerea unui fir (înălțime, 160 ms), deschiderea dialogurilor și meniurilor (opacitate + 4 px, 140 ms), toast-urile.
- Singurul moment „orchestrat” e pe landing: foile de avizier se așază una câte una la prima încărcare (max. 600 ms în total).
- Cu `prefers-reduced-motion: reduce` toate duratele devin 0, iar foile apar direct.

---

## 10. Ton și text

- **Tu, nu dumneavoastră.** Prietenos și direct, ca între colegi: „Postarea ta a fost publicată.”
- **Butoanele spun exact ce se întâmplă**, iar numele acțiunii rămâne același pe tot fluxul: „Publică” → toast „Postare publicată”; „Raportează” → „Raport trimis”.
- **Lucrurile se numesc cum le știu studenții:** avizier, materie, an, semestru, restanță, sub-comunitate. Nu „entitate”, „resursă” sau „canal”.
- **Erorile spun ce s-a întâmplat și ce poți face**, fără scuze și fără vagi: „Fișierul depășește 25 MB. Comprimă-l sau împarte-l în mai multe părți.”
- **Stările goale invită la acțiune:**

| Ecran | Text |
|---|---|
| Feed gol | Încă nu a postat nimeni în ACS. Începe tu o discuție. **[Postează]** |
| Materiale cu filtre fără rezultat | Niciun material pentru An 2, semestrul 1. Urcă primul material. |
| Notificări | Nicio notificare. Aici apar răspunsurile la comentariile tale și anunțurile noi. |
| Rapoarte (moderator) | Niciun raport deschis. |

---

## 11. Temă întunecată

- Opțiuni: **Sistem** (implicit) · Luminos · Întunecat; salvată în `localStorage` și în profil.
- Implementare: clasa `.dark` pe `<html>`, setată de un mic script inline în `index.html` **înainte de randare**, ca să nu apară o pâlpâire albă la încărcare.
- Pe dark, `primary` devine un albastru deschis (`#8FB2F5`), iar butonul principal are text închis pe el.
- Foile de avizier rămân cu un ton mai deschis decât fundalul (`surface`), ca să păstreze ideea de hârtie.
- Imaginile din postări **nu** se întunecă și nu se filtrează.

---

## 12. Interfață bilingvă (RO / EN)

- Comutatorul de limbă e în Setări și în footer-ul de pe landing. Limba implicită vine din browser, apoi din profil.
- Textele în română sunt cu ~20–30% mai lungi decât în engleză, deci **niciun buton sau tab nu are lățime fixă**.
- **Pluralul** se face prin i18next cu `Intl.PluralRules`. Româna are trei forme: `1 comentariu` · `2 comentarii` · `20 de comentarii`.
- **Datele:** `Intl.RelativeTimeFormat` („acum 2 ore” / „2 hours ago”); data absolută în tooltip („24 nov. 2026, 14:30”).
- **Numerele:** `Intl.NumberFormat` („4.213” în RO, „4,213” în EN; „1,2 MB” / „1.2 MB”).
- Conținutul scris de utilizatori **nu** se traduce; doar interfața.

---

## 13. Accesibilitate

| Cerință | Implementare |
|---|---|
| Contrast AA | Tokenii din §3 sunt verificați; orice culoare nouă se verifică înainte de folosire |
| Focus vizibil | Contur de 2 px `primary` cu 2 px distanță (`ring-2 ring-offset-2`), doar la `:focus-visible` |
| Ținte | Min. 24×24 px (WCAG 2.2) pe desktop, 44×44 px pe mobil (vot, butoane din bara de jos) |
| Tastatură | Link „Sari la conținut”; toate meniurile Radix sunt navigabile cu tastatura; `j`/`k` pentru postarea următoare/anterioară în feed (opțional) |
| Cititoare de ecran | `aria-pressed` pe vot; `aria-live="polite"` pentru toast-uri și contorul de notificări; comentariile ca liste imbricate |
| Culoarea nu e singurul semnal | Tipul postării = icon + cuvânt; erorile = icon + text; votul activ = culoare + îngroșare |
| Imagini | Câmp opțional „Descriere imagine” (alt) la upload, cu valoarea implicită „Imagine atașată de {autor}” |

---

## 14. Implementare (Tailwind v4 + shadcn/ui)

```css
/* src/styles/theme.css */
@import "tailwindcss";

@custom-variant dark (&:where(.dark, .dark *));

:root {
  --background: #F5F6F8;
  --surface: #FFFFFF;
  --surface-muted: #EEF1F5;
  --foreground: #18202E;
  --muted-foreground: #5A6474;
  --border: #DDE2EA;
  --primary: #0B3D91;
  --primary-hover: #0A3478;
  --primary-foreground: #FFFFFF;
  --primary-soft: #E7EEF9;
  --danger: #B42318;
  --success: #1F7A4D;
  --warning: #9A5B00;
  --ring: var(--primary);
}

.dark {
  --background: #0E1420;
  --surface: #151D2B;
  --surface-muted: #1B2536;
  --foreground: #E7EBF2;
  --muted-foreground: #9AA5B6;
  --border: #2A3547;
  --primary: #8FB2F5;
  --primary-hover: #A9C4F8;
  --primary-foreground: #0E1420;
  --primary-soft: #1C2A45;
  --danger: #F08A80;
  --success: #6FCF9C;
  --warning: #E8B65A;
}

@theme inline {
  --color-background: var(--background);
  --color-surface: var(--surface);
  --color-surface-muted: var(--surface-muted);
  --color-foreground: var(--foreground);
  --color-muted-foreground: var(--muted-foreground);
  --color-border: var(--border);
  --color-primary: var(--primary);
  --color-primary-hover: var(--primary-hover);
  --color-primary-foreground: var(--primary-foreground);
  --color-primary-soft: var(--primary-soft);
  --color-danger: var(--danger);
  --color-success: var(--success);
  --color-warning: var(--warning);
  --color-ring: var(--ring);

  --font-sans: "Archivo", ui-sans-serif, system-ui, sans-serif;

  --radius-sheet: 2px;
  --radius-chip: 4px;
  --radius-control: 6px;
  --radius-panel: 10px;
}

body {
  background: var(--background);
  color: var(--foreground);
  font-family: var(--font-sans);
}
```

shadcn/ui folosește propriile nume de variabile (`--card`, `--popover`, `--accent`...). La instalare, le mapăm pe tokenii de mai sus: `--card` → `--surface`, `--accent` → `--primary-soft` și așa mai departe.

---

## 15. Ce am evitat intenționat

| Varianta „implicită” | Ce facem în loc | De ce |
|---|---|---|
| Feed din carduri identice cu umbre | Listă de rânduri într-un singur panou | Feed-ul e o listă de citit; contrastul scoate în evidență avizierul |
| O singură rază de colț peste tot | Raze pe ierarhie: hârtie 2 px, controale 6 px, panouri 10 px | Forma spune ce fel de obiect e |
| Inter, fontul implicit pentru orice aplicație | Archivo cu lățime variabilă | Caracter tehnic potrivit pentru Politehnică, tot sobru |
| Etichete scrise cu majuscule deasupra fiecărei secțiuni | Titluri în sentence case | Mai calm, mai ușor de citit |
| Animații de intrare pe fiecare secțiune | Un singur moment pe landing + mișcare doar ca răspuns la acțiuni | Interfața rămâne liniștită |
| Culoare per facultate | Cod de facultate în chip neutru | Cerința „instituțional uniform” |
| Logo-ul sau stema oficială UPB | Wordmark propriu „UPB Unify” + disclaimer | Proiectul nu e oficial; evităm folosirea mărcii universității |
