# Product

<!-- impeccable:product-schema 1 -->

## Platform

web

## Users

- **Studenți UPB** (licență și master). Sunt utilizatorii principali ai produsului. Caută anunțuri despre orar, sesiune, cazare și burse, materiale pentru examene și răspunsuri rapide la teme. Acum informația lor e împrăștiată pe zeci de grupuri de WhatsApp. Personajul de referință din `docs/userflow.md` e „Andrei, ACS, anul 2”. E un personaj ilustrativ, nu o persoană reală.
- **Moderatori.** Sunt reprezentanți ai studenților, câte unul sau mai mulți pe facultate, numiți de admin. Ei publică anunțurile oficiale, fixează postări, organizează sub-comunitățile și rezolvă rapoartele. Personaj ilustrativ: „Ioana, ETTI”.
- **Admin.** E autorul proiectului. Gestionează facultățile, domeniile de email, moderatorii și suspendările.
- **Evaluatori.** Sunt comisia de licență, profesorii și recrutorii. Nu au email de student UPB, deci intră prin login demo dintr-un click (Student ACS, Student ETTI, Moderator ACS) și trebuie să înțeleagă repede ce face aplicația. Nu există persona demo de admin.

## Product Purpose

UPB Unify mută online avizierul fiecărei facultăți din Universitatea Politehnica din București și dă discuțiilor dintre studenți un loc ordonat lângă el. Fiecare facultate are o comunitate. Moderatorii pot crea în ea sub-comunități pe an, materie sau club.

Conținutul are trei tipuri:
- **Anunțuri oficiale**, publicate doar de moderatori;
- **Materiale de curs**, cu materie, an, semestru și tip;
- **Discuții și poze.**

Succesul de acum: proiectul susține o lucrare de licență și un portofoliu. Un evaluator înțelege produsul fără cont și fără email real, iar fiecare decizie de arhitectură are un motiv scris (`docs/architecture.md` §2).

**Nedecis:** ce se întâmplă după licență, adică dacă rămâne doar demo sau ajunge la studenți reali. Deciziile de acum nu trebuie să excludă niciuna dintre variante.

## Positioning

**Anunțurile nu se pierd.** Pe WhatsApp, un anunț oficial dispare sub mesajele de după el. Pe UPB Unify, anunțurile sunt alt tip de conținut decât discuțiile: le publică doar moderatorii facultății, se pot fixa (maximum 3 pe comunitate) și rămân vizibile pentru toată facultatea.

Încrederea vine din identitatea verificată. Contul e legat de adresa `@stud.<facultate>.upb.ro`, iar facultatea se deduce din subdomeniu. Orice student vede toate facultățile, dar participă (postează, comentează, votează) doar în a lui.

Ce oferă celelalte unelte, și ce le lipsește:
- WhatsApp are discuții, dar fără anunțuri separate.
- Teams și Moodle sunt oficiale și organizate pe cursuri, nu comunități de studenți.
- Discord e deschis oricui, fără verificare.

## Operating Context

- **Ritmul anului universitar:** an de studiu, semestru, sesiune, restanțe, orar, cazare, burse. Materialele se organizează pe materie, an și semestru.
- **15 facultăți.** În interfață apar doar codurile (ACS, ETTI, ILS, FAIMA…); când o facultate are două abrevieri, se folosește cea mai lungă. Lista completă e în `docs/architecture.md` §5.3.
- **Dispozitive:** se folosește pe desktop și pe mobil. Ambele layout-uri sunt descrise în `docs/userflow.md` §2.
- **Fără emailuri reale.** Codurile de verificare (6 cifre) și de resetare a parolei ajung într-un **Inbox demo** din aplicație, cu un banner care spune clar că e mod demo.
- **Prezentarea** se face prin landing page, login demo cu alegerea personajului, Swagger UI și date seed.

## Capabilities and Constraints

**Confirmat**
- **Roluri:** `STUDENT`, `MODERATOR` (pe facultate, numit de admin) și `ADMIN` (setat doar din DB sau seed). Nu există rol de profesor; e o idee post-MVP.
- **Permisiuni:** sunt descrise în matricea din `docs/architecture.md` §6.1.
  - Un cont neverificat nu vede conținut.
  - Un cont suspendat poate citi, dar nu poate participa.
- **Înregistrare:** e permisă doar cu domenii din tabelul editabil `faculty_email_domains`. Deocamdată sunt confirmate doar `stud.acs.upb.ro` și `stud.etti.upb.ro`.
- **Funcții MVP:**
  - notificări;
  - raportare și coadă de moderare, cu jurnal de audit;
  - panou de admin;
  - temă luminoasă și întunecată;
  - interfață RO și EN. Conținutul scris de utilizatori nu se traduce.
- **Filtre pe imagini:** le aplică un serviciu separat .NET, care e opțional. Dacă e oprit, imaginea se publică fără filtru.
- **AI:** Ollama local, rulat pe serverul propriu, pentru cenzură și rezumate în fundal (faza 6), cum a cerut coordonatorul de licență. Gemini rămâne ca rezervă (variantă hibridă) dacă modelul local e prea lent sau cade. Doar atunci textul pleacă la un furnizor extern.
- **Cost de rulare 0 €:** VM-ul gratuit din Azure for Students, Supabase Free și Netlify Free, cu limitele lor (`docs/techstack.md` §11).
- **Non-obiective:**
  - mii de utilizatori simultan;
  - aplicație mobilă nativă;
  - SSO Microsoft 365;
  - emailuri reale;
  - căutare full-text, care vine post-MVP.
- **Terminologie:** comunitate, sub-comunitate, avizier, anunț, material, discuție, materie, an, semestru, restanță. Nu se folosesc „subreddit”, „entitate”, „resursă” sau „canal”.

**Nedecis**
- Viitorul după licență: doar demo sau studenți reali.
- Domeniile de email pentru celelalte 13 facultăți.
- Domeniul site-ului: DuckDNS sau un domeniu propriu.
- Modelul Ollama, care se alege după mini-benchmark (`docs/architecture.md` §9.4).
- Resetarea nocturnă a datelor demo.

## Brand Commitments

- **Numele:** „UPB Unify”, cu wordmark propriu.
- **Disclaimer obligatoriu:** „Proiect studențesc, neafiliat oficial cu Universitatea Politehnica din București.”
- **Mărcile UPB:** nu se folosesc logo-ul sau stema oficială a universității. Nimic din produs nu sugerează afiliere sau aprobare oficială.
- **Vocea:**
  - Folosește „tu”, nu „dumneavoastră”. Tonul e prietenos și direct, ca între colegi.
  - Butoanele spun exact ce se întâmplă, iar acțiunea păstrează același nume pe tot fluxul.
  - Erorile spun ce s-a întâmplat și ce poți face.
  - Detaliile sunt în `docs/DESIGN.md` §10.
- **Direcția vizuală:** ai ales-o tu și e obligatorie. Se numește „instituțional uniform”: aceeași identitate pentru toate facultățile, fără culori proprii pe facultate. Detaliile sunt în `docs/DESIGN.md`.

## Evidence on Hand

- **Conținut:** doar date inventate (seed). Postările, anunțurile, sub-comunitățile și conturile demo (`student.acs`, `student.etti`, `mod.acs`) sunt fictive.
- **Ce nu există, deci nu se inventează:**
  - utilizatori reali sau cifre de utilizare;
  - testimoniale sau citate;
  - organizații partenere;
  - materiale de curs reale;
  - aprobare din partea UPB.
- **Documentație:** `docs/architecture.md`, `docs/userflow.md`, `docs/DESIGN.md`, `docs/techstack.md`.
- **Capturi de ecran:** nu există încă. Frontend-ul e încă cel din clona de Reddit și urmează să fie refăcut.

## Product Principles

1. **Avizierul are prioritate.** Anunțurile oficiale nu se amestecă cu discuțiile și se găsesc mereu ușor.
2. **Se poate evalua în câteva minute.** Orice funcție trebuie să poată fi arătată prin modul demo, fără cont și fără email real.
3. **Vezi tot, participi la facultatea ta.** Ordinea vine din identitatea verificată și din regulile de participare, nu din moderare agresivă.
4. **Limbajul studenților.** Lucrurile se numesc cum le spun studenții UPB, nu cum le spune o platformă generică.
5. **Nimic fals.** Datele demo sunt marcate ca demo. Nu se inventează cifre și nu se sugerează afiliere cu UPB.

## Accessibility & Inclusion

- **Standard:** WCAG 2.2 AA (`docs/DESIGN.md` §13).
- **Folosire fără mouse:** totul merge și din tastatură și cu cititoare de ecran.
- **Culoarea:** nu e niciodată singurul semnal.
- **Limbă:** interfața e bilingvă RO/EN pentru studenții ILS și Erasmus.
- **Lungimea textelor:** textele în română sunt cu circa 20–30% mai lungi, deci nicio etichetă nu are lățime fixă.
