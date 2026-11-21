# Sicurezza

## Segnalazioni
Vulnerabilita: scrivi privatamente al titolare (Light); non aprire issue pubbliche.

## Modello
- Le approvazioni sono firme Ed25519 sul commit esatto; il cambio di commit le invalida.
- Le chiavi private non entrano mai nel repo (`$VAGLIO_HOME/keys`, permessi 600 dove supportato).
- L'audit e una catena SHA-256: la manomissione o la rimozione di una riga e rilevata da `audit-verify`.
- Nomi di revisori e attori validati contro `[a-z0-9_-]`; git e lanciato senza shell, con `--end-of-options` sui riferimenti.

## Limiti
Vedi «Limiti noti» in [SPEC.md](SPEC.md): chi controlla l'intero repo puo sostituire chiavi
pubbliche e riscrivere l'audit; serve un ancoraggio esterno (roadmap).

## Checklist applicate (2026-11-21)

Data: 2026-11-21. Protocollo: `Sistema riscrittura completa` (riscrittura completa ma non integrale, API e comportamento preservati; HTTPS obbligatorio; OWASP Top 10 2025; NIST CSF 2.0 / SSDF SP 800-218; PR atomiche). Stack: Java 25 LTS, solo JDK, coda di revisione locale senza rete e senza dipendenze di terzi.

### Checklist esaminate

| Checklist | Esito |
|---|---|
| `Checklist sicurezza Java e Kotlin.md` | applicata — dettaglio sotto |
| `Checklist sicurezza database.md` | non applicabile: nessun DBMS, SQL o credenziali DB; lo stato è su file `Properties` locali |
| `Checklist sicurezza codice siti web.md` | non applicabile: nessun server HTTP, endpoint, cookie, CORS o CSRF |
| `Checklist sicurezza codice C#.md`, `... codice Go.md`, `... libreria PHP.md`, `... Python.md`, `... TypeScript e JavaScript.md`, `... Rust.md`, `... Lua.md`, `... C e C++.md` | non applicabile: nessun codice in queste lingue |
| `Checklist sicurezza PowerShell.md` | applicabile a `build.ps1`: `$ErrorActionPreference = 'Stop'`, argomenti separati, nessun `Invoke-Expression`, nessun segreto |
| `Checklist sicurezza Shell e Bash.md` | applicabile a `build.sh`: `set -Eeuo pipefail`, percorso risolto, argomenti separati, nessun `eval`/`source` |
| `Checklist sicurezza CI CD e container.md` | non applicabile al codice: workflow CI rimossi dai repo privati su richiesta, nessun container; Vaglio è il gate di revisione locale |
| `security_rules_max.txt` | applicata — regole A–G |

### Dettaglio — Java e Kotlin

**1. Build e dipendenze.** JDK 25 LTS con `--release 25`; zero dipendenze di terzi, quindi lockfile/SBOM/dependency-check non applicabili. SAST: `javac -Xlint:all -Werror`; firme Ed25519 via JCA. SpotBugs/Checkstyle non applicabili. Nessuna soppressione.

**2. Validazione e injection.** Nomi di revisori/attori validati con `[a-z0-9][a-z0-9_-]{0,31}` (`Keys.checkName`), priorità 1–3, ID interi, campi del registro d'audit ripuliti da `|`, CR e LF (`Audit.clean`), percorsi e riferimenti git passati come argomenti separati con `--end-of-options` (`Git.rev`). Nessun JSON/XML. SQL parametrizzato, colonne dinamiche e deserializzazione: non applicabili — nessun DB e nessun `ObjectInputStream`; i `Properties` sono formato dati locale.

**3. Autenticazione e autorizzazione.** Non applicabili come login/sessioni: strumento locale. Il controllo di autorizzazione è sostituito dal gate di revisione: l'autore non può approvare la propria modifica (`Review.decide`), servono approvazioni firmate sullo SHA esatto, i test devono essere `pass` sullo stesso SHA, e il cambio di testa invalida tutto (`Review.status`). Deny by default: la modifica non è integrabile se manca una condizione.

**4. Crittografia, log e risorse.** Ed25519 per le firme (`Keys`), SHA-256 per la catena d'audit append-only (`Audit`), chiavi private fuori dal repo in `$VAGLIO_HOME/keys` con permessi `600` dove supportati; nessun MD5/SHA-1, nessun segreto nei log. `ProcessBuilder` senza shell per git; `try-with-resources` per file e canali; lock `FileChannel` sull'audit.

**5. JVM e container.** JDK 25 LTS; JMX/debug non attivi. Container non applicabile (CLI locale). Test: 16 prove, inclusi casi negativi, firme manomesse e catene corrotte; zero test saltati.

### Regole trasversali obbligatorie

- **HTTPS:** nessun URL di rete nel codice; zero `http://` nei sorgenti.
- **OWASP Top 10 2025:** A01/A03/A07 non applicabili (locale, zero dipendenze, zero login); A02 coperto da deny-by-default; A04 coperto da Ed25519/SHA-256; A05 coperto da validazione nomi/campi e argomenti git separati; A06 coperto dal gate di revisione; A08 coperto da firme e catena d'audit; A09 coperto da audit senza segreti; A10 coperto da fallimento chiuso.
- **OWASP LLM Top 10 2025:** non applicabile — nessun LLM/GenAI/RAG.
- **NIST CSF 2.0 / SSDF:** least privilege e revisione obbligatoria nel modello del prodotto; limiti in `SPEC.md`.
- **ZERO errori, warning, soppressioni:** build con `-Xlint:all -Werror`; nessuna direttiva di soppressione. Il `catch (UnsupportedOperationException)` in `Keys.generate` gestisce il caso Windows reale, non nasconde un errore.
- **Commit atomici:** firmati GPG come Light Yagami, senza tracce di AI; workflow non aggiunti.
- **Convenzione Grove:** i rami di lavoro non vengono uniti senza ok esplicito: coerentemente con il gate del prodotto.

### Approfondimento avanzato

Voci di processo in `SPEC.md`. L'ancoraggio esterno dell'audit è in roadmap: limite noto, documentato, non una soppressione.

### Verifica (2026-11-21)

Comando: `powershell -NoProfile -ExecutionPolicy Bypass -File .\build.ps1 test` (javac 25.0.5, `--release 25 -Xlint:all -Werror`).
Esito: `16 passed, 0 failed`; `EXIT=0`. Warning: 0. Soppressioni: 0.
Comando aggiuntivo: `bash -n build.sh` → `BASH_N_EXIT=0`. `bash build.sh test` non verificato in questo ambiente (bash WSL: solo `javac.exe`); verifica ufficiale via `build.ps1`.
