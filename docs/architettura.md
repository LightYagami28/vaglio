# Architettura

```
Main (CLI) -> Review -> Git (processo git)
                 |-> Rules  (classificazione, politiche)
                 |-> Keys   (firma/verifica Ed25519)
                 |-> Audit  (catena di hash)
```
- **Stato nel repo**: `.vaglio/` e testo semplice, versionabile e ispezionabile; nessun database.
- **Numerazione**: `Files.createFile` atomico sul numero successivo.
- **Audit**: scrittura con `FileChannel` bloccato (`lock`) e lettura dell'ultimo hash dentro il blocco.
- **Firma**: ogni decisione firma (id, commit, revisore, decisione). `status` ricalcola tutto da
  zero e ignora le decisioni con firma non valida, su altro commit o dell'autore.
- **Evoluzione**: `Git` e l'unico punto che conosce git; per Trama basta un'altra sorgente di
  «file toccati» e «identificativo della testa».
