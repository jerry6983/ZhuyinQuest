# 注音國字大冒險 — 用 Azure 台灣女聲預先產生所有語音
#
# 用法（在 PowerShell 裡）：
#   cd C:\AndroidProjects\ZhuyinQuest\tools
#   powershell -ExecutionPolicy Bypass -File make_voice.ps1 -Key 你的金鑰 -Region eastasia
#
# 可選參數：
#   -Voice zh-TW-HsiaoYuNeural   改用曉雨（預設曉臻 zh-TW-HsiaoChenNeural）
#   -Rate  -10%                  說話速度（預設慢 10%，比較適合小朋友）
#   -Force                       全部重新產生（預設只補沒有的檔案）
#
# 產生的 mp3 會放在 app\src\main\assets\voice\，重新 Run APP 就會自動改用這些音檔。

param(
    [Parameter(Mandatory = $true)][string]$Key,
    [string]$Region = "eastasia",
    [string]$Voice = "zh-TW-HsiaoChenNeural",
    [string]$Rate = "-10%",
    [switch]$Force
)

$ErrorActionPreference = "Stop"
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
$here = Split-Path -Parent $MyInvocation.MyCommand.Path
$out = Join-Path $here "..\app\src\main\assets\voice"
New-Item -ItemType Directory -Force -Path $out | Out-Null

$lines = Get-Content -Raw -Encoding UTF8 (Join-Path $here "voice_lines.json") | ConvertFrom-Json
$url = "https://$Region.tts.speech.microsoft.com/cognitiveservices/v1"
$headers = @{
    "Ocp-Apim-Subscription-Key" = $Key
    "X-Microsoft-OutputFormat"  = "audio-24khz-48kbitrate-mono-mp3"
}

# 免費方案一分鐘大約只能做 20 句，被限制時會自動等一下再試，做完為止
$new = @(); $skip = 0; $todo = @()
foreach ($l in $lines) {
    if ((Test-Path (Join-Path $out ($l.key + ".mp3"))) -and -not $Force) { $skip++ } else { $todo += $l }
}
Write-Host "要錄 $($todo.Count) 句，已經有 $skip 句。"
$n = 0
for ($round = 1; $round -le 4 -and $todo.Count -gt 0; $round++) {
    $again = @()
    foreach ($l in $todo) {
        $file = Join-Path $out ($l.key + ".mp3"); $part = $file + ".part"
        $text = [System.Security.SecurityElement]::Escape($l.tts)
        $ssml = "<speak version='1.0' xml:lang='zh-TW' xmlns='http://www.w3.org/2001/10/synthesis'>" +
                "<voice name='$Voice'><prosody rate='$Rate' pitch='+5%'>$text</prosody></voice></speak>"
        $body = [System.Text.Encoding]::UTF8.GetBytes($ssml)
        $ok = $false
        for ($try = 1; $try -le 8 -and -not $ok; $try++) {
            try {
                Invoke-WebRequest -Uri $url -Method Post -Headers $headers -ContentType "application/ssml+xml; charset=utf-8" `
                    -Body $body -OutFile $part -UseBasicParsing -UserAgent "ZhuyinQuest" | Out-Null
                if ((Get-Item $part).Length -gt 500) { Move-Item -Force $part $file; $ok = $true }
            } catch {
                $code = 0; if ($_.Exception.Response) { $code = $_.Exception.Response.StatusCode.value__ }
                if ($code -eq 401) { Write-Host "金鑰或區域錯誤（401），請檢查 -Key 和 -Region" -ForegroundColor Red; exit 1 }
                if ($code -eq 429) { Start-Sleep -Seconds 8 } else { Start-Sleep -Seconds (2 * $try) }
            }
        }
        if ($ok) { $new += $file; $n++ } else { $again += $l }
        if ($n % 20 -eq 0) { Write-Host "已錄 $n 句，剩 $($lines.Count - $skip - $n) 句"; Set-Content -Path (Join-Path $here "voice_progress.txt") -Value "$n / $($lines.Count - $skip)" }
        Start-Sleep -Milliseconds 150
    }
    $todo = $again
}

# 新錄的檔案打包成一個 zip，方便帶走
if ($new.Count -gt 0) {
    $tmp = Join-Path $env:TEMP "zhuyin_voice_new"; Remove-Item -Recurse -Force $tmp -ErrorAction SilentlyContinue; New-Item -ItemType Directory $tmp | Out-Null
    foreach ($f in $new) { Copy-Item $f $tmp }
    $zip = Join-Path $here "voice_new.zip"; Remove-Item -Force $zip -ErrorAction SilentlyContinue
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    [System.IO.Compression.ZipFile]::CreateFromDirectory($tmp, $zip)
    Remove-Item -Recurse -Force $tmp
}
Set-Content -Path (Join-Path $here "voice_progress.txt") -Value "DONE $n / $($lines.Count - $skip) fail $($todo.Count)"
Write-Host "完成！新錄 $n 句，原本就有 $skip 句，失敗 $($todo.Count) 句。" -ForegroundColor Green
