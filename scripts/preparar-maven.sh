#!/usr/bin/env bash
# Descarga Maven y las dependencias de un proyecto, con reintentos.
# Maven Central rechaza a veces las ráfagas desde los runners de CI y el job caía en segundos,
# sobre todo cuando un cambio de pom.xml invalida la caché.
# Uso: bash scripts/preparar-maven.sh [carpeta-del-proyecto]
set -u

cd "${1:-.}" || exit 1
chmod +x ./mvnw

reintentar() {
    for intento in 1 2 3 4 5; do
        if "$@"; then return 0; fi
        echo "Intento $intento fallido: $*"
        if [ "$intento" -lt 5 ]; then sleep $((intento * 20)); fi
    done
    return 1
}

reintentar ./mvnw --version --batch-mode || exit 1

# Adelanta las descargas. Si aun así falta algo, el paso de compilación lo pedirá y mostrará el error.
reintentar ./mvnw dependency:go-offline --batch-mode --update-snapshots ||
    echo "::warning::No se pudieron descargar por adelantado todas las dependencias"
