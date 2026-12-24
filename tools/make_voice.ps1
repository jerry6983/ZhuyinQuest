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

$done = 0; $skip = 0; $fail = 0; $i = 0
foreach ($l in $lines) {
    $i++
    $file = Join-Path $out ($l.key + ".mp3")
    if ((Test-Path $file) -and -not $Force) { $skip++; continue }
    $text = [System.Security.SecurityElement]::Escape($l.tts)
    $ssml = "<speak version='1.0' xml:lang='zh-TW' xmlns='http://www.w3.org/2001/10/synthesis'>" +
            "<voice name='$Voice'><prosody rate='$Rate' pitch='+5%'>$text</prosody></voice></speak>"
    $body = [System.Text.Encoding]::UTF8.GetBytes($ssml)
    $ok = $false
    for ($try = 1; $try -le 3 -and -not $ok; $try++) {
        try {
            Invoke-WebRequest -Uri $url -Method Post -Headers $headers -ContentType "application/ssml+xml; charset=utf-8" `
                -Body $body -OutFile $file -UseBasicParsing -UserAgent "ZhuyinQuest" | Out-Null
            $ok = $true
        } catch {
            $code = $_.Exception.Response.StatusCode.value__
            if ($code -eq 401) { Write-Host "金鑰或區域錯誤（401），請檢查 -Key 和 -Region" -ForegroundColor Red; exit 1 }
            Start-Sleep -Seconds (2 * $try)
        }
    }
    if ($ok) { $done++ } else { $fail++; Write-Host "失敗：$($l.tts)" -ForegroundColor Yellow }
    Write-Progress -Activity "產生語音" -Status "$i / $($lines.Count)" -PercentComplete ($i * 100 / $lines.Count)
    Start-Sleep -Milliseconds 150   # 免費方案每秒有次數限制
}

Write-Host ""
Write-Host "完成！新產生 $done 個，已存在略過 $skip 個，失敗 $fail 個。" -ForegroundColor Green
Write-Host "回到 Android Studio 按 Run，老師就會用 $Voice 的聲音說話。"
