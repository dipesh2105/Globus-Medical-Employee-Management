$ErrorActionPreference = 'Stop'
$baseUrl = if ($env:API_BASE_URL) { $env:API_BASE_URL } else { 'http://127.0.0.1:8080' }
if (-not $env:API_TOKEN) { throw 'Set API_TOKEN to a JWT returned by http-login.' }
if (-not $env:EMPLOYEE_ID) { throw 'Set EMPLOYEE_ID to an existing employee ID.' }
$body = '{"name":"Updated Employee","email":"updated.employee@example.com","department":"Engineering","status":"ACTIVE","hireDate":"2026-12-01"}'
Invoke-RestMethod -Uri "$baseUrl/api/employees/$env:EMPLOYEE_ID" -Method Put -Headers @{ Authorization = "Bearer $env:API_TOKEN" } -ContentType 'application/json' -Body $body
