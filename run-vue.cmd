@'
@echo off
cd /d "%~dp0"

echo [1/3] Checking Vue dependencies...
if not exist "frontend-vue\node_modules" (
  pushd frontend-vue
  call npm install || (popd & pause & exit /b 1)
  popd
)

echo [2/3] Starting Java backend in new window (http://127.0.0.1:8787)...
start "Pegasus Java Server" cmd /k run.cmd

echo [3/3] Starting Vue 3 frontend (http://127.0.0.1:5173)...
cd /d "%~dp0frontend-vue"
call npm run dev
pause
'@ | Set-Content -Path .\run-vue.cmd -Encoding Ascii
