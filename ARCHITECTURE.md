# Architettura

Pacchetto `vaglio`, solo JDK, circa 660 righe in `src/main/java`. Motivazioni in [docs/adr/](docs/adr/README.md) e [docs/architettura.md](docs/architettura.md).

```
Main (CLI) -> Review -> Git (processo git)
                 |-> Rules  (classificazione, politiche)
                 |-> Keys   (firma e verifica Ed25519)
                 |-> Audit  (catena di hash)
```

| Classe | Ruolo |
|---|---|
| `Main` | CLI e codici d'uscita (0 ok, 1 non integrabile, 2 errore d'uso o di sistema) |
| `Review` | coda, stato, regole di integrabilità; ricalcola lo stato da zero a ogni `status` |
| `Rules` | classificazione per percorso con `.vaglio/regole.txt` e regole predefinite |
| `Keys` | coppie Ed25519 (JCA); chiave privata in `$VAGLIO_HOME/keys` |
| `Audit` | `audit.log` con catena di hash, scrittura con `FileChannel` bloccato |
| `Git` | unico punto che conosce git; chiama il processo `git` senza shell |

## Dati nel repository (`.vaglio/`)
`regole.txt`, `keys/<nome>.pub`, `changes/<N>.properties`, `audit.log`. Nessun database.

## Test
`src/test/java/vaglio/TestMain.java`: harness proprio, lanciato con `./build.sh test`.
