# Vaglio
![License](https://img.shields.io/github/license/LightYagami28/vaglio) ![Version](https://img.shields.io/badge/version-0.1.0-informational) ![Stars](https://img.shields.io/github/stars/LightYagami28/vaglio)

Sistema di revisione del codice proprietario di Light, ispirato ai **principi** di
Antique, lo strumento di revisione che Anthropic ha costruito insieme a Scion
(<https://www.anthropic.com/engineering/redesigning-source-control>). Codice tutto
nostro, senza librerie di terzi, per Windows, Linux e macOS.

Prodotto **indipendente** da Trama (`E:\repo\trama`): ci parla tramite API e può
funzionare anche con git durante la transizione. Serve tutti i progetti di Light.

Stato: **primo nucleo funzionante (v0.1.0)**, funziona su repository git. Il resto di
questo documento descrive la direzione del prodotto (roadmap in [SPEC.md](SPEC.md)).

## Indice
- [Nucleo attuale](#nucleo-attuale)
- [A cosa serve](#a-cosa-serve)
- [Approvazione semantica](#approvazione-semantica)
- [Funzioni](#funzioni)
- [Collegamenti](#collegamenti)
- [Moduli previsti](#moduli-previsti)
- [Contribuire](#contribuire)
- [Sicurezza](#sicurezza)
- [Altri documenti](#altri-documenti)
- [Documentazione](#documentazione)

## Nucleo attuale
Implementato e testato (Java, solo JDK, nessuna libreria di terzi):
- **Coda di revisione** per persona e IA, con priorita 1-3, su rami di un repository git.
- **Classificazione banale / normale / sensibile** per percorso e tipo file, con regole
  per cartella in `.vaglio/regole.txt`.
- **Approvazioni firmate** (Ed25519), legate al commit esatto: un nuovo commit le invalida.
- **Registro d'audit append-only** con catena di hash SHA-256, verificabile.
- `vaglio status ID` esce con 0 solo se la modifica e integrabile (test registrati +
  approvazioni richieste dal livello): usabile da script e CI.

Non ancora: server/API, interfaccia web, differenze semantiche, commenti, collegamento
con Trama (vedi SPEC.md, roadmap).

### Requisiti
JDK 25 (testato con Temurin 25.0.5) e git nel `PATH`. Windows, Linux, macOS (CI solo su Linux, Windows verificato in locale).

### Build e test
```
./build.sh test        # Linux, macOS, Git Bash
./build.ps1 test       # Windows PowerShell
```
Produce `out/vaglio.jar`. Senza `test` compila soltanto; `clean` toglie `out/`.

### Uso rapido
```
java -jar out/vaglio.jar init                          # crea .vaglio/
java -jar out/vaglio.jar key-gen claude                # chiave del revisore (pubblica nel repo, privata in ~/.vaglio/keys)
java -jar out/vaglio.jar submit --head feat --base main --author ialocale --title "Nuova funzione"
java -jar out/vaglio.jar list
java -jar out/vaglio.jar tests 1 pass --as ci          # esito dei test per la testa attuale
java -jar out/vaglio.jar approve 1 --as claude
java -jar out/vaglio.jar status 1                      # 0 = integrabile
java -jar out/vaglio.jar audit-verify
```
`--help` elenca tutti i comandi. Variabili d'ambiente (solo i nomi): `VAGLIO_USER`
(autore/attore predefinito), `VAGLIO_HOME` (cartella delle chiavi private).

### Struttura
| Percorso | Ruolo |
|---|---|
| `src/main/java/vaglio` | `Main` (CLI), `Review` (coda e stato), `Rules` (classificazione), `Keys` (chiavi), `Audit` (registro), `Git` (ponte git) |
| `src/test/java/vaglio` | test (`TestMain`, senza framework esterni) |
| `build.sh`, `build.ps1`, `Makefile` | compilazione, test e pulizia |
| `docs/` | architettura, sviluppo, indice e ADR |
| `out/` | artefatti di build (ignorata da git) |

La CI GitLab (`.gitlab-ci.yml`) esegue build e test su JDK 25 Temurin e l'analisi SAST con Semgrep.

Documentazione: [SPEC.md](SPEC.md), [docs/architettura.md](docs/architettura.md),
[docs/sviluppo.md](docs/sviluppo.md), [SECURITY.md](SECURITY.md), [CHANGELOG.md](CHANGELOG.md),
[CONTRIBUTING.md](CONTRIBUTING.md).

## A cosa serve
Far lavorare insieme **due IA** e una persona:

| Chi | Ruolo in Vaglio |
|---|---|
| Light | decide le priorità, approva ciò che vuole vedere, ha l'ultima parola |
| Claude | architetto e revisore finale; integra su `main` dopo test e revisione |
| IA locale | lavora sempre; le sue modifiche entrano nella coda di revisione, mai direttamente su `main` |

## Approvazione semantica
Vaglio capisce **che tipo di modifica** ha davanti e chiede la revisione giusta:

- **banale**: commenti, documentazione, formattazione, rinomine senza effetti → bastano i test;
- **normale**: logica circoscritta e coperta da test → revisione rapida;
- **sensibile**: sicurezza, crittografia, permessi, formati di dati, rete,
  generatore del mondo, migrazioni → revisione attenta di Claude e, se Light lo
  vuole, anche sua.

Le regole sono scritte per cartella e per tipo di file, versionate insieme al codice.

## Funzioni
- Code di revisione per persona e per IA, con priorità.
- Differenze leggibili, anche semantiche (cosa cambia nel comportamento, non solo nelle righe).
- Commenti, richieste di modifica, approvazioni firmate.
- Collegamento con i test della CI e con le metriche (prestazioni, realismo del mondo).
- Stato della modifica interrogabile via API ("quando è entrata", "chi l'ha approvata"),
  così gli altri strumenti non devono scorrere la storia.
- Registro d'audit immutabile di ogni decisione (utile per NIS2 e CRA).
- Interfaccia web e riga di comando nostre.

## Collegamenti
- **Trama**: legge changeset e differenze, comunica alla coda d'integrazione cosa è
  approvato.
- **Officina** (in futuro, il GitHub nostro): Vaglio ne diventa la sezione di revisione.
- **Memoria del progetto**: ogni revisione resta collegata a decisioni e motivazioni.

## Moduli previsti
`vaglio-modello` (modifiche, revisioni, approvazioni), `vaglio-regole` (classificazione
semantica e politiche per cartella), `vaglio-server` (API e code), `vaglio-web`
(interfaccia), `vaglio-cli`, `vaglio-ponte-git` (revisione su repository git durante
la transizione), `vaglio-audit`.

Licenza: proprietaria, tutti i diritti riservati a Light. Autore: Light (Alessandro Maule), vedi [AUTHORS.md](AUTHORS.md).

## Contribuire
Cambiamenti non banali: prima una issue o una [Discussion](https://github.com/LightYagami28/vaglio/discussions). Ramo dedicato, commit firmati GPG, test aggiornati. Dettagli in [CONTRIBUTING.md](CONTRIBUTING.md).

## Sicurezza
Segnalazioni in privato con i canali di [SECURITY.md](SECURITY.md); non aprire issue pubbliche con dettagli sfruttabili.

## Altri documenti
[ROADMAP.md](ROADMAP.md), [FAQ.md](FAQ.md), [ARCHITECTURE.md](ARCHITECTURE.md), [TROUBLESHOOTING.md](TROUBLESHOOTING.md), [GLOSSARY.md](GLOSSARY.md), [docs/adr/](docs/adr/README.md), [SUPPORT.md](SUPPORT.md), [AUTHORS.md](AUTHORS.md), [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). Con `make` (vedi `Makefile`) si richiamano gli stessi script di build e test.

## Documentazione

- [Indice documentazione](docs/README.md)
