#!/usr/bin/env bash
#
# Server compatibility tests of the app: starts a real Carbure server in Docker (the API
# of a checkout of the server repository, on MariaDB), runs ServerCompatibilityTest
# against it on the JVM, then stops it. See e2e/README.md.
#
#   e2e/run.sh                         the server checkout next to this repository, as it is
#   e2e/run.sh --server-ref v1.14.0    a tag or branch of that checkout (git worktree)
#   e2e/run.sh --server-dir ~/Carbure  another checkout
#   e2e/run.sh --build                 rebuild the image of the server first (carbure:dev)
#   e2e/run.sh --keep                  leave the server running (http://127.0.0.1:8092/api/)
#
# Environment: E2E_PORT (8092),
#              CARBURE_IMAGE (carbure:dev), CARBURE_DB_IMAGE (MariaDB of the server).

set -euo pipefail

APP_DIR="$(cd "$(dirname "$0")/.." && pwd)"
SERVER_DIR="$(cd "$APP_DIR/.." && pwd)/Carbure"
SERVER_REF=""
KEEP=0
BUILD=0
PORT="${E2E_PORT:-8092}"
REPORT="$APP_DIR/app/build/reports/tests/testDebugUnitTest/index.html"

usage() {
    sed -n '3,14p' "$0" | sed 's/^# \{0,1\}//'
    exit "${1:-0}"
}

while [[ $# -gt 0 ]]; do
    case "$1" in
        --server-dir) SERVER_DIR="$2"; shift 2 ;;
        --server-ref) SERVER_REF="$2"; shift 2 ;;
        --build) BUILD=1; shift ;;
        --keep) KEEP=1; shift ;;
        -h|--help) usage ;;
        *) echo "Unknown option: $1" >&2; usage 1 ;;
    esac
done

# Docker Desktop installs its CLI in the app bundle, not always on the PATH
if ! command -v docker >/dev/null 2>&1 && [[ -x /Applications/Docker.app/Contents/Resources/bin/docker ]]; then
    export PATH="/Applications/Docker.app/Contents/Resources/bin:$PATH"
fi
command -v docker >/dev/null 2>&1 || { echo "Docker is required (Docker Desktop)" >&2; exit 1; }
docker info >/dev/null 2>&1 || { echo "Docker is not running: start Docker Desktop" >&2; exit 1; }

# Gradle needs a JDK to start: the one of Android Studio when none is installed
STUDIO_JDK="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
if [[ -z "${JAVA_HOME:-}" ]] && ! /usr/libexec/java_home >/dev/null 2>&1 && [[ -d "$STUDIO_JDK" ]]; then
    export JAVA_HOME="$STUDIO_JDK"
fi

[[ -d "$SERVER_DIR/.git" || -f "$SERVER_DIR/.git" ]] || { echo "No Carbure server checkout in $SERVER_DIR (--server-dir)" >&2; exit 1; }

WORKTREE=""
COMPOSE=(docker compose -f "$APP_DIR/e2e/server/compose.yml")

cleanup() {
    # A server left running keeps serving its sources: its worktree stays too
    [[ $KEEP -eq 1 ]] && return
    "${COMPOSE[@]}" down --volumes >/dev/null 2>&1 || true
    if [[ -n "$WORKTREE" ]]; then
        git -C "$SERVER_DIR" worktree remove --force "$WORKTREE" >/dev/null 2>&1 || true
    fi
}
trap cleanup EXIT

if [[ -n "$SERVER_REF" ]]; then
    WORKTREE="$(mktemp -d "${TMPDIR:-/tmp}/carbure-server.XXXXXX")"
    git -C "$SERVER_DIR" worktree add --detach "$WORKTREE" "$SERVER_REF" >/dev/null
    SERVER_SOURCES="$WORKTREE"
    DESCRIPTION="$SERVER_REF"
else
    SERVER_SOURCES="$SERVER_DIR"
    DESCRIPTION="$(git -C "$SERVER_DIR" describe --tags --always --dirty) ($(git -C "$SERVER_DIR" branch --show-current))"
fi

# The e2e router and data set of the server (since 1.0.2)
if [[ ! -f "$SERVER_SOURCES/tests/e2e/server/router.php" ]]; then
    echo "The server $DESCRIPTION has no e2e router (tests/e2e/server/router.php): it cannot be tested" >&2
    exit 1
fi

# The images of the server, shared with its development stack (./start.sh) instead of
# images of this repository: Carbure (docker/Dockerfile, carbure:dev) and the MariaDB of its
# docker/docker-compose.yml, both of the checkout itself (also with --server-ref: only the
# sources of the API change).
export CARBURE_IMAGE="${CARBURE_IMAGE:-carbure:dev}"
if [[ -z "${CARBURE_DB_IMAGE:-}" ]]; then
    CARBURE_DB_IMAGE="$(sed -n 's/^ *image: *\(mariadb:[^ "]*\).*/\1/p' "$SERVER_DIR/docker/docker-compose.yml" 2>/dev/null | head -n 1)"
fi
export CARBURE_DB_IMAGE="${CARBURE_DB_IMAGE:-mariadb:13}"
if [[ "$CARBURE_IMAGE" == carbure:dev ]] && { [[ $BUILD -eq 1 ]] || ! docker image inspect carbure:dev >/dev/null 2>&1; }; then
    echo "Building the image of the server (carbure:dev, as ./start.sh --build does: a few minutes)"
    docker compose -f "$SERVER_DIR/docker/docker-compose.yml" -f "$SERVER_DIR/docker/docker-compose.dev.yml" \
        build carbure
fi
echo "Images: $CARBURE_IMAGE, $CARBURE_DB_IMAGE"

echo "Server: $DESCRIPTION"
export CARBURE_SERVER_DIR="$SERVER_SOURCES" E2E_PORT="$PORT"
"${COMPOSE[@]}" up --detach --wait --quiet-pull

SERVER_URL="http://127.0.0.1:$PORT/api/"
# The server answers (any HTTP status: the health of some versions fails on the e2e data
# set while the API works, the tests say what is broken)
ANSWERS=0
for _ in $(seq 1 30); do
    [[ "$(curl --silent --output /dev/null --write-out '%{http_code}' "${SERVER_URL}health")" != 000 ]] \
        && { ANSWERS=1; break; }
    sleep 1
done
if [[ $ANSWERS -eq 0 ]]; then
    echo "The server $DESCRIPTION does not answer on ${SERVER_URL}health after 30 s" >&2
    "${COMPOSE[@]}" logs --tail 50 >&2 || true
    exit 1
fi
echo "Server health: $(curl --silent "${SERVER_URL}health" | tr -d '\n ')"

# The version the server checks against its minimum: the last release of the app, as the
# release workflow builds it, instead of the default of a local build
APP_VERSION="$(git -C "$APP_DIR" describe --tags --abbrev=0 --match 'v*' 2>/dev/null | sed 's/^v//')"
VERSION_ARGS=()
[[ -n "$APP_VERSION" ]] && VERSION_ARGS=(-PversionName="$APP_VERSION")
echo "App: ${APP_VERSION:-version of build.gradle.kts}"

STATUS=0
# --rerun: the server changes, not the inputs of the task, so no result from the cache
"$APP_DIR/gradlew" -p "$APP_DIR" :app:testDebugUnitTest \
    --tests 'org.carbure.app.e2e.*' \
    -Pcarbure.e2e.server="$SERVER_URL" \
    ${VERSION_ARGS[@]+"${VERSION_ARGS[@]}"} \
    --rerun --quiet || STATUS=$?

[[ $STATUS -eq 0 ]] && echo "The app is compatible with the server $DESCRIPTION" \
    || echo "Incompatibilities with the server $DESCRIPTION: see $REPORT" >&2
if [[ $KEEP -eq 1 ]]; then
    echo "Server left running on $SERVER_URL (docker compose -f e2e/server/compose.yml down to stop it)"
fi
exit $STATUS
