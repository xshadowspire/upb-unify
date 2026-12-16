#!/usr/bin/env bash
# Smoke test end-to-end pe API-ul pornit local: conturi și sesiuni (refresh, logout), comunități, postări cu imagine și filtru, materiale cu fișiere, anunțuri și fixare,
# comentarii, voturi, notificări, rapoarte, permisiuni pe facultate, paginare, ștergeri, cereri simultane.
#
#   docker compose up -d db image-processor
#   cd backend; .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=local"
#   bash scripts/smoke-test.sh            (din rădăcina repo-ului, cu Git Bash)
#   bash scripts/smoke-test.sh https://upb-unify.duckdns.org      (serverul live)
#
# Prinde ce testele de integrare nu pot: acolo fiecare test rulează într-o tranzacție, deci o asociere
# lazy încărcată în controller (open-in-view e oprit) merge în teste și pică doar pe serverul real.
# Creează conturi, comunități și postări de test și le șterge la final. Postările merg în comunitatea fixă
# smoke_test, care rămâne între rulări: o postare, chiar ștearsă, ține comunitatea pe loc. Local, fiecare cerere are alt X-Forwarded-For, ca limita
# pe IP să nu se declanșeze; pe live Caddy pune IP-ul real, iar o rulare stă sub limite (60 login/min).
# AI-ul nu e atins. Codul de ieșire e 1 dacă a picat vreo verificare.
# Poza se dă lui curl relativ la folderul scriptului: Git Bash nu traduce o cale /c/... aflată în "-F image=@...".
cd "$(dirname "$0")" || exit 1
BASE="${1:-http://localhost:8080}"; BASE="${BASE%/}"
B=$BASE/api/v1
IMG=smoke-photo.jpg
PDF=smoke-notes.pdf
W="$(mktemp -d)"; trap 'rm -rf "$W"' EXIT
pass=0; fail=0

if ! curl -sf -o /dev/null "$BASE/actuator/health"; then
  echo "Backend-ul nu răspunde la $BASE. Local, pornește-l cu profilul local (vezi sus)." >&2
  exit 1
fi

ip()    { echo "10.$((RANDOM % 250)).$((RANDOM % 250)).$((RANDOM % 250))"; }
# req METHOD PATH TOKEN [JSON] -> sets CODE, body in $W/b.json (distinct X-Forwarded-For per call)
req() {
  local args=(-s -o "$W/b.json" -w '%{http_code}' -X "$1" "$B$2" -H "X-Forwarded-For: $(ip)")
  [ -n "$3" ] && args+=(-H "Authorization: Bearer $3")
  [ -n "${4:-}" ] && args+=(-H 'Content-Type: application/json' -d "$4")
  CODE=$(curl "${args[@]}")
}
check() {
  if [ "$CODE" = "$2" ]; then pass=$((pass + 1)); printf 'ok    %-58s %s\n' "$1" "$CODE"
  else fail=$((fail + 1)); printf 'FAIL  %-58s got %s, want %s: %s\n' "$1" "$CODE" "$2" "$(head -c 180 "$W/b.json")"; fi
}
expect() { # NAME ACTUAL WANTED
  if [ "$2" = "$3" ]; then pass=$((pass + 1)); printf 'ok    %-58s %s\n' "$1" "$2"
  else fail=$((fail + 1)); printf 'FAIL  %-58s got [%s], want [%s]\n' "$1" "$2" "$3"; fi
}
first() { grep -o "\"$1\":\"[^\"]*\"" "$W/b.json" | head -1 | cut -d'"' -f4; }
num()   { grep -o "\"$1\":[0-9-]*" "$W/b.json" | head -1 | cut -d: -f2; }
pw()    { echo "Aa1!$(head -c 10 /dev/urandom | od -An -tx1 | tr -d ' \n')"; }
postcount() { req GET /communities ""; tr '}' '\n' < "$W/b.json" | grep "\"name\":\"$1\"" | grep -o '"postCount":[0-9]*' | cut -d: -f2; }
# confirm VERIFICATION_ID -> reads the newest code from the demo inbox and sends it; TOKEN = the new session
confirm() {
  local code
  req GET "/demo-inbox?requestId=$1" ""; code=$(first subject | grep -o '[0-9]\{6\}$')
  req POST /auth/verify "" "{\"verificationId\":\"$1\",\"code\":\"$code\"}"; TOKEN=$(first accessToken)
}
signup() { # USER EMAIL PASSWORD -> register, then confirm; CODE is the last answer
  req POST /auth/register "" "{\"username\":\"$1\",\"email\":\"$2\",\"password\":\"$3\"}"
  [ "$CODE" = 201 ] && confirm "$(first verificationId)"
}

U="smoke$RANDOM$RANDOM"; P=$(pw); P2=$(pw); C="${U}c"; F=smoke_test
echo "== Accounts"
req POST /auth/register "" "{\"username\":\"x$U\",\"email\":\"x$U@gmail.com\",\"password\":\"$P\"}"; check "email outside UPB rejected" 422
expect "  422 has code EMAIL_DOMAIN_NOT_ALLOWED" "$(first code)" "EMAIL_DOMAIN_NOT_ALLOWED"
req POST /auth/register "" "{\"username\":\"$U\",\"email\":\"$U@stud.acs.upb.ro\",\"password\":\"$P\"}"; check "register" 201; VID=$(first verificationId)
expect "  no token before the email code" "$(first accessToken)" ""
req POST /auth/login "" "{\"username\":\"$U\",\"password\":\"$P\"}"; check "login before confirming the email" 403
expect "  403 has code EMAIL_NOT_VERIFIED" "$(first code)" "EMAIL_NOT_VERIFIED"
expect "  same verificationId, no second email" "$(first verificationId)" "$VID"
req GET "/demo-inbox?requestId=$VID" ""; check "demo inbox without a token" 200
expect "  one email, to the student's address" "$(grep -o '"to":"[^"]*"' "$W/b.json" | tr '\n' ' ')" "\"to\":\"$U@stud.acs.upb.ro\" "
VCODE=$(first subject | grep -o '[0-9]\{6\}$'); [ "$VCODE" = 000000 ] && WRONG=111111 || WRONG=000000
req POST /auth/verify "" "{\"verificationId\":\"$VID\",\"code\":\"$WRONG\"}"; check "wrong code" 400
expect "  400 has code INVALID_CODE" "$(first code)" "INVALID_CODE"
req POST /auth/resend-code "" "{\"verificationId\":\"$VID\"}"; check "new code before a minute passed" 429
req POST /auth/verify "" "{\"verificationId\":\"$VID\",\"code\":\"$VCODE\"}"; check "verify with the code from the demo inbox" 200
req POST /auth/verify "" "{\"verificationId\":\"$VID\",\"code\":\"$VCODE\"}"; check "  the code works only once" 404
req POST /auth/login "" "{\"username\":\"$U\",\"password\":\"$P\"}"; check "login" 200; T=$(first accessToken)
req POST /auth/login "" "{\"username\":\"${U^^}\",\"password\":\"$P\"}"; check "login with the name in capitals" 200
expect "  stored name returned" "$(first username)" "$U"
req POST /auth/login "" "{\"username\":\"${U^^}@STUD.ACS.UPB.RO\",\"password\":\"$P\"}"; check "login with the email" 200
expect "  stored name returned" "$(first username)" "$U"
req GET /auth/me "$T"; check "GET /auth/me" 200
expect "  faculty from the email domain" "$(first code)" "ACS"
req POST /auth/login "" "{\"username\":\"$U\",\"password\":\"$P\"}"; RT=$(first refreshToken)
req POST /auth/refresh "" "{\"refreshToken\":\"$RT\"}"; check "refresh gives a new access token" 200; RT2=$(first refreshToken)
expect "  and a new refresh token" "$([ -n "$RT2" ] && [ "$RT2" != "$RT" ] && echo new)" "new"
req GET /auth/me "$(first accessToken)"; check "  the new access token works" 200
req POST /auth/logout "" "{\"refreshToken\":\"$RT2\"}"; check "logout" 204
req POST /auth/refresh "" "{\"refreshToken\":\"$RT2\"}"; check "  refresh after logout" 401
req POST /auth/refresh "" "{\"refreshToken\":\"$RT\"}"; check "used token again within a minute (lost answer) still works" 200
req PUT /auth/me "$T" '{"displayName":"Smoke Test"}'; check "update profile" 200
expect "  display name saved" "$(first displayName)" "Smoke Test"
req PUT /auth/me "$T" "{\"displayName\":\"$(printf 'x%.0s' $(seq 1 51))\"}"; check "profile name 51 chars rejected" 400
req PUT /auth/me/password "$T" "{\"currentPassword\":\"$P\",\"newPassword\":\"$P2\"}"; check "change password" 200; NT=$(first accessToken); NRT=$(first refreshToken)
req GET /auth/me "$T"; check "  old token stops after a password change" 401
req GET /auth/me "$NT"; check "  new token from the password change works" 200
req POST /auth/refresh "" "{\"refreshToken\":\"$NRT\"}"; check "  so does its refresh token" 200
req POST /auth/login "" "{\"username\":\"$U\",\"password\":\"$P\"}"; check "login with old password" 401
req POST /auth/login "" "{\"username\":\"$U\",\"password\":\"$P2\"}"; check "login with new password" 200; T=$(first accessToken)
V="smoke$RANDOM$RANDOM"; VP=$(pw)
# Tot de la ACS: votează și comentează la postările primului, iar asta e voie doar în aceeași facultate.
signup "$V" "$V@stud.acs.upb.ro" "$VP"; check "register and confirm a second user" 200; TV=$TOKEN
req POST /auth/register "" "{\"username\":\"${U^^}\",\"email\":\"x$U@stud.acs.upb.ro\",\"password\":\"$VP\"}"; check "same username in capitals" 409
req POST /auth/register "" "{\"username\":\"x$U\",\"email\":\"${U^^}@STUD.ACS.UPB.RO\",\"password\":\"$VP\"}"; check "same email in capitals" 409
req POST /auth/register "" "{\"username\":\"x$U\",\"email\":\"x$U@stud.acs.upb.ro\",\"password\":\"parola123\"}"; check "password without an uppercase letter" 400
req POST /auth/register "" "{\"username\":\"fuck_$RANDOM\",\"email\":\"y$U@stud.acs.upb.ro\",\"password\":\"$VP\"}"; check "username with a blocked word joined by _" 400
req PUT /auth/me "$T" '{"avatarUrl":"https://tracker.example/pixel.png"}'; check "avatar link to another server" 400
# Un nume care nu există: limita contează și pentru el, iar conturile de test rămân deblocate.
L="smoke$RANDOM$RANDOM"; for i in 1 2 3 4 5 6 7 8 9 10; do req POST /auth/login "" "{\"username\":\"$L\",\"password\":\"wrong\"}"; done
check "  10th wrong password still gets 401" 401
req POST /auth/login "" "{\"username\":\"$L\",\"password\":\"wrong\"}"; check "11th try on the same account is blocked" 429

echo "== API v1 contract (ProblemDetail errors, no envelope)"
req GET /posts ""; expect "  feed is a page { items, nextCursor }" "$(head -c 9 "$W/b.json")" '{"items":'
CODE=$(curl -s -o "$W/b.json" -w '%{http_code}' -H "Authorization: Bearer $T" "$BASE/posts"); check "old unprefixed /posts is gone" 404
req POST /communities "" '{"name":"x"}'; check "write without token" 401
expect "  401 has code UNAUTHORIZED" "$(first code)" "UNAUTHORIZED"
req GET /no-such-route "$T"; check "unknown route" 404
expect "  404 has code NOT_FOUND" "$(first code)" "NOT_FOUND"
req DELETE /filters "$T"; check "wrong method" 405
CODE=$(curl -s -o "$W/b.json" -w '%{http_code}' -X POST $B/posts -H "Authorization: Bearer $T" -H "X-Forwarded-For: $(ip)" --form-string "content=no title"); check "missing required form field" 400
req POST /auth/register "" '{"username":"ab","email":"bad","password":"x"}'; check "invalid registration" 400
expect "  400 has code VALIDATION_ERROR" "$(first code)" "VALIDATION_ERROR"
expect "  400 lists the email field" "$(grep -o '"field":"email"' "$W/b.json" | head -1)" '"field":"email"'

echo "== Communities"
req POST /communities "$T" "{\"name\":\"$C\",\"displayName\":\"Smoke C\",\"description\":\"smoke\"}"; check "create community" 201
req POST /communities "$T" "{\"name\":\"${C^^}\",\"displayName\":\"Smoke C\",\"description\":\"smoke\"}"; check "same community name in capitals" 409
req POST /communities "$T" "{\"name\":\"$F\",\"displayName\":\"Smoke test\",\"description\":\"Posts from the smoke test, deleted at the end of each run.\"}"
case $CODE in 201|409) CODE=ready;; esac; check "fixed community $F (201 or 409)" ready
F0=$(postcount "$F"); F0=${F0:-0}
req POST /communities "$T" "{\"name\":\"${U}x\",\"displayName\":\"$(printf 'x%.0s' $(seq 1 51))\",\"description\":\"d\"}"; check "community name 51 chars rejected" 400
req GET /communities ""; check "list communities" 200
req GET "/communities/$C" ""; check "get community" 200
expect "  under the ACS main community, a club by default" "$(first parent) $(first kind)" "acs CLUB"
req PUT "/communities/$C" "$T" '{"description":"edited, no fuck given"}'; check "creator edits community" 200
expect "  blocked word starred in the description" "$(first description)" "edited, no **** given"
req POST /communities "$T" '{"name":"fuck","displayName":"Blocked","description":"d"}'; check "community named after a blocked word" 400
req POST /communities "$T" '{"name":"fuck_club","displayName":"Blocked","description":"d"}'; check "  also when joined to other text by _" 400
req PUT "/communities/$C" "$TV" '{"description":"hijack"}'; check "other user edits community" 403
req DELETE "/communities/$C" "$TV"; check "other user deletes community" 403
req PUT "/communities/$C" "$T" '{"iconUrl":"https://tracker.example/pixel.png"}'; check "icon link to another server" 400
req PUT "/communities/$C/follow" "$TV"; check "other user follows community" 200
expect "  one follower" "$(num followerCount)" "1"
req PUT "/communities/$C/follow" "$TV"; expect "  following twice still counts one" "$(num followerCount)" "1"
req GET "/communities/$C" "$TV"; expect "  they see it as followed" "$(grep -o '"following":true' "$W/b.json")" '"following":true'
req GET "/communities/$C" ""; expect "  a visitor sees the count, not following" "$(num followerCount) $(grep -o '"following":false' "$W/b.json")" '1 "following":false'
req DELETE "/communities/$C/follow" "$TV"; check "unfollow" 200
expect "  no followers left" "$(num followerCount)" "0"
req PUT /communities/acs/follow ""; check "follow without token" 401
req GET /communities/acs ""; expect "every faculty has a main community" "$(first kind)" "FACULTY"
req DELETE /communities/acs "$T"; check "student deletes the faculty main community" 403

echo "== Posts"
req GET /filters ""; check "list filters" 200
req GET /faculties ""; check "list faculties without a token" 200
expect "  all 15 faculties" "$(grep -o '"slug"' "$W/b.json" | wc -l | tr -d ' ')" "15"
CODE=$(curl -s -o "$W/b.json" -w '%{http_code}' -X POST $B/posts -H "Authorization: Bearer $T" \
  --form-string "title=Smoke photo post" --form-string "content=Post with a sepia photo" \
  --form-string "community=$F" --form-string "filter=2" -F "image=@$IMG;type=image/jpeg")
check "create post with image + sepia filter" 201
P1=$(first id); IMGURL=$(first imageUrl)
expect "  stored image served as JPEG" "$(curl -s -o /dev/null -w '%{http_code} %{content_type}' "$IMGURL")" "200 image/jpeg"
CODE=$(curl -s -o "$W/b.json" -w '%{http_code}' -X POST $B/posts -H "Authorization: Bearer $T" \
  --form-string "title=Smoke text post" --form-string "community=$F" --form-string "filter=2")
check "create post without content" 201; P2ID=$(first id)
expect "  filter not kept without an image" "$(grep -o '"filter":null' "$W/b.json")" '"filter":null'
expect "  post count went up by 2" "$(postcount "$F")" "$((F0 + 2))"
req GET /posts ""; check "feed" 200
req GET "/communities/$F/posts" ""; check "community feed" 200
# Here, while both test posts are up: the live site may have no other posts.
req GET "/posts?limit=1" ""; NC=$(first nextCursor); expect "  global feed page of 1 has a cursor" "$([ -n "$NC" ] && echo yes)" "yes"
req GET "/posts?limit=1&cursor=$NC" ""; check "next page via cursor" 200
expect "  next page is a different post" "$([ "$(first id)" != "" ] && ! grep -q "$NC" "$W/b.json" && echo yes)" "yes"

echo "== Feed"
req GET "/posts?sort=HOT" ""; check "hot feed" 200
req GET "/posts?sort=TOP&limit=50" ""; check "top of the week" 200
expect "  has this run's post" "$(grep -c "$P2ID" "$W/b.json")" "1"
req GET "/posts?type=DISCUSSION&limit=50" ""; check "only discussions" 200
expect "  every item a discussion" "$(grep -o '"type":"[A-Z]*"' "$W/b.json" | sort -u)" '"type":"DISCUSSION"'
req GET "/posts?sort=BEST" ""; check "unknown sort" 400
req GET "/posts?scope=FACULTY" ""; check "faculty feed without a token" 401
req GET "/posts?scope=FACULTY&limit=50" "$T"; check "faculty feed" 200
expect "  leaves out the open $F" "$(grep -c "$P2ID" "$W/b.json")" "0"
req PUT "/communities/$F/follow" "$T"; check "follow $F" 200
req GET "/posts?scope=FOLLOWING&limit=50" "$T"; check "following feed" 200
expect "  only $F, with this run's post" "$(grep -o '"community":"[^"]*"' "$W/b.json" | sort -u) $(grep -c "$P2ID" "$W/b.json")" "\"community\":\"$F\" 1"
req DELETE "/communities/$F/follow" "$T"; check "  unfollow $F" 200
req GET "/posts/$P1" "$T"; check "get post" 200
req PUT "/posts/$P1" "$T" '{"title":"Smoke photo post (edited)"}'; check "edit title only" 200
expect "  content kept" "$(first content | head -c 23)" "Post with a sepia photo"
req PUT "/posts/$P1" "$T" '{"content":"New content"}'; check "edit content only" 200
expect "  title kept" "$(first title)" "Smoke photo post (edited)"
req PUT "/posts/$P1" "$TV" '{"title":"hijack"}'; check "other user edits post" 403
req PUT "/posts/$P1/vote" "$TV" '{"voteType":"up"}'; check "vote up" 200
expect "  score after two upvotes" "$(num score)" "2"
req PUT "/posts/$P1/vote" "$TV" '{"voteType":"down"}'; check "change to down" 200
req PUT "/posts/$P1/vote" "$TV" '{"voteType":"none"}'; check "remove vote" 200
expect "  score back to 1" "$(num score)" "1"
req GET "/posts/$P1" ""; expect "  a plain post is an unpinned discussion" "$(first type) $(grep -o '"pinned":false' "$W/b.json")" 'DISCUSSION "pinned":false'
mpost() { # TOKEN [FORM FIELDS...] -> a post in $F titled "Smoke material"
  CODE=$(curl -s -o "$W/b.json" -w '%{http_code}' -X POST $B/posts -H "X-Forwarded-For: $(ip)" -H "Authorization: Bearer $1" \
    --form-string "title=Smoke material" --form-string "community=$F" "${@:2}")
}
# ASCII on purpose: on Windows curl gets its arguments in the ANSI code page, which has no ă.
mpost "$T" --form-string type=MATERIAL --form-string "courseName=Proiectare Logica" --form-string studyYear=1 \
  --form-string semester=2 --form-string materialKind=LAB; check "create a material" 201; PM=$(first id)
expect "  with its course and kind" "$(first courseName) $(first kind)" "Proiectare Logica LAB"
mpost "$T" --form-string type=MATERIAL --form-string courseName=PL; check "material without year, semester and kind" 400
mpost "$T" --form-string type=ANNOUNCEMENT; check "student posts an announcement" 403
req PUT "/posts/$P1/pin" "$T"; check "student pins a post" 403
req PUT "/posts/$P1/pin" ""; check "pin without token" 401
req DELETE "/posts/$PM" "$T"; check "delete the material" 204

echo "== Material files"
up() { # TOKEN FILE -> POST /uploads; FILE can carry ;filename= and ;type= like curl -F
  local args=(-s -o "$W/b.json" -w '%{http_code}' -X POST "$B/uploads" -H "X-Forwarded-For: $(ip)" -F "file=@$2")
  [ -n "$1" ] && args+=(-H "Authorization: Bearer $1")
  CODE=$(curl "${args[@]}")
}
MAT=(--form-string type=MATERIAL --form-string "courseName=Proiectare Logica" --form-string studyYear=1 --form-string semester=2 --form-string materialKind=LECTURE)
up "$T" "$PDF"; check "upload a PDF" 201; A1=$(first id)
expect "  name and type kept" "$(first name) $(first mimeType)" "smoke-notes.pdf application/pdf"
# Big files go through Caddy on live: 8 MB must pass, 11 MB must get the server's own 400, not the proxy's 413.
bigpdf() { printf '%%PDF-1.4\n'; head -c "$1" /dev/zero; }
up "$T" "-;filename=big.pdf" < <(bigpdf 8000000); check "upload an 8 MB PDF" 201
up "$T" "-;filename=huge.pdf" < <(bigpdf 11000000); check "upload an 11 MB PDF" 400
expect "  has code FILE_TOO_LARGE" "$(first code)" "FILE_TOO_LARGE"
# The type comes from the first bytes, not from what the browser claims.
up "$T" "$IMG;filename=photo.pdf;type=application/pdf"; check "photo renamed .pdf" 400
up "" "$PDF"; check "upload without token" 401
req GET "/attachments/$A1/download" ""; check "a file not yet in a post cannot be downloaded" 404
up "$TV" "$PDF"; check "second user uploads a PDF" 201; AV=$(first id)
mpost "$T" --form-string "attachmentIds=$A1"; check "file on a discussion" 400
mpost "$T" "${MAT[@]}" --form-string "attachmentIds=$AV"; check "material with someone else's file" 400
mpost "$T" "${MAT[@]}" --form-string "attachmentIds=$A1"; check "material with a file" 201; PF=$(first id)
expect "  lists the file" "$(grep -o "\"attachments\":\[{\"id\":\"$A1\"" "$W/b.json")" "\"attachments\":[{\"id\":\"$A1\""
mpost "$T" "${MAT[@]}" --form-string "attachmentIds=$A1"; check "the same file in a second material" 400
req GET "/attachments/$A1/download" ""; check "download as a visitor" 302
expect "  the link gives the PDF" "$(curl -sL "$B/attachments/$A1/download" -H "X-Forwarded-For: $(ip)" | head -c 5)" "%PDF-"
# $F is open to every faculty, so its material is in no library; ACS has the demo exam in pl (V12).
req GET /faculties/acs/materials ""; check "ACS materials library" 200
expect "  only materials, at least one" "$(grep -o '"type":"[A-Z]*"' "$W/b.json" | sort -u)" '"type":"MATERIAL"'
req GET /faculties/nowhere/materials ""; check "library of an unknown faculty" 404
req DELETE "/posts/$PF" "$T"; check "delete the material with a file" 204
req GET "/attachments/$A1/download" ""; check "  its file is gone" 404

echo "== Comments"
req POST "/posts/$P1/comments" "$TV" '{"content":"First comment"}'; check "comment" 201; C1=$(first id)
req POST "/posts/$P1/comments" "$TV" '{"content":"/b{fuck} exams"}'; check "comment with a blocked word in bold" 201
expect "  word filtered before the bold letters" "$(first content)" "**** exams"
req DELETE "/comments/$(first id)" "$TV"; check "  delete it" 204
req POST "/posts/$P1/comments" "$T" "{\"content\":\"A reply\",\"parentId\":\"$C1\"}"; check "reply" 201; C2=$(first id)
req PUT "/comments/$C1" "$TV" '{"content":"First comment (edited)"}'; check "edit own comment" 200
req PUT "/comments/$C1" "$T" '{"content":"hijack"}'; check "edit someone else's comment" 403
req PUT "/comments/$C2/vote" "$TV" '{"voteType":"up"}'; check "vote on comment" 200
req GET "/posts/$P1/comments" ""; check "list comments" 200
expect "  reply nested under comment" "$(grep -o "\"parentId\":\"$C1\"" "$W/b.json" | head -1)" "\"parentId\":\"$C1\""
req GET /notifications "$TV"; check "second user's notifications" 200
expect "  the reply to their comment" "$(first type) $(first actor) $(first commentId)" "COMMENT_REPLY $U $C2"
req DELETE "/comments/$C2" "$T"; check "delete own comment" 204
req GET /notifications/unread-count "$TV"; expect "  its notification went with it" "$(num count)" "0"
req GET "/comments/$C1" ""; [ "$CODE" != 200 ] && CODE=gone; check "GET /comments/{id} no longer exists" gone

echo "== Notifications"
req GET /notifications/unread-count ""; check "unread count without login" 401
# The blocked-word comment was deleted, so only the first one is left; no notification for the author's own reply.
req GET /notifications "$T"; check "post author's notifications" 200
expect "  one: the second user's comment" "$(grep -o '"type":"[A-Z_]*"' "$W/b.json" | tr '
' ' ')$(first actor) $(first commentId)" "\"type\":\"POST_COMMENT\" $V $C1"
NID=$(num id)
req GET /notifications/unread-count "$T"; expect "  unread" "$(num count)" "1"
req POST /notifications/read "$TV" "{\"ids\":[$NID]}"; check "someone else marks it read" 204
req GET /notifications/unread-count "$T"; expect "  still unread" "$(num count)" "1"
req POST /notifications/read "$T" "{\"ids\":[$NID]}"; check "mark it read" 204
req GET /notifications/unread-count "$T"; expect "  none unread" "$(num count)" "0"
req POST /notifications/read "$T" '{"all":true}'; check "mark all read" 204

echo "== Reports"
# Fără cont de moderator: ascunderea la 10 rapoarte, Hide / Remove / Restore, coada /mod, Păstrează și jurnalul le acoperă ReportIT;
# suspendarea și Audit-ul (fără cont de admin aici) le acoperă AdminIT.
req POST /reports "" "{\"targetType\":\"POST\",\"targetId\":\"$P1\",\"reason\":\"SPAM\"}"; check "report without login" 401
req POST /reports "$T" "{\"targetType\":\"POST\",\"targetId\":\"$P1\",\"reason\":\"SPAM\"}"; check "report your own post" 400
req POST /reports "$TV" "{\"targetType\":\"POST\",\"targetId\":\"$P1\"}"; check "report without a reason" 400
req POST /reports "$TV" "{\"targetType\":\"POST\",\"targetId\":\"$P1\",\"reason\":\"SPAM\",\"details\":\"smoke\"}"; check "report someone else's post" 201
req POST /reports "$TV" "{\"targetType\":\"POST\",\"targetId\":\"$P1\",\"reason\":\"OTHER\"}"; check "report it again" 409
expect "  409 has code ALREADY_REPORTED" "$(first code)" "ALREADY_REPORTED"
req POST /reports "$T" "{\"targetType\":\"COMMENT\",\"targetId\":\"$C1\",\"reason\":\"OFF_TOPIC\"}"; check "report a comment" 201
req GET "/posts/$P1" ""; expect "  one report does not hide the post" "$(first status)" "PUBLISHED"
req POST "/mod/posts/$P1/hide" "$TV" '{}'; check "a student hides someone else's post" 403
req POST "/mod/posts/$P1/dismiss" "$TV" '{}'; check "a student keeps a reported post" 403
req GET /mod/ACS/reports ""; check "moderation queue without login" 401
req GET /mod/ACS/reports "$TV"; check "a student opens the moderation queue" 403
req GET /mod/ACS/log "$TV"; check "a student opens the moderation log" 403
req GET /mod/NOPE/reports "$TV"; check "queue of a faculty that does not exist" 404
req DELETE "/posts/$P1" "$TV"; check "a student deletes someone else's post" 403

echo "== Faculties and permissions"
# $C e a facultății creatorului (ACS). Postarea refuzată nu se salvează, deci $C rămâne goală și se poate șterge.
E="smoke$RANDOM$RANDOM"; EP=$(pw)
signup "$E" "$E@stud.etti.upb.ro" "$EP"; check "register a student from ETTI" 200; TE=$TOKEN
req GET "/communities/$C" ""; expect "  the smoke community belongs to ACS" "$(first faculty)" "ACS"
CODE=$(curl -s -o "$W/b.json" -w '%{http_code}' -X POST "$B/posts" -H "X-Forwarded-For: $(ip)" -H "Authorization: Bearer $TE" \
  --form-string "title=From ETTI" --form-string "content=hello" --form-string "community=$C")
check "ETTI student posts in an ACS community" 403
req GET "/communities/$C" "$TE"; check "  but can read it" 200
req GET /auth/me "$TE"; expect "  profile: role USER, moderator of nothing" "$(first role) $(grep -o '"moderatorOf":\[\]' "$W/b.json")" 'USER "moderatorOf":[]'
req GET /admin/moderators "$TE"; check "student opens the moderator list" 403
req PUT "/admin/faculties/ACS/moderators/$E" "$TE"; check "student appoints a moderator" 403
req GET /admin/moderators ""; check "moderator list without login" 401
req GET "/admin/users?q=smoke" "$TE"; check "student searches the accounts" 403
req POST "/admin/users/$E/suspend" "$TE" '{"days":1,"reason":"smoke"}'; check "student suspends an account" 403
req GET /admin/audit "$TE"; check "student opens the audit" 403
req GET /admin/users ""; check "account search without login" 401
req GET /auth/me "$TE"; expect "  not suspended" "$(grep -c '"suspendedUntil":null' "$W/b.json")" "1"
req DELETE /auth/me "$TE" "{\"password\":\"$EP\"}"; check "delete the ETTI student" 204

echo "== Deleting"
req DELETE "/posts/$P2ID" "$T"; check "delete post" 204
req GET "/communities/$F/posts" ""; expect "  deleted post left the community feed" "$(grep -c "$P2ID" "$W/b.json")" "0"
# Pagina cere exact câte postări are comunitatea: e plină, dar e ultima, deci fără cursor.
req GET "/communities/$F/posts?limit=$((F0 + 1))" ""; check "community feed, one full page" 200
expect "  last page has no nextCursor" "$(grep -o '"nextCursor":null' "$W/b.json")" '"nextCursor":null'
req GET "/posts?cursor=broken" ""; check "broken cursor" 400
expect "  post count after delete" "$(postcount "$F")" "$((F0 + 1))"
req POST "/posts/$P2ID/comments" "$T" '{"content":"late"}'; check "comment on deleted post" 400
req DELETE "/communities/$C" "$T"; check "delete a community that never had posts" 204

echo "== Races (5 requests at the same moment)"
# One result file per request: parallel appends to a single file overwrite each other in Git Bash.
tally() { cat "$W"/race_*.txt | fold -w3 | sort | uniq -c | tr -s ' ' | tr '\n' ';'; }
R="race$RANDOM$RANDOM"; RP=$(pw); rm -f "$W"/race_*.txt
for i in 1 2 3 4 5; do
  curl -s -o /dev/null -w '%{http_code}' -X POST $B/auth/register -H "X-Forwarded-For: $(ip)" \
    -H 'Content-Type: application/json' -d "{\"username\":\"$R\",\"email\":\"$R@stud.acs.upb.ro\",\"password\":\"$RP\"}" > "$W/race_$i.txt" &
done; wait
expect "same username: one 201, four 409, no 500" "$(tally)" " 1 201; 4 409;"
rm -f "$W"/race_*.txt
for i in 1 2 3 4 5; do
  curl -s -o /dev/null -w '%{http_code}' -X POST $B/communities -H "Authorization: Bearer $T" \
    -H 'Content-Type: application/json' -d "{\"name\":\"${U}r\",\"displayName\":\"Race\",\"description\":\"d\"}" > "$W/race_$i.txt" &
done; wait
expect "same community name: one 201, four 409, no 500" "$(tally)" " 1 201; 4 409;"

echo "== Account deletion"
req POST /communities "$TV" "{\"name\":\"${V}c\",\"displayName\":\"Never used\",\"description\":\"d\"}"; check "second user makes an empty community" 201
req DELETE /auth/me "$TV" "{\"password\":\"wrong-$VP\"}"; check "delete account with wrong password" 400
req DELETE /auth/me "$TV" "{\"password\":\"$VP\"}"; check "delete account" 204
req GET "/communities/${V}c" ""; [ "$CODE" != 200 ] && CODE=gone; check "  their empty community went with them" gone
req GET /auth/me "$TV"; check "old token stops working" 401
req GET "/posts/$P1/comments" ""; expect "  deleted user's comment shows [deleted]" "$(grep -o '"author":"\[deleted\]"' "$W/b.json" | head -1)" '"author":"[deleted]"'
signup "$V" "$V@stud.acs.upb.ro" "$VP"; check "sign up again with same name and email" 200; TV2=$TOKEN
req GET /auth/me "$TV"; check "old token does not open the new account" 401

echo "== Cleanup"
req DELETE "/posts/$P1" "$T"; check "delete post with a photo" 204
# The query string skips the CDN in front of Supabase: it keeps serving its copy until the copy expires.
PHOTO=$(curl -s -o /dev/null -w '%{http_code}' "$IMGURL?check=$RANDOM"); [ "$PHOTO" != 200 ] && PHOTO=gone
expect "  photo removed from storage" "$PHOTO" "gone"
req DELETE "/communities/${U}r" "$T"; check "delete the race community" 204
# The race user never confirmed the email: login answers 403 with the verificationId, then the code logs in.
req POST /auth/login "" "{\"username\":\"$R\",\"password\":\"$RP\"}"; confirm "$(first verificationId)"; TR=$TOKEN
req DELETE /auth/me "$TR" "{\"password\":\"$RP\"}"; check "delete the race user" 204
req DELETE /auth/me "$TV2" "{\"password\":\"$VP\"}"; check "delete the second user again" 204
req DELETE /auth/me "$T" "{\"password\":\"$P2\"}"; check "delete the first user" 204
echo "  left behind: community $F, kept for the next run, and the demo inbox emails"

echo
echo "RESULT: $pass passed, $fail failed"
[ "$fail" -eq 0 ]
