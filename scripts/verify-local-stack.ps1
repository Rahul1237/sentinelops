$ErrorActionPreference = "Stop"

Write-Host "Checking container health"
docker compose ps

$schemas = @(
    "orders", "payments", "inventory", "notifications",
    "monitoring", "telemetry", "incidents", "recovery", "oncall"
)

Write-Host "Checking PostgreSQL schemas"
$listed = ((docker compose exec -T postgres psql -U postgres -d sentinelops -At -c "SELECT nspname FROM pg_namespace WHERE nspname NOT LIKE 'pg_%' AND nspname <> 'information_schema' ORDER BY 1") | Out-String) -split "\r?\n" | ForEach-Object { $_.Trim() }
foreach ($schema in $schemas) {
    if ($listed -notcontains $schema) {
        throw "Missing schema: $schema"
    }
}

Write-Host "Checking Redis"
$pong = docker compose exec -T redis redis-cli --no-auth-warning -a redis_local_dev ping
if ($pong.Trim() -ne "PONG") {
    throw "Redis did not respond PONG"
}

Write-Host "Checking Kafka topics"
$topics = ((docker compose exec -T kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:19092 --list) | Out-String) -split "\r?\n" | ForEach-Object { $_.Trim() }
$expected = Get-Content "infrastructure/docker/kafka/topics.txt" |
    ForEach-Object { $_.Trim() } |
    Where-Object { $_ -and -not $_.StartsWith("#") } |
    ForEach-Object { ($_ -split "\s+")[0] }

foreach ($topic in $expected) {
    if ($topics -notcontains $topic) {
        throw "Missing topic: $topic"
    }
}

Write-Host "Local stack is ready"
