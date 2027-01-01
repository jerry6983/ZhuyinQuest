@echo off
chcp 65001 >nul
cd /d "%~dp0"
title ZhuyinQuest voice
:again
cls
echo.
echo   ZhuyinQuest - Azure TTS
echo.
powershell -NoProfile -Command "Write-Host '  請貼上 Azure 語音的「金鑰 1」（在視窗裡按滑鼠右鍵就會貼上），再按 Enter：' -ForegroundColor Yellow"
echo.
set "KEY="
set /p KEY=  KEY: 
if "%KEY%"=="" goto again
cls
powershell -NoProfile -ExecutionPolicy Bypass -File make_voice.ps1 -Key "%KEY%" -Region eastasia
if errorlevel 1 (
  echo.
  pause
  goto again
)
set "KEY="
timeout /t 20
