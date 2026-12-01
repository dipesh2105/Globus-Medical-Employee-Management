$ErrorActionPreference = 'Stop'
$baseUrl = if ($env:API_BASE_URL) { $env:API_BASE_URL } else { 'http://127.0.0.1:8080' }
Invoke-RestMethod -Uri "$baseUrl/api/auth/login" -Method Post -ContentType 'application/json' -Body '{"username":"av.chen","password":"password123"}'
