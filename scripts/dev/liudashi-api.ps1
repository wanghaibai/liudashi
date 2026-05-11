<#!
  开发者本机 HTTP 联调脚本（非产品内 Agent Tool）。
  用法（在仓库根目录执行）:
    .\scripts\dev\liudashi-api.ps1 health
    .\scripts\dev\liudashi-api.ps1 chat -SessionId "s1" -Message "你们免责声明怎么说？"
    .\scripts\dev\liudashi-api.ps1 facts -MemoryKey "u1"
  环境变量 LIUDASHI_BASE 可覆盖默认 http://127.0.0.1:8081
#>
param(
    [Parameter(Position = 0)]
    [ValidateSet('health', 'chat', 'facts')]
    [string]$Command = 'health',

    [string]$BaseUrl = $env:LIUDASHI_BASE,

    [string]$SessionId = 'cli-session',

    [string]$Message = '',

    [string]$UserId = '',

    [string]$MemoryKey = ''
)

if (-not $BaseUrl -or $BaseUrl -eq '') {
    $BaseUrl = 'http://127.0.0.1:8081'
}
$BaseUrl = $BaseUrl.TrimEnd('/')

function Invoke-JsonGet([string]$Url) {
    $r = Invoke-RestMethod -Uri $Url -Method Get -ContentType 'application/json'
    $r | ConvertTo-Json -Depth 8
}

switch ($Command) {
    'health' {
        Invoke-JsonGet "$BaseUrl/api/health"
    }
    'chat' {
        if (-not $Message) {
            Write-Error 'chat 需要 -Message，例如: -Message "算八字要提供什么？"'
            exit 1
        }
        $body = @{
            sessionId = $SessionId
            message   = $Message
        }
        if ($UserId) { $body.userId = $UserId }
        $json = $body | ConvertTo-Json -Compress
        Invoke-RestMethod -Uri "$BaseUrl/api/chat" -Method Post -Body $json -ContentType 'application/json; charset=utf-8' |
            ConvertTo-Json -Depth 6
    }
    'facts' {
        if (-not $MemoryKey) {
            Write-Error 'facts 需要 -MemoryKey（与 userId 或 sessionId 对齐），且后端需 expose-read-endpoint=true'
            exit 1
        }
        $enc = [uri]::EscapeDataString($MemoryKey)
        Invoke-JsonGet "$BaseUrl/api/long-term/facts?memoryKey=$enc"
    }
}
