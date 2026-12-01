$ErrorActionPreference = 'Stop'
$baseUrl = if ($env:API_BASE_URL) { $env:API_BASE_URL } else { 'http://127.0.0.1:8080' }
if (-not $env:API_TOKEN) { throw 'Set API_TOKEN to a JWT returned by http-login.' }
Invoke-WebRequest -Uri "$baseUrl/api/reports/employees/export/excel" -Headers @{ Authorization = "Bearer $env:API_TOKEN" } -OutFile 'employees.xlsx'
