# Changelog

Tutte le modifiche rilevanti sono qui, nel formato di [Keep a Changelog](https://keepachangelog.com/it-IT/1.1.0/).

## [Non rilasciato]

### Aggiunto
- Analisi SonarQube Cloud in CI con copertura JaCoCo 0.8.16 (checksum verificato).
- File di progetto: ROADMAP, FAQ, ARCHITECTURE, TROUBLESHOOTING, GLOSSARY, ADR, AUTHORS, ACKNOWLEDGMENTS, CITATION.cff, THIRD_PARTY_NOTICES, VERSION, Makefile, dev container, modelli per le Discussions, etichette e loro sincronizzazione.
- `.env.example` con `VAGLIO_USER` e `VAGLIO_HOME`.

### Modificato
- SPEC aggiornata e verificabile contro il codice (2026-11-11).
- Dependabot: controllo settimanale, massimo 5 PR aperte, cooldown di 7 giorni.
- README: badge della versione, indice, sezioni "Contribuire" e "Sicurezza".

### Corretto
- Lettura del registro d'audit senza ciclo di lettura parziale.
- README: caratteri accentati e frecce corrotti da doppia codifica UTF-8.
- Test estesi a riga di comando, regole, chiavi, audit, git e stato di integrazione.

## 0.1.0 - 2026-10-31
Primo nucleo: coda di revisione su git, classificazione banale/normale/sensibile con regole
per cartella, approvazioni firmate Ed25519, audit a catena di hash, CLI, test, CI.
