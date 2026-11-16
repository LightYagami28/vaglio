# ADR 0001: Stato nel repository, in testo semplice

- Stato: accettata
- Data: 2026-10-31

## Contesto
Vaglio funziona su git senza server.

## Decisione
Tutto in `.vaglio/` come file di testo (Properties, righe); numerazione con `Files.createFile` atomico.

## Conseguenze
Versionabile e ispezionabile; chi scrive nel repository può modificare i file (le firme rilevano la manomissione delle decisioni).
