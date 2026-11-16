# Avvisi sui componenti di terzi

Vaglio non incorpora librerie di terzi: il codice usa solo la libreria standard del JDK
(OpenJDK, licenza GPLv2 con Classpath Exception; Temurin 25 per lo sviluppo e per la CI).
Nessun pacchetto Maven, Gradle, npm o simili: non c'è nulla da inventariare oltre al JDK.

## Strumenti di CI (non distribuiti con il programma)

Elenco ricavato da `.github/workflows/`:

| Componente | Uso | Licenza |
|---|---|---|
| actions/checkout | scarica il codice in CI | MIT |
| actions/setup-java | installa il JDK in CI | MIT |
| SonarSource/sonarqube-scan-action | analisi SonarQube Cloud | LGPL-3.0 |
| JaCoCo 0.8.16 | misura della copertura in CI, scaricato con checksum | EPL-2.0 |
| actions/labeler | etichette automatiche sulle PR | MIT |
| EndBug/label-sync | sincronizza `.github/labels.yml` | MIT |

Le versioni esatte (SHA) sono fissate nei file dei workflow.
