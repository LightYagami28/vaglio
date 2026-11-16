# Domande frequenti

### Vaglio unisce i rami?
No: dice se una modifica è integrabile (`status ID` esce 0 solo in quel caso), non integra. L'unione è fuori ambito.

### Quando una modifica è integrabile?
Se la testa del ramo è ancora quella inviata, i test sono `pass` su quel commit, nessun revisore valido ha come ultima decisione `reject` e ogni revisore richiesto dal livello ha un `approve` con firma verificata sul commit attuale. L'autore non può revisionare la propria modifica.

### Cosa sono banale, normale, sensibile?
Livelli di revisione scelti per percorso e tipo di file con `.vaglio/regole.txt` (`glob = livello`). Predefiniti: banale nessun revisore, normale uno qualsiasi, sensibile `claude`. La classificazione è euristica sul nome del percorso e sbaglia verso «sensibile».

### Dove stanno chiavi e dati?
Nel repository, in `.vaglio/`: regole, chiavi pubbliche, modifiche, `audit.log`. La chiave privata sta in `$VAGLIO_HOME/keys/<nome>.key` (predefinito `~/.vaglio/keys`) e non va committata.

### Un nuovo commit invalida le approvazioni?
Sì: ogni approvazione è firmata sul commit esatto; con un nuovo commit va ripetuta.

### Le decisioni sono a prova di manomissione?
Le firme rilevano la manomissione delle decisioni; il registro d'audit solo se si conosce l'ultimo hash atteso (ancoraggio esterno in roadmap). Una chiave pubblica sostituita nel repository sostituisce il revisore.

### Serve git?
Sì, nel `PATH`: Vaglio lo chiama come processo, senza shell.

Non trovi la risposta? Vedi [TROUBLESHOOTING.md](TROUBLESHOOTING.md) per gli errori e le [Discussions](https://github.com/LightYagami28/vaglio/discussions) per il resto.
