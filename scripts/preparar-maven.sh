#!/usr/bin/env bash
# Prepara Maven en CI. Los runners de GitHub no siempre logran descargar de repo.maven.apache.org,
# así que, si MAVEN_MIRROR está definido, las dependencias se piden a ese espejo.
# La distribución de Maven la redirige el propio wrapper con MVNW_REPOURL y valida su SHA-256.
# Uso: bash scripts/preparar-maven.sh [carpeta-del-proyecto]
set -u

cd "${1:-.}" || exit 1
chmod +x ./mvnw

if [ -n "${MAVEN_MIRROR:-}" ]; then
    mkdir -p "$HOME/.m2"
    cat > "$HOME/.m2/settings.xml" <<XML
<settings>
  <mirrors>
    <mirror><id>espejo-central</id><mirrorOf>central</mirrorOf><url>$MAVEN_MIRROR</url></mirror>
  </mirrors>
</settings>
XML
fi

for intento in 1 2 3; do
    if ./mvnw --version --batch-mode; then exit 0; fi
    echo "Intento $intento fallido al preparar Maven"
    if [ "$intento" -lt 3 ]; then sleep 5; fi
done
exit 1
