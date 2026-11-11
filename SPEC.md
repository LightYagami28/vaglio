# SPEC: Vaglio (v0.1.0)

## Obiettivo

Vaglio è finito, per la versione 0.1.0, quando una modifica proposta da una persona o da un'IA entra in una coda, è classificata per rischio e risulta integrabile (`vaglio status`, codice di uscita 0) solo con test registrati sul commit attuale e le approvazioni firmate richieste dal suo livello, con registro d'audit verificabile, coverage 100%, zero avvisi in compilazione e test. Il prodotto completo (server, web, differenze semantiche) è descritto nella roadmap.

Vaglio è la revisione del codice proprietaria di Light. Funziona su repository git durante la transizione a Trama ed è indipendente da Trama.

## Stato attuale verificato

Letto dai file e provato il 2026-11-11, ramo `main`. Repo privato, software proprietario, nessuna libreria di terzi.

| Elemento | Stato | File |
| --- | --- | --- |
| CLI `vaglio` (init, key-gen, submit, classify, approve, reject, tests, status, list, show, close, audit-verify) | presente | `src/main/java/vaglio/Main.java` |
| Coda, stato e regole di integrabilità | presenti | `Review.java` |
| Classificazione per percorso | presente | `Rules.java` |
| Firme Ed25519 (JCA) | presenti | `Keys.java` |
| Registro d'audit a catena di hash | presente | `Audit.java` |
| Chiamate a git senza shell | presenti | `Git.java` |
| Test con harness proprio | 9 test | `src/test/java/vaglio/TestMain.java` |
| Build e test | `build.sh`, `build.ps1` | radice |
| CI | un job `test` su Linux | `.github/workflows/ci.yml` |

Versioni lette dai file:

| Componente | Versione | File |
| --- | --- | --- |
| Java | 25 (Temurin; JDK 25.0.5 usato nella verifica); compilazione con `--release 25 -Xlint:all -Werror` | `build.sh`, `ci.yml` |
| actions/checkout | v7.0.1 (SHA) | `ci.yml` |
| actions/setup-java | v6.2.0 (SHA) | `ci.yml` |

Esito del 2026-11-11: `./build.sh test` compila senza avvisi (`-Werror`) ed esegue 9 test, 9 superati, 0 falliti. Il codice sorgente conta circa 660 righe in `src/main` e 230 nei test. Coverage: non misurata (non c'è uno strumento nel JDK e la regola «nessuna libreria di terzi» esclude JaCoCo: vedi decisioni aperte).

Incongruenze trovate:

- Il vecchio SPEC indicava `actions/setup-java` v6.1.0; il workflow ha v6.2.0.
- La CI gira solo su Linux; Windows è verificato in locale e macOS non è verificato.
- Il vecchio SPEC non aveva criteri di accettazione né un obiettivo misurabile.

## Architettura

Pacchetto `vaglio` (solo JDK): `Main` (CLI), `Review` (coda, stato, regole di integrabilità), `Rules` (classificazione), `Keys` (Ed25519/JCA), `Audit` (catena di hash), `Git` (processo `git`). Dettagli in [docs/architettura.md](docs/architettura.md).

### Modello dati (tutto in `.vaglio/` nella radice del repo)

- `regole.txt`: `glob = banale|normale|sensibile` (vince la prima corrispondenza, poi le regole predefinite); `richiedi.<livello> = nomi separati da virgola` oppure `*` (uno qualsiasi). Predefiniti: banale nessuno, normale `*`, sensibile `claude`.
- `keys/<nome>.pub`: chiave pubblica Ed25519 (X.509, base64), versionata col codice.
- `changes/<N>.properties`: una modifica (formato `java.util.Properties`, UTF-8): `title`, `author`, `base`, `head`, `headSha`, `priority`, `level`, `files`, `tests` (none/pass/fail), `testsSha`, `closed`, `approval.<n> = revisore|approve-o-reject|sha|firma`.
- `audit.log`: righe `seq|ora ISO-8601|attore|evento|dettaglio|hashPrec|hash`; `hash = SHA-256(hashPrec + riga senza hash)`; genesi di 64 zeri.
- Chiave privata: `$VAGLIO_HOME/keys/<nome>.key` (predefinito `~/.vaglio/keys`), PKCS#8 base64, permessi 600 dove supportato.
- Messaggio firmato: `vaglio-v1\nid=..\nsha=..\nreviewer=..\ndecision=..`.

### Regole di integrabilità

Una modifica è integrabile se: la testa del ramo è ancora quella inviata; i test sono `pass` registrati su quel commit; nessun revisore valido ha come ultima decisione `reject`; ogni revisore richiesto dal livello ha un `approve` con firma verificata sul commit attuale. Gli autori non possono revisionare la propria modifica. Il livello della modifica è il massimo tra i file.

### Interfaccia CLI

`vaglio --help`. Codici di uscita: 0 ok; 1 non integrabile; 2 errore d'uso o di sistema. Variabili d'ambiente: `VAGLIO_USER` (autore o attore predefinito), `VAGLIO_HOME` (cartella delle chiavi private).

## Requisiti funzionali

1. `submit` registra una modifica (ramo `head` contro `base`, predefinito `main`) con titolo, autore, priorità 1-3 e livello calcolato. Accettazione: `t_flusso_normale_con_git` passa (invio, test, approvazione, stato); l'ordine di `list` per priorità non ha un test dedicato (da scrivere).
2. `classify` e `submit` assegnano `banale`, `normale` o `sensibile` per percorso, con `.vaglio/regole.txt` prima delle regole predefinite. Accettazione: `t_classifica_per_tipo_e_percorso` e `t_regole_di_repo_hanno_la_precedenza` passano.
3. `approve` e `reject` firmano la decisione per il commit esatto; un nuovo commit sul ramo le invalida. Accettazione: `t_banale_basta_il_test_e_nuovo_commit_invalida` passa.
4. `tests ID pass|fail` registra l'esito per la testa attuale. Accettazione: dopo un nuovo commit lo stato torna non integrabile (`t_banale_basta_il_test_e_nuovo_commit_invalida`).
5. `status ID` esce con 0 solo se la modifica è integrabile secondo le regole sopra. Accettazione: `t_flusso_normale_con_git` e `t_sensibile_richiede_claude_e_autore_non_si_auto_approva` passano.
6. Un autore non approva la propria modifica. Accettazione: il secondo test citato sopra passa.
7. `audit-verify` rileva ogni manomissione del registro. Accettazione: `t_audit_catena_e_manomissione` passa; una riga modificata di `audit.log` fa uscire `audit-verify` con codice diverso da 0.
8. `list`, `show` e `close` leggono e chiudono le modifiche. Accettazione: `t_cli_help_e_errori` passa; codice 2 per uso errato.
9. Le firme Ed25519 si verificano con la chiave pubblica versionata. Accettazione: `t_firma_ed25519` e `t_firma_manomessa_non_conta` passano.

## Requisiti non funzionali

- Sicurezza (vedi `SECURITY.md`): firme Ed25519 legate al commit; audit a catena di hash; nomi validati (`[a-z0-9_-]`) contro l'attraversamento di percorso; git invocato senza shell; chiave privata con permessi 600; nessun segreto nel repo.
- Prestazioni: operazioni locali su file; nessun requisito numerico oggi (da definire con i repo più grandi).
- Accessibilità: l'interfaccia è solo testuale; i messaggi sono in italiano e non dipendono dal colore.
- Privacy/GDPR: il registro contiene nomi di autori e revisori; nessun dato personale di clienti.
- Qualità: coverage 100% (oggi non misurata), `javac -Xlint:all -Werror` senza avvisi, nessuna libreria di terzi, intestazione di copyright in ogni file, commit firmati. Dipendenze: solo JDK; azioni di CI all'ultima versione.
- Piattaforme: Windows, Linux, macOS; CI solo su Linux.

## Limiti noti

- Non c'è un server: coda e stato vivono nel repo e non c'è controllo degli accessi oltre alle chiavi. Chi scrive nel repo può modificare `changes/` e `audit.log`: la manomissione delle decisioni è rilevata dalle firme, quella dell'audit solo se si conosce l'ultimo hash atteso (ancoraggio esterno in roadmap).
- Le decisioni non sono legate a una persona verificata: la fiducia sta nella chiave pubblica committata; una chiave sostituita nel repo sostituisce il revisore.
- L'esito dei test è registrato a mano (`tests`), non letto dalla CI.
- La classificazione è euristica per nome del percorso, non per contenuto del diff; sbaglia verso «sensibile» (lato sicuro).
- Nessun comando di unione: Vaglio dice se integrare, non integra.
- Nessun riferimento a NIS2 o CRA è verificato su fonti ufficiali: NON VERIFICATO.

## Roadmap

1. Misurare la coverage (strumento proprio o accettato) e portarla al 100% con test per i rami di errore.
2. Test per `audit-verify` su registro manomesso e per `reject`.
3. Aggiungere Windows e macOS alla CI quando i minuti lo permettono.
4. Ancoraggio esterno dell'ultimo hash dell'audit.
5. Lettura dell'esito dei test dalla CI al posto della registrazione manuale.
6. `vaglio-server` (API e code), poi `vaglio-web`.
7. Differenze semantiche, commenti e richieste di modifica.
8. Integrazione con Trama (changeset al posto dei rami git).
9. Mappatura NIS2/CRA con fonti ufficiali.

## Fuori ambito

- Unione dei rami (Vaglio decide se integrare, non integra).
- Autenticazione di persone oltre alle chiavi pubbliche.
- Librerie di terzi.

## Decisioni aperte per il proprietario

- Come misurare la coverage senza librerie di terzi (strumento proprio basato su JVMTI/agent, o accettare JaCoCo solo come strumento di sviluppo).
- Se leggere l'esito dei test dalla CI (fiducia nel segnale della CI) o mantenerlo manuale.
- Dove ancorare l'ultimo hash del registro d'audit (altro repo, firma esterna, servizio).
- Priorità tra server/web e integrazione con Trama.

## Come verificare

```bash
./build.sh test        # Linux, macOS, Git Bash
./build.ps1 test       # Windows PowerShell
java -jar out/vaglio.jar audit-verify
```

Il primo comando compila con `-Xlint:all -Werror` ed esegue l'harness `vaglio.TestMain` (ogni metodo statico `t_*` è un test); il risultato atteso termina con «9 passed, 0 failed». La CI esegue `./build.sh test` a ogni pull request e a ogni push su `main`.
