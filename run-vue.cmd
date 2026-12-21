@echo off
chcp 65001 >nul
cd /d "%~dp0"

echo [1/3] 检查 Vue 前端依赖...
if not exist "frontend-vue\node_modules" (
  pushd frontend-vue
  call npm install || (popd & pause & exit /b 1)
  popd
)

echo [2/3] 在新窗口启动 Java 后端 (http://127.0.0.1:8787)...
start "Pegasus Java Server" cmd /c "cd /d ""%~dp0"" && if not exist out mkdir out && javac -encoding UTF-8 -cp ""lib/*"" -d out src\*.java && java -cp ""out;lib/*"" fm.Server"

echo [3/3] 启动 Vue 3 前端 (http://127.0.0.1:5173)...
cd /d "%~dp0frontend-vue"
call npm run dev
pause
