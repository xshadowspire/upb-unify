# Optimizatorul de interogări

Partea din tema licenței în care un model de limbaj rulat local propune variante optimizate ale interogărilor
și indecși, iar timpii se compară cu și fără optimizare, pe volume crescătoare de date. Rulează doar pe
calculatorul propriu, nu pe serverul aplicației.

Pașii:

1. **Generatorul de date sintetice** (`generate.py`): gata.
2. **Setul de interogări de test** (`queries/`): gata.
3. **Modulul LLM** (`optimize.py`, cu Ollama): gata.
4. **Măsurarea** (`measure.py`): compararea timpilor și validarea rezultatelor cu pandas: gata.
5. **Interfața** (`server.py` și `ui/`): rezultatele și rulările dintr-o pagină web locală: gata.

Cifrele pentru lucrare se măsoară la final, după ce schema și interogările aplicației nu se mai schimbă; până
atunci, rulările de pe bazele de 10 000 și 100 000 de postări verifică doar unealta.

## Pornire

Ai nevoie de Python 3.12 sau mai nou și de baza de date locală pornită (`docker compose up -d db`, din rădăcina repo-ului).

```powershell
cd query-optimizer
python -m venv .venv
.venv\Scripts\pip install -r requirements.txt
.venv\Scripts\python generate.py --posts 10000
```

## Generatorul

`generate.py --posts N` șterge și creează din nou baza `upb_unify_test_N` în Postgres-ul local și o umple.
Schema vine din aceleași migrări pe care Flyway le rulează pentru aplicație, deci interogările testate sunt
pe exact tabelele și indecșii din producție. La final verifică datele (de exemplu, că `post_count` se potrivește
și că un răspuns stă pe postarea comentariului părinte) și oprește rularea dacă o verificare pică.

| | 10 000 de postări | 100 000 | 1 000 000 |
|---|---|---|---|
| Conturi | 1 000 | 10 000 | 100 000 |
| Comunități (plus cele 15 ale facultăților) | 40 | 400 | 4 000 |
| Comentarii, cu răspunsuri pe 3 niveluri | ~23 000 | ~233 000 | ~2 330 000 |
| Voturi la postări | ~36 000 | ~390 000 | ~4 000 000 |
| Mărime pe disc | 37 MB | 288 MB | 2,8 GB |
| Timp de generare | ~17 s | ~3 min | ~5 h |

Timpii sunt măsurați cu Postgres în Docker pe un HDD. La un milion de postări, cel mai mult durează voturile
(3,5 h pentru voturile la postări, aproape o oră pentru cele la comentarii): fiecare index al lor are 100–200 MB,
iar voturile se inserează în ordine aleatoare, deci la 128 MB de memorie (implicit în Postgres) aproape fiecare vot
citește de pe disc. Rularea de 5 h a avut și alte lucrări pe același disc în paralel. De atunci `docker-compose.yml`
îi dă Postgres-ului 1 GB (`shared_buffers`); timpul cu setarea nouă nu e încă măsurat. Pe un SSD ar trebui să
meargă mult mai repede.

Datele seamănă cu un forum real:

- ca în aplicație, fiecare student scrie și votează doar în comunitățile facultății lui și în cele fără facultate;
  adminul și conturile șterse nu au postări, comentarii sau voturi;
- cei mai activi 10% dintre studenți scriu cam jumătate din postări;
- comunitățile facultăților și câteva comunități mari strâng cele mai multe postări;
- postările recente sunt mai multe decât cele vechi (cam 30% în ultima lună);
- jumătate din comentarii vin în primele 3–4 ore după postare și cam două treimi în prima zi; cele care ar veni
  după `T0` nu există încă, deci postările din ultimele zile au mai puține comentarii;
- 10% dintre postări sunt materiale; cam 60% au un fișier, restul două;
- ~1,5% dintre postări sunt ascunse sau scoase de moderatori, iar ~2% sunt șterse.

Datele au și cazurile rare pe care le creează aplicația, pentru că verificarea rândurilor din `measure.py` vede o
greșeală doar dacă datele o scot la iveală: o comunitate din 50 n-are urmăritori, iar notificările au toate tipurile
în afară de anunțuri (și cele fără comentariu: numirea ca moderator, moderarea unei postări). O verificare a
generatorului se asigură că aceste cazuri există.

**Același `--posts` dă aceleași date:** seed-ul e fix, id-urile vin din numărul rândului, iar „acum” e fixat la
1 decembrie 2026 (`T0`). La final se afișează amprenta postărilor; două rulări trebuie să dea aceeași valoare.

Nu se generează: notificările de anunț (fiecare anunț ajunge la toată facultatea, deci la un milion de postări ar
fi sute de milioane de rânduri), token-urile de sesiune, codurile de verificare și Inbox-ul demo.

Altă bază de date decât cea locală: `TEST_DB_SERVER=postgresql://user:parola@host:port`.

## Interogările de test

`queries/` are 12 interogări, fiecare în fișierul ei, cu un comentariu care spune ce pagină a aplicației o face și
din ce metodă vine. Sunt interogările pe care aplicația le trimite cu adevărat (cele din `PostRepository`,
`NotificationRepository` etc.), cu parametrii înlocuiți de valori care există în toate cele trei baze: `student6`
(primul student ACS), comunitatea `acs`, postarea `p7733` a generatorului și momentul `T0`. Fiecare are o ordine
completă (`ORDER BY` până la id), ca rezultatul interogării originale să se poată compara rând cu rând cu cel al
variantei optimizate.

| Fișier | Pagina din aplicație | Complexitate |
|---|---|---|
| `01_unread_count.sql` | Numărul de notificări necitite (clopoțelul) | mică |
| `02_notifications_page.sql` | Lista de notificări | medie |
| `03_community_feed.sql` | Postările unei comunități | medie |
| `04_community_top.sql` | Postările fixate și anunțurile recente ale unei comunități | mică |
| `05_faculty_materials.sql` | Biblioteca de materiale a unei facultăți | medie |
| `06_comment_thread.sql` | Comentariile unei postări, cu voturile lor | medie |
| `07_home_feed_new.sql` | Feed-ul principal, cele mai noi | mare |
| `08_home_feed_hot_faculty.sql` | Feed-ul facultății, sortat HOT | mare |
| `09_home_feed_top_week.sql` | Feed-ul principal, Top din ultima săptămână | mare |
| `10_home_feed_following.sql` | Feed-ul comunităților urmărite | mare |
| `11_communities_list.sql` | Lista comunităților, cu numărul de urmăritori | medie |
| `12_moderation_queue.sql` | Coada de moderare a unei facultăți (Faza 4, blocul 3) | medie |

Complexitatea ține de forma interogării (câte tabele, subinterogări, agregări), nu de timp: 07 e „mare” prin
forma ei, dar indexul `idx_posts_feed` o face rapidă la orice volum, pe când 08 și 09 adună voturile fiecărei
postări la fiecare cerere și cresc odată cu datele.

## Modulul LLM

`optimize.py` trimite fiecare interogare unui model rulat local cu Ollama (`qwen2.5-coder:7b`), împreună cu planul ei
măsurat cu `EXPLAIN ANALYZE` și schema tabelelor pe care le citește (coloane, indecși, număr de rânduri). Modelul
răspunde în JSON: ce e lent în plan, varianta optimizată, indecșii recomandați și o explicație.

Fiecare răspuns se verifică pe baza de 10 000 de postări (aceeași schemă, dar indexul se construiește în
milisecunde), deci baza aceea trebuie să existe: varianta trebuie să fie un singur `SELECT` valid care dă aceleași
rânduri ca originalul (comparate cu pandas), iar fiecare index un singur `CREATE INDEX`, creat de probă într-o
tranzacție anulată. Dacă răspunsul nu trece, modelul primește problema, de exemplu „your query returns 0 rows, but
the original returns 20” sau primul rând care diferă, și mai încearcă, de cel mult două ori (bucla de corecție).
Ultimul răspuns se salvează în `suggestions/<interogare>.json`, cu `attempts` (câte răspunsuri a dat modelul) și
`rejected` (ce i s-a spus la fiecare răspuns respins). Rândurile se verifică din nou, independent, la măsurare, pe
baza aleasă. `seconds` e timpul de răspuns al modelului, adunat pe toate încercările, fără încărcarea lui în placa
video.

Promptul explică și câteva reguli de sens pe care modelul le încălca la primele rulări: filtrele opționale ale
aplicației, de forma `(constantă = constantă OR condiție)`; `LEFT JOIN`, care trebuie să rămână `LEFT JOIN`; și
`COALESCE(..., 0)` când o numărare trece dintr-o subinterogare într-un `JOIN`. Sunt reguli generale de SQL, cu
exemple pe tabele inventate, dar au fost scrise după greșelile văzute pe setul de test.

```powershell
docker compose --profile ai up -d ollama                     # din rădăcina repo-ului
docker exec upb-unify-ollama ollama pull qwen2.5-coder:7b    # o singură dată, ~4,7 GB
.venv\Scripts\python optimize.py --posts 100000              # sau doar unele: ... 08_home_feed_hot_faculty
```

Pe GTX 1060 (6 GB) modelul dă un răspuns în 25–90 s, deci o interogare care folosește toate cele trei încercări
durează câteva minute. Răspunsul e limitat la 1024 de tokeni (un răspuns bun are 300–500); o interogare la care
modelul nu răspunde deloc rămâne fără fișier, iar rularea trece mai departe. Containerul
cere placa NVIDIA; pe un calculator fără ea, Ollama rulează nativ.

## Măsurarea

`measure.py` ia fiecare propunere din `suggestions/` și o măsoară pe baza aleasă:

- rândurile variantei se compară cu pandas cu ale originalului: aceleași coloane, aceleași valori, în aceeași
  ordine. O variantă care dă alte rânduri e respinsă, oricât de rapidă ar fi. Verificarea e un test pe datele de
  test, nu o demonstrație că cele două interogări sunt echivalente: prinde doar ce scot la iveală datele;
- timpul (mediana a 5 rulări, planificare plus execuție, din `EXPLAIN ANALYZE`) se măsoară pentru original și
  variantă, fără și cu indecșii propuși. Așa se vede separat cât ajută rescrierea și cât ajută indecșii;
- interogările rulează în tranzacții read-only, cu limită de 60 s; indecșii se creează doar pe durata măsurării
  și se șterg după, iar scriptul verifică la final că n-a rămas niciunul;
- o propunere făcută pentru altă versiune a fișierului din `queries/` nu se măsoară: trebuie rulat din nou
  `optimize.py` pentru ea.

```powershell
.venv\Scripts\python measure.py --posts 100000
```

Rezultatul e tabelul `results/measure-<postări>.csv`: o linie pe interogare, cu timpii în ms, `rows_match` (aceleași
rânduri pe baza măsurată), `accepted` (aceleași rânduri și aici, și la verificarea de pe 10 000 din `optimize.py`),
`speedup` (originalul împărțit la cea mai rapidă formă acceptată; originalul cu indecșii propuși e mereu acceptat) și
`noise`, împrăștierea celor 5 rulări ale originalului, (max − min) / mediană. Un câștig mai mic decât `noise` nu e un
câștig.

La testul din 15 decembrie, pe 100 000 de postări, modelul a dat 11 variante valide, dar 6 dintre ele întorceau alte
rânduri: niciun rând (07, 08, 09), `NULL` în loc de 0 (06 la voturi, 11 la urmăritori) sau notificările fără
comentariu pierdute (01: 346 în loc de 352). Singurul câștig clar a venit dintr-un index (de 3–4 ori la 04, după rulare); restul sunt în zgomot.

La testul din 16 decembrie, cu bucla de corecție și regulile noi din prompt, 8 din 12 variante au trecut: 03, 04,
06, 09 și 12 din prima încercare, 11 din a doua, 05 și 10 din a treia. 01, 02 și 07 au rămas cu alte rânduri, iar 08
cu SQL invalid. Regulile au reparat 06, 09 și 11, dar au stricat 02, care trecea înainte. 01 dă pe 100 000 aceleași
rânduri ca originalul, dar pe 10 000 numără 74 de notificări în loc de 75: fără verificarea de acolo ar fi fost
acceptată greșit. Câștigurile au rămas mici: de 1,2 ori la 02 și 04, din indecși; restul sunt în zgomot, iar la 09
și 10 varianta corectă e mai lentă decât originalul.

## Interfața

O pagină locală care arată, pentru fiecare interogare, originalul și propunerea modelului rând în rând, verdictul
pandas, timpii (cu banda de zgomot) și ce a spus modelul. Tot din ea se cere o propunere nouă și se pornește o
măsurare, pe baza aleasă; rulează câte una pe rând, cu jurnalul scriptului afișat în pagină.

`server.py` (doar biblioteca standard Python) servește pagina și citește `suggestions/` și `results/`; rularea
pornește chiar `optimize.py` sau `measure.py`, deci rezultatele sunt aceleași ca din linia de comandă. Ascultă doar pe
`127.0.0.1`. Pagina (`ui/`) e React cu TypeScript și se construiește o singură dată, cu Node 20.19 sau mai nou:

```powershell
cd ui; npm ci; npm run build; npm test; cd ..
.venv\Scripts\python server.py          # apoi http://localhost:8077
```

La schimbări în `ui/`, `npm run dev` (din `ui/`) pornește pagina pe http://localhost:5174, cu `server.py` pornit
alături pentru date. Testele: `npm test` în `ui/` și `.venv\Scripts\python -m unittest test_server` (accesul la
server: doar cereri locale, rulările doar cu JSON).

Rulează un singur `optimize.py` sau `measure.py` odată, pornit din linia de comandă sau din pagină: două măsurări
și-ar șterge una alteia indecșii de probă, iar modelul care rulează alături ar strica timpii. Al doilea se oprește
imediat, cu mesaj (lacătul e un advisory lock în Postgres, eliberat când primul se termină).

Scripturile folosesc `127.0.0.1`, nu `localhost`: pe Windows, `localhost` încearcă întâi IPv6 și pierde 2 s la
fiecare conexiune. Adresele se pot schimba cu `OLLAMA_URL` și `TEST_DB_SERVER`.

La susținere: baza pornită, Ollama pornit cu modelul descărcat, `server.py` pornit, apoi o propunere cerută de probă
înainte de prezentare. Prima cerere încarcă modelul în memorie (încă ~30 s); Ollama îl ține încărcat 5 minute, sau
cât spune `OLLAMA_KEEP_ALIVE` (de exemplu `1h`) setat pentru serverul Ollama.
