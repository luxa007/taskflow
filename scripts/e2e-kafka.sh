#!/usr/bin/env bash
# End-to-end check: Core (8080, profile dev,kafka) -> Kafka -> Notification service (8081)
set -uo pipefail
CORE=${CORE:-http://localhost:8080}
NOTIF=${NOTIF:-http://localhost:8081}
ADMIN_PASSWORD=${ADMIN_PASSWORD:-$(grep "^ADMIN_PASSWORD=" .env | cut -d= -f2)}
N=$RANDOM

api() {  # method path token [json-body]
  local args=(-sS -X "$1" "$CORE$2" -H "Content-Type: application/json")
  [ -n "${3:-}" ] && args+=(-H "Authorization: Bearer $3")
  [ -n "${4:-}" ] && args+=(-d "$4")
  curl "${args[@]}"
}
field() { python3 -c "import sys,json; print(json.load(sys.stdin)['$1'])"; }

echo "Notification service health:"
curl -sS "$NOTIF/actuator/health" || { echo; echo "Notification service is not reachable on 8081"; exit 1; }
echo

ADMIN=$(api POST /api/auth/login "" '{"email":"admin@taskflow.dev","password":"'"$ADMIN_PASSWORD"'"}' | field token) \
  || { echo "Admin login failed: is Core running on 8080 (dev profile)?"; exit 1; }

MGR_EMAIL="manager$N@taskflow.dev"; EMP_EMAIL="employee$N@taskflow.dev"
api POST /api/users "$ADMIN" "{\"email\":\"$MGR_EMAIL\",\"password\":\"pass1234\",\"fullName\":\"Manager $N\",\"role\":\"PROJECT_MANAGER\"}" > /dev/null
MANAGER=$(api POST /api/auth/login "" "{\"email\":\"$MGR_EMAIL\",\"password\":\"pass1234\"}" | field token)
EMP_JSON=$(api POST /api/auth/register "" "{\"email\":\"$EMP_EMAIL\",\"password\":\"pass1234\",\"fullName\":\"Employee $N\"}")
EMPLOYEE=$(echo "$EMP_JSON" | field token)
EMP_ID=$(echo "$EMP_JSON" | field userId)
PROJECT=$(api POST /api/projects "$MANAGER" '{"name":"E2E demo","description":"kafka check"}' | field id)
api POST "/api/projects/$PROJECT/members/$EMP_ID" "$MANAGER" > /dev/null
TASK=$(api POST /api/tasks "$MANAGER" "{\"projectId\":$PROJECT,\"title\":\"E2E task $N\",\"priority\":\"HIGH\"}" | field id)
api POST "/api/tasks/$TASK/assign/$EMP_ID" "$MANAGER" > /dev/null

echo "Assigned task $TASK to employee $EMP_ID. Waiting for Kafka..."
sleep 4
echo "Employee's notifications from the Notification service (8081):"
curl -sS "$NOTIF/api/notifications" -H "Authorization: Bearer $EMPLOYEE"
echo
