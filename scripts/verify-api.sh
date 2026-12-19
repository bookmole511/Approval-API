#!/bin/bash
# Start the local app if needed, then run the API verification scenarios.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
BASE_URL="${BASE_URL:-http://localhost:8080}"
PID_FILE="$ROOT/.run/verify-api.pid"
LOG_FILE="$ROOT/.run/verify-api.log"
STARTED=0

export JAVA_HOME="$ROOT/.toolchain/jdk"
export PATH="$JAVA_HOME/bin:$ROOT/.toolchain/maven/bin:$PATH"

cleanup() {
    if [[ "$STARTED" -eq 1 && -f "$PID_FILE" ]]; then
        kill "$(cat "$PID_FILE")" 2>/dev/null || true
        rm -f "$PID_FILE"
    fi
}
trap cleanup EXIT

if ! curl -sf "$BASE_URL/api/v1/auth/login" -H 'Content-Type: application/json' -d '{"loginId":"requester-001","password":"password"}' >/dev/null; then
    mkdir -p "$ROOT/.run"
    echo "Starting local app..."
    (cd "$ROOT" && mvn -q -DskipTests package)
    java -jar "$ROOT/target/approval-workflow-api-1.0.0.jar" >"$LOG_FILE" 2>&1 &
    echo $! >"$PID_FILE"
    STARTED=1
    for _ in $(seq 1 40); do
        if curl -sf "$BASE_URL/api/v1/auth/login" -H 'Content-Type: application/json' -d '{"loginId":"requester-001","password":"password"}' >/dev/null; then
            break
        fi
        sleep 1
    done
fi

python3 "$ROOT/scripts/verify-api.py"
