
@echo off
title TalentSync - Start All Services

set "ROOT=E:\downloads\TalentSync-Microservices-Renamed\TalentSync-Microservices"

echo ==========================================
echo       TALENTSYNC MICROSERVICES
echo ==========================================

if not defined DB_USERNAME echo ERROR: DB_USERNAME is missing
if not defined DB_PASSWORD echo ERROR: DB_PASSWORD is missing
if not defined JWT_SECRET echo ERROR: JWT_SECRET is missing
if not defined MAIL_USERNAME echo ERROR: MAIL_USERNAME is missing
if not defined MAIL_PASSWORD echo ERROR: MAIL_PASSWORD is missing

if not defined DB_PASSWORD goto missing
if not defined JWT_SECRET goto missing
if not defined DB_USERNAME goto missing

echo.
echo Starting Eureka Server...
start "EurekaServer1 - 8761" cmd /k "cd /d "%ROOT%\EurekaServer1" && mvn.cmd spring-boot:run"

timeout /t 20 /nobreak >nul

echo Starting AuthService1...
start "AuthService1 - 8081" cmd /k "cd /d "%ROOT%\AuthService1" && mvn.cmd spring-boot:run"

timeout /t 10 /nobreak >nul

echo Starting JobService1...
start "JobService1 - 8082" cmd /k "cd /d "%ROOT%\JobService1" && mvn.cmd spring-boot:run"

echo Starting ApplicationService1...
start "ApplicationService1 - 8083" cmd /k "cd /d "%ROOT%\ApplicationService1" && mvn.cmd spring-boot:run"

echo Starting RecruitmentService1...
start "RecruitmentService1 - 8084" cmd /k "cd /d "%ROOT%\RecruitmentService1" && mvn.cmd spring-boot:run"

echo Starting ProfileService1...
start "ProfileService1 - 8085" cmd /k "cd /d "%ROOT%\ProfileService1" && mvn.cmd spring-boot:run"

timeout /t 10 /nobreak >nul

echo Starting API Gateway...
start "ApiGateway1 - 8086" cmd /k "cd /d "%ROOT%\ApiGateway1" && mvn.cmd spring-boot:run"

if exist "%ROOT%\frontend\package.json" (
    echo Starting React frontend...
    start "TalentSync Frontend - 5173" cmd /k "cd /d "%ROOT%\frontend" && npm.cmd run dev"
) else if exist "%ROOT%\Frontend\package.json" (
    echo Starting React frontend...
    start "TalentSync Frontend - 5173" cmd /k "cd /d "%ROOT%\Frontend" && npm.cmd run dev"
) else (
    echo Frontend folder not found. Start it separately.
)

echo.
echo Startup commands sent. Check each service window for errors.
goto end

:missing
echo.
echo Required environment variables are missing.
echo Set them in this CMD window before running this file.
pause
exit /b 1

:end
pause
