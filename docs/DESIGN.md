---
name: UPB Unify
description: Avizierul facultății, calm și online. Un cadru instituțional liniștit și un singur albastru Politehnica.
colors:
  background: "#F4F6F9"
  surface: "#FFFFFF"
  surface-muted: "#EDF1F6"
  foreground: "#172231"
  muted-foreground: "#556274"
  border: "#DCE3EC"
  border-strong: "#B9C4D2"
  border-input: "#8693A5"
  primary: "#23557D"
  primary-hover: "#1B4566"
  primary-foreground: "#FFFFFF"
  primary-soft: "#E5EDF5"
  danger: "#B42318"
  danger-soft: "#FDECEA"
  success: "#1F7A4D"
  success-soft: "#E7F4EC"
  background-dark: "#0D141D"
  surface-dark: "#141E2A"
  surface-muted-dark: "#1B2735"
  foreground-dark: "#E6ECF3"
  muted-foreground-dark: "#9AA8B8"
  border-dark: "#263445"
  border-strong-dark: "#34465C"
  border-input-dark: "#5D6E83"
  primary-dark: "#8DB9E2"
  primary-hover-dark: "#A9CCEC"
  primary-foreground-dark: "#0D141D"
  primary-soft-dark: "#1A2D42"
  danger-dark: "#F08A80"
  danger-soft-dark: "#3A1D1D"
  success-dark: "#6FCF9C"
  success-soft-dark: "#15302A"
typography:
  headline:
    fontFamily: "Archivo, ui-sans-serif, system-ui, sans-serif"
    fontSize: "28px"
    fontWeight: 650
    lineHeight: "34px"
    letterSpacing: "-0.012em"
    fontVariation: "'wdth' 92"
  title:
    fontFamily: "Archivo, ui-sans-serif, system-ui, sans-serif"
    fontSize: "23px"
    fontWeight: 600
    lineHeight: "30px"
    letterSpacing: "-0.008em"
    fontVariation: "'wdth' 95"
  title-row:
    fontFamily: "Archivo, ui-sans-serif, system-ui, sans-serif"
    fontSize: "19px"
    fontWeight: 600
    lineHeight: "26px"
  section:
    fontFamily: "Archivo, ui-sans-serif, system-ui, sans-serif"
    fontSize: "15px"
    fontWeight: 650
    lineHeight: "20px"
  body:
    fontFamily: "Archivo, ui-sans-serif, system-ui, sans-serif"
    fontSize: "16px"
    fontWeight: 400
    lineHeight: "25px"
  control:
    fontFamily: "Archivo, ui-sans-serif, system-ui, sans-serif"
    fontSize: "15px"
    fontWeight: 600
    lineHeight: 1
  label:
    fontFamily: "Archivo, ui-sans-serif, system-ui, sans-serif"
    fontSize: "14px"
    fontWeight: 400
    lineHeight: "20px"
  caption:
    fontFamily: "Archivo, ui-sans-serif, system-ui, sans-serif"
    fontSize: "13px"
    fontWeight: 400
    lineHeight: "19px"
  nav-tab:
    fontFamily: "Archivo, ui-sans-serif, system-ui, sans-serif"
    fontSize: "12px"
    fontWeight: 550
    lineHeight: "16px"
  code:
    fontFamily: "Archivo, ui-sans-serif, system-ui, sans-serif"
    fontSize: "13px"
    fontWeight: 700
    lineHeight: "16px"
    letterSpacing: "0.01em"
    fontVariation: "'wdth' 78"
  wordmark:
    fontFamily: "Archivo, ui-sans-serif, system-ui, sans-serif"
    fontSize: "19px"
    fontWeight: 650
    lineHeight: 1
    letterSpacing: "-0.01em"
  wordmark-code:
    fontFamily: "Archivo, ui-sans-serif, system-ui, sans-serif"
    fontSize: "15px"
    fontWeight: 800
    lineHeight: 1
    letterSpacing: "0.02em"
    fontVariation: "'wdth' 76"
  code-plaque:
    fontFamily: "Archivo, ui-sans-serif, system-ui, sans-serif"
    fontSize: "40px"
    fontWeight: 800
    lineHeight: "44px"
    fontVariation: "'wdth' 76"
rounded:
  chip: "4px"
  control: "6px"
  panel: "10px"
  full: "999px"
spacing:
  xs: "4px"
  sm: "8px"
  md: "12px"
  lg: "16px"
  xl: "20px"
  2xl: "24px"
  3xl: "32px"
  4xl: "48px"
components:
  button-primary:
    backgroundColor: "{colors.primary}"
    textColor: "{colors.primary-foreground}"
    typography: "{typography.control}"
    rounded: "{rounded.control}"
    padding: "0 16px"
    height: "40px"
  button-primary-hover:
    backgroundColor: "{colors.primary-hover}"
  button-secondary:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.foreground}"
    typography: "{typography.control}"
    rounded: "{rounded.control}"
    padding: "0 16px"
    height: "40px"
  button-secondary-hover:
    backgroundColor: "{colors.surface-muted}"
  button-ghost:
    backgroundColor: "transparent"
    textColor: "{colors.muted-foreground}"
    typography: "{typography.control}"
    rounded: "{rounded.control}"
    padding: "0 16px"
    height: "40px"
  button-ghost-hover:
    backgroundColor: "{colors.surface-muted}"
    textColor: "{colors.foreground}"
  button-danger:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.danger}"
    typography: "{typography.control}"
    rounded: "{rounded.control}"
    padding: "0 16px"
    height: "40px"
  button-danger-hover:
    backgroundColor: "{colors.danger-soft}"
  button-sm:
    padding: "0 11px"
    height: "32px"
  icon-button:
    backgroundColor: "transparent"
    textColor: "{colors.muted-foreground}"
    rounded: "{rounded.control}"
    size: "38px"
  input:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.foreground}"
    typography: "{typography.body}"
    rounded: "{rounded.control}"
    padding: "8px 12px"
    height: "40px"
  search-input:
    backgroundColor: "{colors.surface-muted}"
    textColor: "{colors.foreground}"
    rounded: "{rounded.control}"
    padding: "0 12px 0 36px"
    height: "38px"
  code-chip:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.foreground}"
    typography: "{typography.code}"
    rounded: "{rounded.chip}"
    padding: "2px 6px 1px"
  code-chip-lg:
    typography: "{typography.code-plaque}"
    padding: "7px 14px 5px"
  wordmark-code:
    backgroundColor: "{colors.primary}"
    textColor: "{colors.primary-foreground}"
    typography: "{typography.wordmark-code}"
    rounded: "{rounded.chip}"
    padding: "4px 6px 3px"
  panel:
    backgroundColor: "{colors.surface}"
    rounded: "{rounded.panel}"
    padding: "20px"
  post-row:
    backgroundColor: "{colors.surface}"
    rounded: "{rounded.panel}"
    padding: "16px 18px 14px 10px"
  nav-link:
    textColor: "{colors.muted-foreground}"
    rounded: "{rounded.control}"
    padding: "0 10px"
    height: "38px"
  nav-link-active:
    backgroundColor: "{colors.primary-soft}"
    textColor: "{colors.primary}"
  vote-button:
    backgroundColor: "transparent"
    textColor: "{colors.muted-foreground}"
    rounded: "{rounded.control}"
    size: "32px"
  vote-button-active:
    textColor: "{colors.primary}"
  avatar:
    backgroundColor: "{colors.primary-soft}"
    textColor: "{colors.primary}"
    rounded: "{rounded.full}"
    size: "32px"
  menu:
    backgroundColor: "{colors.surface}"
    rounded: "{rounded.panel}"
    padding: "6px"
    width: "200px"
---

# Design System: UPB Unify

> **Status:** v1.0, sistemul livrat · **Actualizat:** 2026-12-02
> **Direcție aleasă:** instituțional uniform. Fundal gri rece, foi albe, albastrul UPB (măsurat pe upb.ro), aceeași identitate pentru toate comunitățile, care se disting doar prin cod. Temă luminoasă și întunecată. Interfața e deocamdată în engleză; RO + EN e planificat (vezi *Interfață bilingvă*).
> **Sursa de adevăr:** codul livrat în `frontend/` (`src/index.css`, `tailwind.config.js`, `index.html`, `src/components/`). Tokenii din frontmatter sunt normativi; unde planul inițial diferă de ce s-a livrat, documentul spune ce s-a livrat și marchează restul ca **planificat** sau **neadoptat**.
> **Documente înrudite:** [architecture.md](architecture.md) · [userflow.md](userflow.md) · [techstack.md](techstack.md)

## Overview

**Creative North Star: "Avizierul"**

Orice facultate din UPB are un **avizier**: panoul de pe hol cu foi A4 prinse în pioneze, unde apar orarul, sesiunea, cazarea și bursele. Restul informației circulă pe grupuri de WhatsApp. UPB Unify le adună pe amândouă: avizierul devine online, iar discuțiile de pe hol au un loc ordonat. Interfața e un cadru instituțional liniștit: un perete gri rece, foi albe cu linii de 1 px, un singur albastru care face treabă reală (acțiuni, linkuri, votul activ).

Fiecare postare din feed e o foaie albă separată, plată, la 12 px de următoarea, nu un card plutitor cu umbră. Densitatea e de aplicație de citit: o coloană de 680 px, text de 16/25, metadate de 14/20. Singurul detaliu cu caracter vine din lumea Politehnicii: **codul comunității** scris îngust și bold într-un chenar mic, ca eticheta de pe ușa unui laborator. Refuzăm șablonul de clonă Reddit: carduri plutitoare cu umbre, hero cu gradient, etichete scrise cu majuscule deasupra titlurilor, text de marketing.

Elementul vizual „îndrăzneț” al conceptului, **foile de avizier** (anunțuri fixate ca foi albe cu bandă albastră și colțuri aproape drepte), și **cartușul** de material inspirat din Desen tehnic sunt **planificate**: apar când backend-ul are anunțuri și materiale. Până atunci nu se desenează nimic din ele.

**Key Characteristics:**
- Un singur accent, albastrul UPB `primary`; facultățile și comunitățile nu au culori proprii.
- Structura vine din chenare de 1 px și ton (perete gri, foaie albă), nu din umbre.
- Un singur font, Archivo variabil; lățimea îngustă e rezervată codurilor (wordmark, chip de comunitate).
- Razele urmează ierarhia: etichetă 4, control 6, panou 10.
- Mișcarea răspunde la acțiuni și arată continuitatea: scorul care se rulează în direcția votului, tema care se estompează, formularul care apare pe loc. Nicio buclă decorativă.
- Două teme egale, cu același contrast AA.

### Principii

1. **Conținutul e pe primul plan.** Interfața e un cadru neutru; culoarea apare doar unde înseamnă ceva (acțiune principală, link, vot activ, stare).
2. **Un singur accent.** Albastrul UPB e singura culoare de brand. Comunitățile nu primesc culori proprii.
3. **Structura transmite informație.** Chenarele și liniile apar doar unde separă lucruri cu adevărat diferite, nu ca decor.
4. **Același lucru arată mereu la fel.** Un tip de postare, un buton sau un mesaj de eroare au o singură formă în toată aplicația.
5. **Accesibil din start:** contrast AA în ambele teme, focus vizibil, ținte de 44 px pe mobil, fără informație transmisă doar prin culoare.

## Colors

Un perete gri rece, foi albe și un singur albastru oțel Politehnica; pe întuneric, un bleumarin adânc și un albastru deschis.

Fiecare token există în două valori: cheia simplă (ex. `primary`) e tema luminoasă, cheia cu sufixul `-dark` e aceeași variabilă CSS sub clasa `.dark`. În cod sunt variabile pe `:root` / `.dark` în `src/index.css`, cu nume fără sufix (`--primary`, `--surface`...).

### Primary
- **Albastru UPB** (`primary`; `primary-dark` pe întuneric): acțiunea principală plină, linkurile text, săgeata și scorul votului pozitiv, tabul/segmentul activ, focus ring-ul, caret-ul din câmpuri, blocul „UPB” din wordmark și favicon. Valoarea luminoasă e măsurată pe upb.ro (înlocuiește vechiul `#0B3D91`, care era o aproximare).
- **Albastru apăsat** (`primary-hover`): hover pe butonul plin.
- **Text pe albastru** (`primary-foreground`): alb pe luminos, bleumarinul fundalului pe întuneric.
- **Albastru pal** (`primary-soft`): fundalul selecției, al linkului de navigare activ, al segmentului activ, hover pe vot, avatarul cu inițiale, halo-ul de 3 px al câmpului în focus.

### Neutral
- **Peretele** (`background`): fundalul paginii, pe care stau foile.
- **Foaia** (`surface`): panouri, bara de sus, bara de jos, meniuri, câmpuri, chip-uri.
- **Foaia umbrită** (`surface-muted`): hover pe rânduri și butoane fantomă, câmpul de căutare în repaus, fundal pentru imagini și skeleton.
- **Cerneala** (`foreground`): text principal, autorul, votul negativ activ.
- **Creionul** (`muted-foreground`): dată, contoare, extrase, ajutor la formulare, iconuri în repaus.
- **Linia** (`border`): separatorii de rânduri și chenarele panourilor.
- **Linia apăsată** (`border-strong`): chenarul butonului secundar și al chip-ului de cod, firul comentariilor.
- **Linia de câmp** (`border-input`): chenarul câmpurilor de formular (≥ 3 : 1 pe `surface`, cerut pentru controale).

### Stări (semantice)
- **Roșu de eroare** (`danger`, `danger-soft`): alerte de eroare, butonul de ștergere. Doar stări, niciodată decor.
- **Verde de confirmare** (`success`, `success-soft`): alerte de succes.
- `warning` din planul inițial **nu a fost livrat**; se adaugă când apare primul ecran care îl cere (mod demo, cont suspendat), cu contrastul verificat.

### Contraste verificate (WCAG 2.2, calculate pe valorile livrate)

| Combinație | Luminos | Întunecat | Nivel |
|---|---|---|---|
| `primary` pe `surface` | 7,87 : 1 | 8,14 : 1 | AAA |
| `primary` pe `background` | 7,27 : 1 | 8,96 : 1 | AAA |
| `primary` pe `primary-soft` (activ) | 6,66 : 1 | 6,79 : 1 | AA |
| `primary-foreground` pe `primary` | 7,87 : 1 | 8,96 : 1 | AAA |
| `primary-foreground` pe `primary-hover` | 10,05 : 1 | — | AAA |
| `foreground` pe `background` | 14,81 : 1 | 15,56 : 1 | AAA |
| `muted-foreground` pe `background` | 5,73 : 1 | 7,64 : 1 | AA / AAA |
| `muted-foreground` pe `surface` | 6,20 : 1 | 6,94 : 1 | AA |
| `muted-foreground` pe `surface-muted` | 5,47 : 1 | 6,24 : 1 | AA |
| `border-input` pe `surface` (control) | 3,12 : 1 | 3,22 : 1 | AA non-text |
| `danger` pe `surface` | 6,57 : 1 | 6,93 : 1 | AA |
| `danger` pe `danger-soft` | 5,75 : 1 | — | AA |
| `success` pe `surface` | 5,32 : 1 | 8,87 : 1 | AA |

### Named Rules
**The One Blue Rule.** Albastrul UPB e singura culoare cu sens de brand. Nicio comunitate, facultate sau secțiune nu primește culoare proprie; diferența vine din cod, nume și conținut.

**The Filled-Once Rule.** Butonul plin `primary` apare o dată în bara de sus („New post”, sau „Create account” pentru vizitatori) și cel mult o dată pe fiecare formular (trimiterea lui). Orice altă acțiune e secundară (chenar), fantomă sau link text.

**The Calm Downvote Rule.** Votul pozitiv activ colorează săgeata (umplută) și scorul în `primary`. Votul negativ activ folosește `foreground`, săgeata umplută și scorul la greutatea 800, niciodată roșu, ca să nu pară o eroare.

## Typography

**Display Font:** Archivo (cu `ui-sans-serif, system-ui, sans-serif`)
**Body Font:** Archivo
**Label/Mono Font:** Archivo îngust (axa `wdth` 76–78) pentru coduri

**Character:** O grotescă cu rădăcini tehnice, folosită într-un singur fișier variabil (`wght` 100–900, `wdth` 62–125), găzduit local în `public/fonts/` (`archivo-latin.woff2` preîncărcat, `archivo-latin-ext.woff2` pentru ă â î ș ț), ca niciun vizitator să nu trimită date la Google. Lățimea normală e pentru citit; lățimea îngustă și greutatea mare sunt pentru coduri, ca etichetele de pe ușile laboratoarelor.

### Hierarchy
- **Headline** (650, 28/34 px, `wdth` 92, −0,012em): titlul paginii (h1): „Feed”, numele comunității, titlul postării pe pagina ei.
- **Title** (600, 23/30 px, `wdth` 95, −0,008em): secțiuni (h2), ex. „Comments”.
- **Title row** (600, 19/26 px): titlul postării în feed (h3 vizual).
- **Section** (650, 15/20 px): titlurile panourilor din coloana laterală („Communities”).
- **Body** (400, 16/25 px): textul postărilor și comentariilor, max. 68ch; extrasele din feed se taie la 3 rânduri.
- **Control** (600, 15 px): butoane; linkurile de navigare la 550.
- **Label** (400–600, 14/20 px): autor, dată, contoare, etichete și ajutor la formulare, scorul votului (650).
- **Caption** (400, 13/19 px): disclaimerul.
- **Nav tab** (550, 12/16 px): etichetele barei de jos pe mobil.
- **Code** (700, 13/16 px, `wdth` 78, +0,01em): chip-ul de comunitate. Varianta mare e **plăcuța** de pe pagina comunității: 800, 40/44 px, `wdth` 76 (34/38 px pe mobil).
- **Wordmark** (650, 19 px) cu blocul „UPB” (800, 15 px, `wdth` 76) pe `primary`.

### Named Rules
**The Narrow-Is-a-Code Rule.** Lățimea îngustă (`wdth` sub 80) apare doar pe coduri: wordmark-ul și chip-urile de comunitate (inițialele din avatar la 85). Textul de citit rămâne la lățime normală.

**The Sentence-Case Rule.** Titlurile și butoanele sunt în sentence case. Nimic scris integral cu majuscule în afară de acronimele care sunt oricum majuscule (`UPB`, `ACS`), și nicio etichetă mică deasupra titlurilor.

**The Steady-Numbers Rule.** Scorurile și contoarele folosesc `tabular-nums`, ca să nu „sară” când se schimbă.

## Layout

**Grila:** spațiere pe pași de 4 px; valorile folosite sunt 4 · 8 · 12 · 16 · 20 · 24 · 32 · 48. Containerul (`shell`) are max. 1080 px și margini laterale de 20 px; pagina are 28 px sus și 40 px jos.

### Breakpoint-uri (livrate)

| Lățime | Layout |
|---|---|
| < 768 px (mobil) | O coloană centrată de max. 680 px; bara de sus păstrează wordmark, căutare, comutatorul de temă; navigarea trece într-o **bară fixă jos** (Feed, Communities, New post / Log in, Profile / Create account), cu ținte de 56 px și loc pentru `safe-area-inset-bottom`. Butoanele de vot cresc la 44 × 44 px. |
| 768–1023 px | Bara de sus completă (wordmark, căutare max. 380 px, Feed, Communities, temă, „New post”, avatar cu meniu); o singură coloană centrată de 680 px, coloana laterală coboară sub feed. |
| ≥ 1024 px | Coloana de feed de 680 px + coloana laterală de 328 px (comunități), cu 32 px între ele, adică exact cei 1040 px din container. Coloana laterală e sticky la 88 px (bara de sus + spațiul paginii), ca lista să rămână în vizor cât derulezi feed-ul, dar numai când fereastra are min. 760 px înălțime; pe laptopuri mici ar ascunde linkurile de jos. Disclaimer-ul stă în subsolul fiecărei pagini, nu în coloana laterală. |

Bara de sus e **sticky**, înaltă de 60 px, pe `surface` cu o linie de 1 px dedesubt. În afară de feed, toate paginile (o comunitate, lista de comunități, postarea, postare nouă, comunitate nouă, profil, 404) folosesc o singură coloană centrată de max. 720 px; autentificarea și înregistrarea, una de 400 px.

**Neadoptat din planul inițial:** navigarea laterală de 240 px pe desktop și navigarea doar cu iconuri de 72 px pe tabletă. Nu există încă destule secțiuni (Materiale, Moderare) care să le justifice; se reevaluează când apar.

### Named Rules
**The Reading-Column Rule.** Feed-ul nu se întinde pe toată lățimea; rămâne o coloană de citit de 680 px, iar textul lung are max. 68ch.

**The Left-Aligned Rule.** Totul e aliniat la stânga: titluri, text, metadate. Centrarea apare doar în stările goale (și pe landing, când va exista).

**The Separate-Sheets Rule.** Fiecare postare din feed e o foaie `surface` separată (chenar de 1 px `border`, raza 10 px), la 12 px de următoarea (`.post-stack`). Foile rămân plate: fără umbră, fără bandă colorată pe o margine. Schimbat la cererea utilizatorului (decembrie 2026); înainte, rândurile stăteau lipite într-un singur panou.

## Elevation & Depth

Sistemul e plat: adâncimea vine din ton (peretele `background` sub foaia `surface`) și din chenare de 1 px. Rândurile, panourile și bara de sus nu au umbră. O singură umbră există, pentru straturile care plutesc peste conținut.

### Shadow Vocabulary
- **Strat** (`--shadow-layer`, luminos: `0 10px 28px -10px rgb(13 20 29 / 0.28), 0 1px 0 var(--border)`; întunecat: `0 12px 32px -10px rgb(0 0 0 / 0.6), 0 0 0 1px var(--border)`): meniul contului, dropdown-ul notificărilor și dialogul de raportare.
- **Halo de focus** (`0 0 0 3px var(--primary-soft)`): câmpurile de formular și căutarea în focus, împreună cu chenarul `primary`.

### Named Rules
**The Flat-Sheet Rule.** Foile stau lipite de perete. Umbra e rezervată straturilor care acoperă temporar conținutul; un rând sau un panou nu primește niciodată umbră.

## Shapes

Colțurile urmează ierarhia obiectelor, nu o valoare unică:

| Element | Rază |
|---|---|
| Chip de cod, blocul „UPB”, segmentul din controlul segmentat, skeleton, butonul de fișier | `chip` |
| Butoane, câmpuri, linkuri de navigare, butoane de vot, imaginea din postare, alerte | `control` |
| Panouri (feed, coloana laterală, formulare), meniul contului | `panel` |
| Avatar | `full` (rotund) |
| Foaie de avizier, cartuș de material (**planificat**) | 2 px, hârtie și desen tehnic |

Chenarele sunt mereu de 1 px. Firul comentariilor e o linie verticală de 1 px (`border-strong`); fiecare nivel intră cu 24 px pe desktop și cu 10 px pe telefon, ca nivelul 15 să mai aibă loc de text.

**Iconuri:** [Lucide](https://lucide.dev), linie de **1,75 px** peste tot. Mărimi livrate: 16 px în metadate și rânduri, 17 px în căutare, 18 px în butoane, meniuri și alerte, 20 px pentru vot și comutatorul de temă, 22 px în bara de jos, 32 px în stările goale. Iconurile au mereu text alături sau `aria-label`.

| Concept | Icon | Stare |
|---|---|---|
| Vot | `arrow-big-up` / `arrow-big-down` (umplut când e activ) | livrat |
| Comentarii | `message-circle` | livrat |
| Feed / Comunități | `house` / `users` | livrat |
| Postare nouă | `plus` | livrat |
| Profil, intrare, ieșire, cont nou | `user`, `log-in`, `log-out`, `user-plus` | livrat |
| Căutare / fără rezultate | `search` / `search-x` | livrat |
| Temă | `moon` / `sun` | livrat |
| Eroare / succes / se procesează | `circle-alert` / `circle-check` / `loader-circle` | livrat |
| Feed gol | `messages-square` | livrat |
| Anunț, fixat | `megaphone`, `pin` | planificat |
| Material | `file-text` pentru orice fișier, `download`, `paperclip` pe card, `book-open` pentru bibliotecă; `file-archive` pentru ZIP rămâne planificat | livrat (Faza 3, blocul 3) |
| Raportează; ascunde, restaurează, scoate | `flag`; `eye-off`, `eye`, `ban` | livrat (Faza 4, blocul 2) |

## Components

Toate componentele sunt clase scrise de mână în `src/index.css` (`@layer components`), plus utilitare Tailwind pentru aranjare. Nu există bibliotecă de componente.

### Buttons
- **Shape:** colțuri de control (6 px), înălțime 40 px (32 px la varianta mică), padding 0 16 px, text 15 px / 600, icon de 18 px la 7 px distanță.
- **Primary:** plin `primary` cu text `primary-foreground`; hover `primary-hover`. Vezi *The Filled-Once Rule*.
- **Secondary:** `surface` cu chenar `border-strong`; hover chenar `border-input` și fundal `surface-muted`.
- **Ghost:** transparent, text `muted-foreground`; hover `surface-muted` și `foreground`. Folosit pentru „Log in”, „Reply”, „Edit”, „Cancel”.
- **Danger:** `surface` cu chenar și text `danger`; hover `danger-soft`.
- **Disabled:** opacitate 0,55, cursor interzis.
- **Icon button:** 38 × 38 px, transparent, hover `surface-muted`.
- **Focus:** contur de 2 px `ring` (= `primary`) la 2 px distanță, doar la `:focus-visible`, pe orice element.

### Chips
- **Codul comunității (`CommunityCode`):** `surface`, chenar de 1 px `border-strong`, raza de etichetă, text îngust și bold (vezi tokenul `code`). Ca link, hover face chenarul și textul `primary`. Varianta mare e **plăcuța de pe ușă** (`.code-chip-lg`, tokenul `code-plaque`): pe pagina comunității stă deasupra numelui, cu numărul de postări pe aceeași linie de bază; un cod lung trece pe rândul următor în loc să fie tăiat. Același chenar de 1 px și aceeași rază ca chip-ul mic: e același obiect, doar mai mare. Textul prea lung se taie cu „…”.
- **Planificat:** chip de facultate (`[ACS]`, `[ETTI]`) lângă autor, în același stil, când profilurile au facultate.

### Cards / Containers
- **Panel:** `surface`, chenar de 1 px `border`, colțuri de panou, padding 20 px; listele din interior se separă cu linii de 1 px.
- **Shadow Strategy:** fără umbră (vezi *Elevation & Depth*).
- **Intro pentru vizitatori:** un singur rând într-un panou, deasupra feed-ului, în `foreground` (nu `muted`: e prima propoziție pe care o citește un vizitator), cu linkul „Create an account”.
- **Coloana laterală „Communities” (`.directory`):** citită ca panoul de orientare de la intrarea într-o clădire: codurile într-o coloană (cât cel mai lat cod, max. 96 px), numele aliniate după ele (max. 2 rânduri, apoi „…”), numărul de postări la dreapta; totul aliniat pe prima linie de bază. Grila e `subgrid`, deci coloanele sunt comune tuturor rândurilor.

### Inputs / Fields
- **Style:** `surface`, chenar de 1 px `border-input`, colțuri de control, min. 40 px, text 16/22 (16 px ca iOS să nu facă zoom). Textarea min. 132 px, redimensionabil vertical. Select fără aspect nativ, cu chevron desenat.
- **Focus:** chenar `primary` + halo de 3 px `primary-soft`; caret `primary`.
- **Etichetă și ajutor:** 14/20, eticheta la 600, ajutorul `muted-foreground`; 18 px între câmpuri, 24 px până la acțiuni.
- **Căutarea din bara de sus:** `surface-muted` fără chenar în repaus, 38 px, icon la stânga; în focus devine `surface` cu chenar `primary` și halo.
- **Erori:** `Alert` cu chenar `danger`, fundal `danger-soft`, icon `circle-alert` + text (nu doar culoare); succes la fel cu `success`. O notă (tonul `info`: chenar `primary`, fundal `primary-soft`, `role="status"`) spune pe o postare ascunsă cine o mai vede.

### Navigation
- **Bara de sus:** sticky, 60 px, `surface` + linie de 1 px. Wordmark (blocul „UPB” + „Unify”), căutare, „Feed” și „Communities” (15 px / 550, `muted-foreground`; hover `surface-muted`; pagina curentă `primary` pe `primary-soft`), comutatorul de temă, butonul plin, avatarul cu meniu (Profil, Log out; Escape închide și întoarce focusul).
- **Bara de jos (< 768 px):** fixă, 4 coloane egale, icon 22 px + etichetă 12 px, ținte de 56 px; pagina curentă e `primary`. Ascunsă de la 768 px în sus.
- **Link „Skip to content”:** primul element focusabil, apare doar la focus.
- **Controalele feed-ului:** sub titlul „Feed”, pe un rând care se rupe pe mobil. În stânga, tab-urile ca butoane radio `.segmented` (My faculty / Following / All), doar pentru cei logați; în dreapta, două `select` `.input` cu lățime automată: sortarea (New / Hot / Top this week) și tipul (All types / Announcements / Materials / Discussions). Alegerea rămâne în `localStorage`. Cât se încarcă „Load more posts”, controalele sunt inactive, ca pagina să nu ajungă în feed-ul ales între timp.

### Feed row (`PostRow`)
- Grilă cu votul vertical (44 px) în stânga; în dreapta metadatele (cod de comunitate, autor, timp relativ), titlul, extrasul de 3 rânduri, imaginea opțională (max. 520 px înălțime, `object-fit: contain` pe `surface-muted`), apoi contorul de comentarii.
- Tot rândul deschide postarea (link întins peste rând); votul și linkurile din metadate stau deasupra lui. Hover: fundal amestecat 45 % `surface-muted`. Focus: contur de 2 px în interiorul rândului.

### Vote control (`VoteControl`)
- Săgeți de 32 × 32 px (44 × 44 pe mobil), scorul la mijloc, 14/18, 650, `tabular-nums`. `aria-pressed` pe butoane; scorul e `aria-live="polite"`.
- Trei așezări: coloană (feed), rând cu chenar de 1 px (pagina postării), inline (comentarii).
- Vizitatorii văd săgețile ca linkuri spre „Log in” cu eticheta „Log in to upvote”, ca să știe de ce nu pot vota.

### Comment thread
- Liste imbricate (`ul`), fiecare nivel cu linie verticală de 1 px: 24 px pe nivel pe desktop (7 px margine + 16 px padding + linia), 10 px sub 768 px. Răspunsurile merg până la nivelul 15 (`CommentService.MAX_COMMENT_LEVEL`); acolo Reply dispare. Acțiunile (vot inline, Reply, Edit, Delete) sunt butoane mici fantomă; răspunsul și editarea se deschid pe loc, cu un buton mic plin. Un comentariu șters arată „[deleted]”, fără vot și Reply, și își păstrează răspunsurile.
- **Planificat:** restrângerea unui fir la click pe linie (160 ms) și „Continue thread” pentru firele adânci.

### Avatar, meniu, stări
- **Avatar:** cerc de 32 px, `primary-soft` cu inițiale `primary` (700, `wdth` 85) sau poza.
- **Meniu:** `surface`, colțuri de panou, padding 6 px, min. 200 px, umbra de strat; itemi de 38 px cu icon `muted-foreground`.
- **Clopoțelul:** `icon-btn` cu `bell` de 20 px, în bara de sus pe orice lățime (înaintea lui „New post”). Numărul de necitite e o pastilă `danger` de 18 px, cu `9+` peste nouă și un inel de 2 px în culoarea barei. Dropdown-ul e un `.menu` de 360 px (cel mult lățimea ecranului minus 24 px) cu ultimele 10. O notificare necitită are un punct `primary` de 8 px și textul la 600; citită, punctul dispare. Închiderea e aceeași ca la meniul contului (`useDismiss`).
- **Empty state:** icon de 32 px, o propoziție (max. 40ch), o acțiune secundară; centrat.
- **Skeleton:** aceeași formă ca rândul final, `surface-muted`, puls de opacitate de 1,4 s (oprit de `prefers-reduced-motion`).

### Mișcare
- **O singură curbă:** `cubic-bezier(0.16, 1, 0.3, 1)` pentru tot ce se deplasează; hover-ul doar schimbă culori (120 ms, `ease-out`). Totul durează între 60 și 260 ms, cu o singură excepție (comentariul nou).
- **Rularea scorului (semnătura):** când scorul se schimbă, numărul nou intră în 160 ms într-o fereastră `overflow: hidden`: de jos la upvote, de sus la downvote, din opacitate 0,2. Rulează doar când scorul chiar se schimbă.
- **Apăsare:** săgeata de vot se strânge la `scale(0.84)`, butoanele coboară 1 px, ambele în 60 ms.
- **Continuitate (View Transitions, 260 ms):** schimbarea temei se estompează. Sărită dacă browserul nu le are.
- **Sosirea feed-ului:** fiecare foaie apare o singură dată (la încărcare sau prin „Load more”): 6 px + opacitate, 220 ms, decalaj de 30 ms doar pentru foile 2–5. O reordonare nu o mai rulează (clasa `is-entering` cade la `animationend`). Fără animații de intrare pe secțiuni sau la scroll.
- **Tema:** culorile se schimbă cu tranzițiile oprite pe un singur cadru (`theme-switching`), ca foile să nu rămână în urma estompării.
- **Apariție pe loc:** formularele de reply și edit și alertele apar cu opacitate + 4 px, în 160 ms; meniul contului la fel, în 140 ms.
- **Comentariul nou:** după trimitere, comentariul derulează în vizor, iar un fundal `primary-soft` stă primele 35 % din timp și se stinge în 1600 ms.
- **Mișcare redusă:** fără deplasare și fără scale; intrările devin simple estompări de opacitate; scorul se schimbă instant (o estompare pe un număr înlocuit arată ca o clipire); skeleton-ul și spinner-ele se opresc; View Transitions sunt sărite; derularea la comentariul nou e instantă.
- **Planificat:** restrângerea firelor (160 ms), toast-urile, iar pe landing foile de avizier care se așază una câte una (max. 600 ms în total).

### Planificate (nu există încă în cod)

| Componentă | Descriere |
|---|---|
| **NoticeSheet** (foaie de avizier) | `surface` cu raza de 2 px, bandă `primary` de 3 px sus, data în dreapta sus („22 nov.”), titlu de rând, primele 2 rânduri, autorul cu rolul, umbră de hârtie ușor ridicată. Pe desktop 3 pe rând; pe mobil derulare orizontală cu snap. Pe întuneric rămâne pe `surface`, mai deschisă decât peretele. |
| **MaterialCartus** | Lista de fișiere (icon, nume, mărime, „Descarcă”) + grid cu chenar de 1 px: Materie · An · Semestru · Tip, cu autorul și data pe ultimul rând. Construit (Faza 3, blocul 2): doar gridul (`.material-grid` pe pagina postării). Blocul 3: lista de fișiere `.file-list` sub grid (`file-text`, nume care se rupe pe rânduri, mărime, „Download”), autorul și data rămân în meta; pe card, „N files” cu `paperclip` lângă comentarii. |
| **ImageGrid** | 2 imagini: două coloane; 3: una mare + două mici; 4+: 2×2 cu „+N”. |
| **Composer cu tipuri** | Tabs Discuție / Material / Anunț (Anunț doar pentru moderatori), zonă de upload cu progres, „Previzualizare” / „Publică”. Construit (Faza 3, blocul 2): tipurile ca butoane radio într-un rând segmentat (`.segmented`, folosit și de tab-urile feed-ului) și câmpurile materialului; previzualizarea nu încă. Blocul 3: câmpul „Files” la Material (max. 5), fiecare fișier urcă imediat, cu „Uploading…” în loc de procent, eroarea pe rândul lui și „Remove”; Publish așteaptă uploadurile. |
| **Banner** | Mesaj pe toată lățimea: `info`, `warning`, `danger`. |
| **RoleBadge** | `Moderator` (icon `shield` + text pe `primary-soft`), `Admin`. |
| **Toast** | Jos-stânga pe desktop, sus pe mobil; 4 s; erorile rămân până sunt închise. |

## Do's and Don'ts

### Do:
- **Do** folosește tokenii din frontmatter prin variabilele CSS (`var(--primary)`) sau culorile Tailwind mapate pe ele (`bg-surface`, `text-muted`, `border-line`), ca orice element nou să urmeze automat ambele teme.
- **Do** dă fiecărei postări din feed foaia ei `surface` (chenar de 1 px `border`, raza 10 px), la 12 px de următoarea, fără umbră.
- **Do** pune codul comunității în chip-ul îngust (`wdth` 78, 700, raza 4 px) oriunde apare o comunitate.
- **Do** păstrează un singur buton plin în bara de sus și cel mult unul pe formular.
- **Do** desenează iconurile Lucide la linie de 1,75 px, cu text alături sau `aria-label`.
- **Do** verifică contrastul AA în ambele teme înainte de a adăuga o culoare.
- **Do** dă votului și butoanelor din bara de jos ținte de 44 px pe mobil.

### Don't:
- **Don't** da culori proprii facultăților sau comunităților.
- **Don't** pune umbre pe rânduri, panouri sau carduri; umbra e doar pentru straturi (meniuri, dialoguri).
- **Don't** colora votul negativ cu roșu.
- **Don't** scrie etichete cu majuscule deasupra titlurilor sau titluri integral cu majuscule.
- **Don't** folosi lățimea îngustă a fontului pentru text de citit.
- **Don't** adăuga animații de intrare pe secțiuni sau la scroll; singura intrare e sosirea foilor din feed, o dată la încărcare.
- **Don't** folosi logo-ul sau stema oficială UPB; wordmark-ul propriu „UPB Unify” și disclaimerul rămân.
- **Don't** desena foi de avizier, chip-uri de facultate sau secțiuni de navigare pentru funcții pe care backend-ul nu le are încă.

## Temă întunecată

- **Comutator cu două stări** (`ThemeToggle`, icon `moon` / `sun` în bara de sus). Prima vizită urmează setarea sistemului (`prefers-color-scheme`); alegerea se salvează în `localStorage` sub cheia `theme` (`"dark"` / `"light"`). În modul privat tema se schimbă, doar nu se ține minte. Opțiunea „Sistem” separată din planul inițial și salvarea în profil **nu au fost adoptate**.
- **Fără pâlpâire:** un script inline în `index.html` pune clasa `.dark` pe `<html>` înainte de prima randare.
- **`theme-color`:** `#FFFFFF` pe luminos, `#141E2A` (`surface-dark`) pe întuneric, actualizat atât de scriptul inițial, cât și de comutator.
- `color-scheme` e setat pe fiecare temă, ca barele de derulare și controalele native să se potrivească.
- Pe întuneric, `primary` devine albastrul deschis, iar butonul plin are text bleumarin pe el. Umbra de strat devine mai adâncă și primește un chenar de 1 px.
- Imaginile din postări **nu** se întunecă și nu se filtrează.

## Ecrane

**Livrate:** Feed (`/`, cu căutare, tab-uri, sortare și filtru de tip), Comunitate, Lista de comunități, Postare (detaliu cu comentarii; `#comment-<id>` aduce comentariul în ecran), Postare nouă, Comunitate nouă, Log in, Create account, Profil, Notificări (`/notifications`), 404. Toate folosesc structura din *Layout*.

**Planificate** (schițele de mai jos rămân direcția; se implementează cu tokenii și componentele de mai sus):

### Landing (planificat)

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

Foile de pe landing sunt ușor rotite (±1°) și suprapuse, ca pe un avizier real. **Este singurul loc** unde apare rotația; în aplicație foile stau drept, aliniate în grid. Landing-ul are și singura scară `display` (40/44, 700, `wdth` 88), care se adaugă în frontmatter când se livrează.

### Biblioteca de materiale

```
┌──────────────────────────────────────────────────────────┐
│ Materiale ACS                                            │
│ An [2 ▾]  Semestru [1 ▾]  Materie [Toate ▾]  Tip [Toate ▾]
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

Construit în Faza 3, blocul 3 (`/materials/:slug`), mai simplu decât schița: filtrele (Materie, apoi An · Semestru · Tip pe un rând) într-un `panel`, cu „Clear filters” când e setat vreunul, iar sub ele cardurile obișnuite ale postărilor, cele mai noi primele, fără grupare pe materii. Se ajunge din butonul „Materials” al comunităților unei facultăți și din linkul „Materials” din bara de sus, pentru cine are facultate. Gruparea pe materii se reevaluează când o facultate are destule materiale.

### Verificare + Inbox demo

Livrat în Faza 2 (`/verify`), cu trei diferențe față de schiță: codul e un singur câmp cu cifre mari și spațiere largă (lipirea și `one-time-code` merg direct), butonul din Inbox e „Use this code” (completează câmpul, fără clipboard), iar textele sunt în engleză, ca restul interfeței. Banner-ul de mod demo e un `panel` simplu, fără culoarea `warning`.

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

### Panou de moderare

Făcut în blocul 3 al Fazei 4, cu textele în engleză (Reports / Log, Keep / Hide / Remove). Tab-urile Sub-comunități și Fixate și filtrul Deschise au fost tăiate (userflow §8.2).

```
┌──────────────────────────────────────────────────────────┐
│ Moderare                                     Facultate ▾ │
│ Rapoarte   Jurnal                                        │
├──────────────────────────────────────────────────────────┤
│ ┌──────────────────────────────────────────────────────┐ │
│ │ Postare în ACS › An 2           acum 40 min          │ │
│ │ „Vând teme rezolvate, scrieți-mi în privat”           │ │
│ │ 3× Spam   1× Nu e locul potrivit                     │ │
│ │ Motiv [                         ]                    │ │
│ │ Păstrează     Ascunde     [ Șterge ]                 │ │
│ └──────────────────────────────────────────────────────┘ │
└──────────────────────────────────────────────────────────┘
```

Când apar foile de avizier, feed-ul primește deasupra o secțiune „Avizier” cu foile, iar compunerea primește tipurile Discuție / Material / Anunț (vezi *Planificate* în Components).

### Panou de admin

Făcut în blocul 4 al Fazei 4, cu trei tab-uri `.segmented` ca la `/mod`: Moderators, Users și Audit. Un cont suspendat are în listă badge-ul `.post-badge-danger` („Suspended until …”), iar el însuși vede pe fiecare pagină un `Alert` sub antet, care îi spune până când. Butoanele de participare îi arată motivul (`participationLock`), ca la o comunitate a altei facultăți.

```
┌──────────────────────────────────────────────────────────┐
│ Admin                                                    │
│ Moderators   Users   Audit                               │
├──────────────────────────────────────────────────────────┤
│ [ Username or email                    ] [ Search ]      │
│ ┌──────────────────────────────────────────────────────┐ │
│ │ Ana Popescu  ana_p                       Suspend     │ │
│ │ ana.popescu@stud.acs.upb.ro                          │ │
│ │ ACS · Moderator of ACS · joined 3d ago               │ │
│ ├──────────────────────────────────────────────────────┤ │
│ │ How long  [ 7 days ▾ ]                               │ │
│ │ Reason    [                                      ]   │ │
│ │                          Cancel   [ Suspend ]        │ │
│ └──────────────────────────────────────────────────────┘ │
└──────────────────────────────────────────────────────────┘
```

Audit-ul folosește aceeași listă ca jurnalul `/mod` (`ModerationLog`), cu un formular de filtre deasupra: cine, acțiunea, facultatea și intervalul.

## Ton și text

Interfața e **în engleză** până la i18n; regulile de mai jos se aplică textului englez acum și celui românesc după.

- **Direct, ca între colegi** („tu”, nu „dumneavoastră”): „Nobody has posted yet. Start the first discussion.”
- **Butoanele spun exact ce se întâmplă**, iar numele acțiunii rămâne același pe tot fluxul.
- **Lucrurile se numesc cum le știu studenții:** avizier, materie, an, semestru, restanță, sub-comunitate. Nu „entitate”, „resursă” sau „canal”.
- **Erorile spun ce s-a întâmplat și ce poți face**, fără scuze și fără vagi.
- **Stările goale invită la acțiune** (o propoziție + un buton secundar).

## Interfață bilingvă (RO / EN) (planificat)

- Comutatorul de limbă va fi în Setări și în footer-ul de pe landing. Limba implicită vine din browser, apoi din profil.
- Textele în română sunt cu ~20–30 % mai lungi decât în engleză, deci **niciun buton sau tab nu are lățime fixă** (regulă deja respectată de butoanele livrate).
- **Pluralul** prin i18next cu `Intl.PluralRules`. Româna are trei forme: `1 comentariu` · `2 comentarii` · `20 de comentarii`.
- **Datele:** `Intl.RelativeTimeFormat` („acum 2 ore” / „2 hours ago”); data absolută în tooltip (deja livrat prin `title` pe `<time>`).
- **Numerele:** `Intl.NumberFormat` („4.213” în RO, „4,213” în EN).
- Conținutul scris de utilizatori **nu** se traduce; doar interfața.
- `<html lang>` trece din `en` în limba aleasă.

## Accesibilitate

| Cerință | Implementare livrată |
|---|---|
| Contrast AA | Tabelul din *Colors*, calculat pe valorile livrate, ambele teme |
| Focus vizibil | Contur de 2 px `primary` la 2 px distanță, doar la `:focus-visible`; rândul de feed își arată conturul în interior |
| Ținte | 32 px pe desktop (vot), 44 × 44 px pentru vot pe mobil, 56 px în bara de jos |
| Tastatură | Link „Skip to content”; meniul contului se deschide cu focus pe primul item și se închide cu Escape |
| Cititoare de ecran | `aria-pressed` pe vot și pe controlul segmentat; scorul `aria-live="polite"`; comentariile ca liste imbricate; `aria-current="page"` în navigare |
| Culoarea nu e singurul semnal | Votul activ = culoare + săgeată umplută (+ greutate la negativ); erorile = icon + text + chenar |
| Mișcare redusă | `prefers-reduced-motion: reduce`: fără deplasare, intrările devin estompări, scorul se schimbă instant, buclele se opresc, View Transitions sărite |
| Imagini | Alt implicit = titlul postării; câmp de descriere la upload **planificat** |
| Ținte de atingere | Minim 24 × 24 px pentru tot ce stă peste linkul întins al unei postări (chip, „N comments”, „Back to …”); votul are 44 px pe mobil |
| Focus | Inel global de 2 px `primary` pe `:focus-visible`, inclusiv în meniul contului; niciun `outline: none` fără înlocuitor vizibil de min. 3:1 |

## Implementare

**Livrat:** Tailwind CSS **3.4** cu `darkMode: "class"`. Tokenii sunt variabile CSS pe `:root` și `.dark` în `src/index.css`; `tailwind.config.js` mapează culorile Tailwind pe ele (`bg`, `surface`, `surface-muted`, `fg`, `muted`, `line`, `primary`, `primary-soft`, `danger`, `success`), așa că orice utilitar urmează tema. Componentele sunt **clase scrise de mână** în `@layer components` (`.btn`, `.panel`, `.post-row`, `.code-chip`, `.vote`, `.input`, `.menu`...), iar paginile le combină cu utilitare de aranjare. Fontul e declarat cu `@font-face` local (`font-stretch: 62% 125%`); lățimea se setează cu `font-stretch` în procente.

**Neadoptat:** planul inițial cu Tailwind v4 (`@import "tailwindcss"`, `@theme inline`, `@custom-variant dark`) și **shadcn/ui** (Radix) pentru Dialog, DropdownMenu, Tabs, Tooltip, Popover. Singurul meniu existent, cel al contului, e scris de mână ca buton cu panou („disclosure”, `aria-expanded`, fără `role="menu"`): Tab trece prin linkuri, iar Escape, un clic în afară sau focusul care iese îl închid. Dacă apar dialoguri sau tooltip-uri, se reevaluează o bibliotecă headless, stilizată cu aceiași tokeni. ✅ Primul dialog (raportarea, Faza 4) e `<dialog>` nativ cu `showModal()`: focusul, Escape și fundalul vin din browser, deci nu a fost nevoie de o bibliotecă.

## Ce am evitat intenționat

| Varianta „implicită” | Ce facem în loc | De ce |
|---|---|---|
| Feed din carduri identice cu umbre | Foi plate separate, cu chenar de 1 px și fără umbră | Separarea vine din spațiu și chenar, nu din adâncime |
| O singură rază de colț peste tot | Raze pe ierarhie: etichetă 4, control 6, panou 10 (hârtie 2, planificat) | Forma spune ce fel de obiect e |
| Inter, fontul implicit pentru orice aplicație | Archivo cu lățime variabilă | Caracter tehnic potrivit pentru Politehnică, tot sobru |
| Etichete cu majuscule deasupra secțiunilor | Titluri în sentence case | Mai calm, mai ușor de citit |
| Animații de intrare pe fiecare secțiune | Mișcare doar ca răspuns la acțiuni | Interfața rămâne liniștită |
| Culoare per facultate | Cod în chip neutru | Cerința „instituțional uniform” |
| Logo-ul sau stema oficială UPB | Wordmark propriu „UPB Unify” + disclaimer | Proiectul nu e oficial |
| Font de pe Google Fonts | Archivo găzduit local | Niciun vizitator nu trimite date la Google |
