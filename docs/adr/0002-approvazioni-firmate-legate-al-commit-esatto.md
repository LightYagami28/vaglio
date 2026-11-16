# ADR 0002: Approvazioni firmate legate al commit esatto

- Stato: accettata
- Data: 2026-10-31

## Contesto
Un'approvazione non deve sopravvivere a un nuovo commit.

## Decisione
Ogni decisione firma (id, commit, revisore, decisione) con Ed25519; `status` ignora firme non valide, su altro commit o dell'autore.

## Conseguenze
Un nuovo commit richiede nuove approvazioni; la fiducia sta nella chiave pubblica committata.
