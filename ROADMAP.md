---
repo: LightYagami28/vaglio
tags: [roadmap]
---
# Roadmap

## Obiettivo
Sistema di revisione del codice proprietario di Light, indipendente da Trama ma collegato via API (e utilizzabile con git durante la transizione).

Stato: 0.1.0 (primo nucleo funzionante). La fonte di dettaglio è la sezione «Roadmap» di [SPEC.md](SPEC.md), riletta e confrontata con il codice il 2026-11-21; questo file ne è la vista corta.

## Fatto recente
- `audit-tail [N]` e `Audit.tail`: lettura delle ultime voci del registro d'audit, convalidazione del conteggio e codice d'uscita 2 per valori non validi.
- Nucleo 0.1.0 funzionante su repository git.

## In corso
- Nessuna PR aperta.
- Copertura da misurare e portare al 100%.

## Prossimi passi
1. Misurare la copertura (JaCoCo è già usato in CI) e portarla al 100% con test per i rami di errore.
2. Test per `audit-verify` su registro manomesso e per `reject`.
3. Aggiungere Windows e macOS alla CI quando i minuti lo permettono.
4. Ancoraggio esterno dell'ultimo hash dell'audit.
5. Lettura dell'esito dei test dalla CI al posto della registrazione manuale.
6. `vaglio-server` (API e code), poi `vaglio-web`.
7. Differenze semantiche, commenti e richieste di modifica.
8. Integrazione con Trama (changeset al posto dei rami git).
9. Mappatura NIS2/CRA con fonti ufficiali (oggi NON VERIFICATA).

## Problemi noti
- Non c'è un server: coda e stato vivono nel repository sotto `.vaglio/` (SPEC.md, «Limiti noti»).
- Mappatura NIS2/CRA non ancora verificata.

## Blocchi
- Decisione di Light sul linguaggio delle Officine: la Roadmap Officine indica Go 1.27, il codice è Java.
- Minuti delle GitHub Actions limitati per aggiungere Windows e macOS alla CI.
- Integrazione con Trama ancora da progettare.

## Non previsto
Vedi la sezione «Fuori ambito» di [SPEC.md](SPEC.md). Le decisioni ancora aperte sono nella sezione «Decisioni aperte per il proprietario» dello stesso file.

## Come proporre una voce
Apri una discussione nella categoria Ideas ([Discussions](https://github.com/LightYagami28/vaglio/discussions)); le voci accettate ricevono l'etichetta `roadmap`.

## Verifica 2026-11-21
Rianalisi completata: `./build.ps1 test` con JDK 25 e `-Xlint:all -Werror` (16 test superati, 0 falliti, 0 warning). Nessuna soppressione presente nei sorgenti.
