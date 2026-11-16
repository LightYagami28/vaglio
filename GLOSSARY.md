# Glossario

Termini usati in Vaglio e nella sua documentazione.

- **Modifica**: una richiesta di revisione su un ramo (`submit --head ... --base main`), numerata, in `.vaglio/changes/N.properties`.
- **Livello**: banale, normale o sensibile: decide quali revisori servono; il livello della modifica è il massimo tra i file.
- **Revisore**: persona o IA con una chiave pubblica in `.vaglio/keys/`.
- **Approvazione**: decisione `approve` o `reject` firmata Ed25519 sul commit esatto.
- **Integrabile**: stato per cui `status` esce 0: test `pass`, approvazioni richieste valide, testa invariata.
- **Audit**: `audit.log`: registro append-only a catena di hash SHA-256 (genesi di 64 zeri).
- **Antique**: lo strumento di revisione descritto da Anthropic insieme a Scion; Vaglio ne riprende i principi.
- **Nucleo**: la prima versione funzionante (0.1.0): solo ciò che il codice fa oggi; il resto è in ROADMAP.md.
- **Harness di test**: il piccolo programma di prova scritto nel repository (nessuna libreria di test di terzi).
- **Solo JDK**: regola del progetto: nessuna dipendenza di terzi nel codice, solo la libreria standard di Java.
