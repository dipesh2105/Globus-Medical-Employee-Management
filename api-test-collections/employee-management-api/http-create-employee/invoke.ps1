$ErrorActionPreference = 'Stop'
$baseUrl = if ($env:API_BASE_URL) { $env:API_BASE_URL } else { 'http://127.0.0.1:8080' }
if (-not $env:API_TOKEN) { throw 'Set API_TOKEN to a JWT returned by http-login.' }
$body = '{"name":"Test Employee","email":"test.employee@example.com","department":"Engineering","status":"ACTIVE","hireDate":"2026-12-01"}'
Invoke-RestMethod -Uri "$baseUrl/api/employees" -Method Post -Headers @{ Authorization = "Bearer $env:API_TOKEN" } -ContentType 'application/json' -Body $body
