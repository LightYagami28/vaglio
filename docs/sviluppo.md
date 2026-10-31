# Sviluppo

- Requisiti: JDK 25, git. Nessun altro strumento.
- Build e test: `./build.sh test` oppure `./build.ps1 test` (compilazione con `-Xlint:all -Werror`).
- Test: harness nostro in `src/test/java/vaglio/TestMain.java`; ogni metodo statico `t_*` e un
  test. I test creano repository git temporanei (hook e firma disattivati solo li) e usano la
  proprieta di sistema `vaglio.home` per le chiavi.
- Stile: messaggi in italiano, intestazione di copyright in ogni file, nessuna libreria di terzi.
- Commit firmati; PR con check verdi (vedi CONTRIBUTING.md).
