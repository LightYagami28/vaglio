# Vaglio - specifica (v0.1.0)

## Scopo
Revisione del codice proprietaria di Light: le modifiche di persone e IA entrano in una
coda, vengono classificate per rischio e sono integrabili solo con test registrati e le
approvazioni firmate richieste dal livello. Funziona su repository git durante la
transizione a Trama; e indipendente da Trama.

## Funzionalita attuali
1. Invio di una modifica (`submit`): ramo `head` contro `base` (default `main`).
2. Classificazione automatica (`classify`, `submit`).
3. Approvazione o rifiuto firmati (`approve`, `reject`), registrazione test (`tests`).
4. Verifica di integrabilita (`status`, codice d'uscita 0/1).
5. Coda ordinata per priorita (`list`), dettagli (`show`), chiusura (`close`).
6. Registro d'audit con catena di hash (`audit-verify`).

## Architettura
Pacchetto `vaglio` (solo JDK): `Main` (CLI), `Review` (coda, stato, regole di integrabilita),
`Rules` (classificazione), `Keys` (Ed25519/JCA), `Audit` (catena di hash), `Git` (processo `git`).
Dettagli in [docs/architettura.md](docs/architettura.md).

## Modello dati (tutto in `.vaglio/` nella radice del repo)
- `regole.txt`: `glob = banale|normale|sensibile` (prima corrispondenza vince, poi regole
  predefinite); `richiedi.<livello> = nomi separati da virgola` oppure `*` (uno qualsiasi).
  Predefiniti: banale nessuno, normale `*`, sensibile `claude`.
- `keys/<nome>.pub`: chiave pubblica Ed25519 (X.509, base64). Si versiona col codice.
- `changes/<N>.properties`: una modifica (formato `java.util.Properties`, UTF-8): `title`,
  `author`, `base`, `head`, `headSha`, `priority`, `level`, `files`, `tests` (none/pass/fail),
  `testsSha`, `closed`, `approval.<n> = revisore|approve-o-reject|sha|firma`.
- `audit.log`: righe `seq|ora ISO-8601|attore|evento|dettaglio|hashPrec|hash`; `hash =
  SHA-256(hashPrec + riga senza hash)`; genesi di 64 zeri.
- Chiave privata: `$VAGLIO_HOME/keys/<nome>.key` (default `~/.vaglio/keys`), PKCS#8 base64,
  permessi 600 dove supportato.
- Messaggio firmato: `vaglio-v1\nid=..\nsha=..\nreviewer=..\ndecision=..`.

## Regole di integrabilita
Una modifica e integrabile se: la testa del ramo e ancora quella inviata; i test sono `pass`
registrati su quel commit; nessun revisore valido ha come ultima decisione `reject`; ogni
revisore richiesto dal livello ha un `approve` con firma verificata sul commit attuale.
Gli autori non possono revisionare la propria modifica. Il livello della modifica e il
massimo tra i file.

## Interfaccia CLI
Vedi `vaglio --help`. Codici d'uscita: 0 ok; 1 non integrabile; 2 errore d'uso o di sistema.

## Stack
Java 25 LTS (Temurin 25.0.5), `javac`/`jar` da script (`build.sh`, `build.ps1`), nessuna
dipendenza. CI GitHub Actions su Linux (Windows e macOS non in CI per risparmiare minuti; Windows verificato in locale) (azioni fissate per SHA:
actions/checkout v7.0.1, actions/setup-java v6.1.0).

## Sicurezza
Vedi [SECURITY.md](SECURITY.md). In breve: firme Ed25519 legate al commit; audit a catena di
hash; nomi validati (`[a-z0-9_-]`) contro l'attraversamento di percorso; git invocato senza shell.

## Limiti noti
- Non c'e un server: la coda e lo stato vivono nel repo; non c'e controllo degli accessi
  oltre alle chiavi. Chi scrive nel repo puo modificare `changes/` e `audit.log`: la
  manomissione delle decisioni e rilevata dalle firme, quella dell'audit solo se si conosce
  l'ultimo hash atteso (ancoraggio esterno in roadmap).
- Le decisioni non sono legate a una persona verificata: la fiducia sta nella chiave pubblica
  committata; una chiave sostituita nel repo sostituisce il revisore.
- L'esito dei test e registrato a mano (`tests`), non letto dalla CI.
- Classificazione euristica per nome del percorso, non per contenuto del diff; sbaglia verso
  «sensibile» (lato sicuro).
- Nessun comando di unione: Vaglio dice se integrare, non integra.
- Nessun riferimento a NIS2/CRA e verificato su fonti ufficiali: NON VERIFICATO.

## Roadmap verso il README
`vaglio-server` (API e code), `vaglio-web`, differenze semantiche, commenti e richieste di
modifica, collegamento con la CI e le metriche, ancoraggio esterno dell'audit, integrazione
con Trama (changeset al posto dei rami git), mappatura NIS2/CRA con fonti ufficiali.
