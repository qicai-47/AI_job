@echo off
title AI Service

cd /d "%~dp0Chatbot"

if not exist ".env" (
    echo [ERROR] Chatbot\.env not found.
    echo Copy .env.example to .env and fill in DASHSCOPE_API_KEY and database settings.
    pause
    exit /b 1
)

where python >nul 2>&1
if %errorlevel% neq 0 (
    echo [ERROR] Python not found in PATH. Please activate your conda environment first.
    pause
    exit /b 1
)

echo ========================================
echo    Starting AI Service
echo    URL: http://localhost:5000
echo ========================================
echo.

python -c "import flask, langchain, chromadb, dotenv" >nul 2>&1
if %errorlevel% neq 0 (
    echo [INFO] Installing dependencies...
    python -m pip install -r requirements.txt
)

python ai\api\service.py
pause
