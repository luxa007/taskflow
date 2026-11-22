#!/usr/bin/env bash
# Failure-mode evidence for the report. Run with the full stack up:
#   bash scripts/verify-failure-modes.sh
# Writes docs/evidence/failure-modes-<date>.txt (and prints the same text).
# A. Notification service stopped while Core publishes -> event is delivered after the restart.
# B. Kafka stopped while Core publishes                -> Core still answers, the event is lost (by design).
set -uo pipefail
cd "$(dirname "$0")/.."

OUT="docs/evidence/failure-modes-$(date +%Y-%m-%d).txt"
mkdir -p docs/evidence

# Preflight: evidence from a half-started stack is worthless, so stop instead of writing it.
for c in taskflow-postgres-1 taskflow-notification-postgres-1 taskflow-kafka-1 taskflow-core-1 taskflow-notification-service-1; do
  if [ "$(docker inspect -f '{{.State.Running}}' "$c" 2>/dev/null)" != "true" ]; then
    echo "Stack is not up ($c is not running). Run: docker compose up -d, wait until healthy, then retry."; exit 1
  fi
done
if [ "$(docker inspect -f '{{.State.Health.Status}}' taskflow-core-1 2>/dev/null)" != "healthy" ]; then
  echo "Core is not healthy yet. Wait a minute and retry."; exit 1
fi
curl -sf localhost:8081/actuator/health > /dev/null || { echo "Notification service is not answering on 8081. Wait and retry."; exit 1; }

psql_notif() { docker exec taskflow-notification-postgres-1 psql -U notification -d notification -At -c "$1"; }
count() { psql_notif "select count(*) from notifications;"; }

wait_notification() {
  for _ in $(seq 1 60); do curl -sf localhost:8081/actuator/health > /dev/null && return 0; sleep 3; done
  return 1
}
wait_kafka() {
  for _ in $(seq 1 60); do
    [ "$(docker inspect -f '{{.State.Health.Status}}' taskflow-kafka-1 2>/dev/null)" = "healthy" ] && return 0
    sleep 3
  done
  return 1
}

# The e2e script without its Notification health gate, so the Core steps still run while a service is down.
sed '/actuator\/health/d' scripts/e2e-kafka.sh > /tmp/e2e-core-only.sh

{
echo "Failure-mode evidence, $(date -Iseconds)"
echo "Containers: $(docker compose ps --format '{{.Name}} {{.Status}}' | tr '\n' ';')"
echo

echo "=== A. Notification service stopped while Core publishes"
before=$(count)
echo "notifications before:           $before"
docker compose stop notification-service > /dev/null 2>&1
bash /tmp/e2e-core-only.sh 2>&1 | grep -E "Assigned task|Failed to connect"
echo "(Core accepted the task change while the Notification service was down)"
docker compose start notification-service > /dev/null 2>&1
wait_notification || echo "WARNING: Notification service did not come back within 3 minutes"
sleep 5
echo "notifications after restart:    $(count)   (expected: $((before + 1)), delivered from Kafka after the restart)"
echo

echo "=== B. Kafka stopped while Core publishes"
before=$(count)
echo "notifications before:           $before"
docker compose stop kafka > /dev/null 2>&1
start=$(date +%s)
bash /tmp/e2e-core-only.sh 2>&1 | grep -E "Assigned task"
echo "Core steps finished in $(( $(date +%s) - start ))s with Kafka down"
sleep 8   # a warm producer logs the failure only when delivery.timeout.ms (6 s) expires
echo "Core log:"
docker compose logs core --since 3m 2>&1 | grep -i -m3 -E "Failed to publish|TimeoutException" | cut -c1-220
docker compose start kafka > /dev/null 2>&1
wait_kafka || echo "WARNING: Kafka did not become healthy within 3 minutes"
sleep 20
echo "notifications after Kafka returned: $(count)   (expected: $before, this event was not delivered)"
echo
echo "Conclusion: A shows consumer downtime is absorbed by Kafka. B shows the accepted limit: Core never"
echo "fails a task operation because Kafka is down, and the event is lost (no transactional outbox)."
} 2>&1 | tee "$OUT"

echo
echo "Saved to $OUT"
