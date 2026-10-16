# Vaglio

Sistema di revisione del codice proprietario di Light, ispirato ai **principi** di
Antique, lo strumento di revisione che Anthropic ha costruito insieme a Scion
(<https://www.anthropic.com/engineering/redesigning-source-control>). Codice tutto
nostro, senza librerie di terzi, per Windows, Linux e macOS.

Prodotto **indipendente** da Trama (`E:\repo\trama`): ci parla tramite API e può
funzionare anche con git durante la transizione. Serve tutti i progetti di Light.

Stato: progetto. Nessun codice ancora.

## A cosa serve
Far lavorare insieme **due IA** e una persona:

| Chi | Ruolo in Vaglio |
|---|---|
| Light | decide le priorità, approva ciò che vuole vedere, ha l'ultima parola |
| Claude | architetto e revisore finale; integra su `main` dopo test e revisione |
| IA locale | lavora sempre; le sue modifiche entrano nella coda di revisione, mai direttamente su `main` |

## Approvazione semantica
Vaglio capisce **che tipo di modifica** ha davanti e chiede la revisione giusta:

- **banale**: commenti, documentazione, formattazione, rinomine senza effetti → bastano i test;
- **normale**: logica circoscritta e coperta da test → revisione rapida;
- **sensibile**: sicurezza, crittografia, permessi, formati di dati, rete,
  generatore del mondo, migrazioni → revisione attenta di Claude e, se Light lo
  vuole, anche sua.

Le regole sono scritte per cartella e per tipo di file, versionate insieme al codice.

## Funzioni
- Code di revisione per persona e per IA, con priorità.
- Differenze leggibili, anche semantiche (cosa cambia nel comportamento, non solo nelle righe).
- Commenti, richieste di modifica, approvazioni firmate.
- Collegamento con i test della CI e con le metriche (prestazioni, realismo del mondo).
- Stato della modifica interrogabile via API ("quando è entrata", "chi l'ha approvata"),
  così gli altri strumenti non devono scorrere la storia.
- Registro d'audit immutabile di ogni decisione (utile per NIS2 e CRA).
- Interfaccia web e riga di comando nostre.

## Collegamenti
- **Trama**: legge changeset e differenze, comunica alla coda d'integrazione cosa è
  approvato.
- **Officina** (in futuro, il GitHub nostro): Vaglio ne diventa la sezione di revisione.
- **Memoria del progetto**: ogni revisione resta collegata a decisioni e motivazioni.

## Moduli previsti
`vaglio-modello` (modifiche, revisioni, approvazioni), `vaglio-regole` (classificazione
semantica e politiche per cartella), `vaglio-server` (API e code), `vaglio-web`
(interfaccia), `vaglio-cli`, `vaglio-ponte-git` (revisione su repository git durante
la transizione), `vaglio-audit`.

Licenza: proprietaria, tutti i diritti riservati a Light.
