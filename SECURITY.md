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
