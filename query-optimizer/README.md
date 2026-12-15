# Optimizatorul de interogări

Partea din tema licenței în care un model de limbaj rulat local propune variante optimizate ale interogărilor
și indecși, iar timpii se compară cu și fără optimizare, pe volume crescătoare de date. Rulează doar pe
calculatorul propriu, nu pe serverul aplicației.

Pașii:

1. **Generatorul de date sintetice** (`generate.py`): gata.
2. **Setul de interogări de test** (`queries/`): gata.
3. **Modulul LLM** (`optimize.py`, cu Ollama): în lucru.
4. Compararea timpilor, validarea rezultatelor cu pandas și interfața: urmează.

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
răspunde în JSON: ce e lent în plan, varianta optimizată, indecșii recomandați și o explicație. Răspunsul se
salvează în `suggestions/<interogare>.json`, cu verificarea minimă: varianta trebuie să fie un singur `SELECT` valid,
iar fiecare index un singur `CREATE INDEX`, creat de probă într-o tranzacție anulată. Verificarea rulează pe baza de
10 000 de postări (aceeași schemă, dar indexul se construiește în milisecunde), deci baza aceea trebuie să existe.
Dacă varianta dă aceleași rânduri și e mai rapidă se vede abia la pasul de măsurare. `seconds` e timpul de răspuns
al modelului, fără încărcarea lui în placa video.

```powershell
docker compose --profile ai up -d ollama                     # din rădăcina repo-ului
docker exec upb-unify-ollama ollama pull qwen2.5-coder:7b    # o singură dată, ~4,7 GB
.venv\Scripts\python optimize.py --posts 100000              # sau doar unele: ... 08_home_feed_hot_faculty
```

Pe GTX 1060 (6 GB) modelul răspunde în ~1 minut pe interogare. Containerul cere placa NVIDIA; pe un calculator fără
ea, Ollama rulează nativ.
