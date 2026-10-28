$ErrorActionPreference = 'Stop'
try {
    $tcpInventario = 'HKLM:\SOFTWARE\Microsoft\Microsoft SQL Server\MSSQL17.CIB02SQLSERVER\MSSQLServer\SuperSocketNetLib\Tcp'
    $registroInventario = 'HKEY_LOCAL_MACHINE\SOFTWARE\Microsoft\Microsoft SQL Server\MSSQL17.CIB02SQLSERVER\MSSQLServer\SuperSocketNetLib\Tcp'
    & reg.exe export $registroInventario "$PSScriptRoot\tcp-backup.reg" /y
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo respaldar la configuración TCP.' }
    $loopback = Get-ChildItem $tcpInventario | Get-ItemProperty | Where-Object IpAddress -EQ '127.0.0.1'
    if (-not $loopback) { throw 'No se encontró la dirección loopback.' }
    Set-ItemProperty -LiteralPath $tcpInventario -Name Enabled -Value 1
    Set-ItemProperty -LiteralPath $tcpInventario -Name ListenOnAllIPs -Value 0
    Set-ItemProperty -LiteralPath $loopback.PSPath -Name Enabled -Value 1
    Set-ItemProperty -LiteralPath $loopback.PSPath -Name TcpDynamicPorts -Value ''
    Set-ItemProperty -LiteralPath $loopback.PSPath -Name TcpPort -Value '14330'
    Restart-Service -Name 'MSSQL$CIB02SQLSERVER'
    (Get-Service -Name 'MSSQL$CIB02SQLSERVER').WaitForStatus('Running',[TimeSpan]::FromSeconds(30))
    & sqlcmd -S '.\CIB02SQLSERVER' -E -C -l 15 -b -i "$PSScriptRoot\inventario.sql"
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo crear Inventario.' }
    'OK' | Set-Content "$PSScriptRoot\configuracion-resultado.txt"
} catch {
    $_ | Out-String | Set-Content "$PSScriptRoot\configuracion-resultado.txt"
    exit 1
}
