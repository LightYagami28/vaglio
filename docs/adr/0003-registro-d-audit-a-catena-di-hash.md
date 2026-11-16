# ADR 0003: Registro d'audit a catena di hash

- Stato: accettata
- Data: 2026-10-31

## Contesto
Le decisioni devono lasciare una traccia verificabile (utile per NIS2 e CRA, riferimenti ancora non verificati).

## Decisione
Righe `seq|ora|attore|evento|dettaglio|hashPrec|hash`, con SHA-256 e genesi di 64 zeri.

## Conseguenze
Manomissione rilevabile solo conoscendo l'ultimo hash: ancoraggio esterno in roadmap.
