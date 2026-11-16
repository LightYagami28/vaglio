# Risoluzione dei problemi

I messaggi sono quelli stampati dal programma (Vaglio); cerca il testo nel sorgente con `grep -rn "<testo>" src/main/java`.

## Prima di tutto
- `java -version` deve riportare 25 (provato con Temurin 25.0.5).
- `./build.sh` (Linux, macOS, Git Bash) o `./build.ps1` (Windows PowerShell) dalla radice del repository: compila con `-Xlint:all -Werror`, quindi anche un avviso blocca la build.

### `comando sconosciuto: ... (vedi --help)`
I comandi sono elencati da `vaglio --help`.

### `manca --<opzione>  /  manca <nome>  /  ID non valido: ...`
Argomento obbligatorio assente o ID non numerico.

### `indica --author/--as oppure VAGLIO_USER`
Nessun attore: passa `--as NOME` (o `--author`) oppure imposta `VAGLIO_USER`.

### `modifica #N inesistente`
ID non presente in `.vaglio/changes/`; `list --tutte` mostra anche quelle chiuse.

### `l'autore non può revisionare la propria modifica`
Regola voluta: approva con un altro revisore.

### `chiave già esistente: ...  /  nome non valido (a-z, 0-9, _ -, max 32)`
`key-gen` non sovrascrive; il nome ammette solo minuscole, cifre, `_` e `-`.

### `esito: pass o fail  /  priorità da 1 (alta) a 3 (bassa)`
Valori ammessi per `tests` e `--priority`.

### `regole.txt riga N: manca '='`
In `.vaglio/regole.txt` ogni riga è `glob = livello` o `richiedi.<livello> = nomi`.

### `registro d'audit corrotto alla riga N`
La catena di hash non torna: `audit.log` è stato modificato. Confronta con la storia git del file.

### `git ...: <messaggio di git>`
Un comando git è fallito: ramo inesistente, repository non valido o `git` assente.

### ``status` esce con 1`
Non è un errore: la modifica non è integrabile (test non `pass` sul commit attuale, approvazioni mancanti o testa cambiata).
