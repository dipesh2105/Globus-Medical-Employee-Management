$ErrorActionPreference = 'Stop'
$baseUrl = if ($env:API_BASE_URL) { $env:API_BASE_URL } else { 'http://127.0.0.1:8080' }
if (-not $env:API_TOKEN) { throw 'Set API_TOKEN to a JWT returned by http-login.' }
if (-not $env:EMPLOYEE_ID) { throw 'Set EMPLOYEE_ID to an existing employee ID.' }
Invoke-RestMethod -Uri "$baseUrl/api/employees/$env:EMPLOYEE_ID" -Method Delete -Headers @{ Authorization = "Bearer $env:API_TOKEN" }
