#!/usr/bin/env bash
# Copyright (c) 2026 Light (Alessandro Maule). Tutti i diritti riservati. Software proprietario.
# Uso: ./build.sh [build|test|clean]   (solo JDK, nessuna dipendenza)
set -Eeuo pipefail
cd "$(dirname "$0")"
case "${1:-build}" in
  clean) rm -rf out ;;
  build|test)
    rm -rf out
    mkdir -p out/main out/test
    mapfile -t MAIN_SRC < <(find src/main/java -name '*.java')
    javac -Xlint:all -Werror --release 25 -d out/main "${MAIN_SRC[@]}"
    printf 'Main-Class: vaglio.Main\n' > out/manifest.txt
    jar --create --file out/vaglio.jar --manifest out/manifest.txt -C out/main .
    if [ "${1:-build}" = test ]; then
      mapfile -t TEST_SRC < <(find src/test/java -name '*.java')
      javac -Xlint:all -Werror --release 25 -cp out/main -d out/test "${TEST_SRC[@]}"
      case "$(uname -s)" in MINGW*|MSYS*|CYGWIN*) SEP=";" ;; *) SEP=":" ;; esac
      java -cp "out/main${SEP}out/test" vaglio.TestMain
    fi ;;
  *) echo "uso: $0 [build|test|clean]" >&2; exit 2 ;;
esac
