#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
if [[ -z "${CAREER_DEMO_PASSWORD:-}" ]]; then
  read -r -s -p 'Choose a disposable local demo password: ' CAREER_DEMO_PASSWORD
  printf '\n'
fi
[[ ${#CAREER_DEMO_PASSWORD} -ge 12 ]] || { echo 'Use at least 12 characters.' >&2; exit 1; }
export CAREER_DEMO_PASSWORD
umask 077
if [[ "$(uname)" == Darwin ]]; then
  export JAVA_HOME="$(/usr/libexec/java_home -v 21)"
fi
: "${JAVA_HOME:?Set JAVA_HOME to a JDK 21 installation}"
image=quay.io/keycloak/keycloak:26.8.3@sha256:d4b6ba7b426d96b94d4b47d631d6eaa435c86a4857785491522aec92c51bc222
work="$(mktemp -d)"
container=""
cleanup() {
  if [[ -n "$container" ]]; then docker rm -v "$container" >/dev/null; fi
  rm -rf -- "$work"
}
trap cleanup EXIT
# Extract the official distribution without bind mounts or a published Docker port.
container="$(docker create "$image")"
docker cp "$container:/opt/keycloak" "$work/keycloak"
docker rm -v "$container" >/dev/null
container=""
mkdir -p "$work/keycloak/data/import"
cp -R themes/careerradar "$work/keycloak/themes/"
cp career-local-realm.json "$work/keycloak/data/import/"
"$work/keycloak/bin/kc.sh" start-dev --http-host=127.0.0.1 --http-port=18181 \
  --hostname=http://127.0.0.1:18181 --import-realm
