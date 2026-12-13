param(
    [int]$Porta = 5000
)

$isAdmin = ([Security.Principal.WindowsPrincipal] [Security.Principal.WindowsIdentity]::GetCurrent()).IsInRole(
    [Security.Principal.WindowsBuiltInRole]::Administrator
)

if (-not $isAdmin) {
    Write-Host "[!] Solicitando permissao de Administrador para liberar a porta TCP $Porta..." -ForegroundColor Yellow
    $argList = "-ExecutionPolicy Bypass -File `"$PSCommandPath`" -Porta $Porta"
    Start-Process powershell -Verb RunAs -ArgumentList $argList -Wait
    exit $LASTEXITCODE
}

$ruleName = "AvaliacaoParalela_TCP_$Porta"
Remove-NetFirewallRule -DisplayName $ruleName -ErrorAction SilentlyContinue | Out-Null

New-NetFirewallRule `
    -DisplayName $ruleName `
    -Direction Inbound `
    -Protocol TCP `
    -LocalPort $Porta `
    -Action Allow `
    -Profile Any | Out-Null

Write-Host "[ok] Porta TCP $Porta liberada no Firewall do Windows (perfis: Domain, Private, Public)." -ForegroundColor Green
Write-Host ""
Write-Host "IPs IPv4 ativos neste PC (use um deles no Trabalhador):" -ForegroundColor Cyan
Get-NetIPAddress -AddressFamily IPv4 |
    Where-Object { $_.IPAddress -ne "127.0.0.1" -and $_.PrefixOrigin -ne "WellKnown" } |
    Select-Object InterfaceAlias, IPAddress |
    Format-Table -AutoSize
