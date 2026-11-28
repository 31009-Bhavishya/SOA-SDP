
@echo off
setlocal
set "ROOT=%~dp0"

if not defined DB_USERNAME (
  echo Set DB_USERNAME before starting TalentSync services.
  exit /b 1
)
if not defined DB_PASSWORD (
  echo Set DB_PASSWORD before starting TalentSync services.
  exit /b 1
)
if not defined JWT_SECRET (
  echo Set a shared JWT_SECRET of at least 32 bytes before starting services.
  exit /b 1
)

start "EurekaServer1" cmd /k "cd /d "%ROOT%EurekaServer1" && mvn.cmd spring-boot:run"

timeout /t 8 >nul

start "AuthService1" cmd /k "cd /d "%ROOT%AuthService1" && mvn.cmd spring-boot:run"
start "JobService1" cmd /k "cd /d "%ROOT%JobService1" && mvn.cmd spring-boot:run"
start "ApplicationService1" cmd /k "cd /d "%ROOT%ApplicationService1" && mvn.cmd spring-boot:run"
start "RecruitmentService1" cmd /k "cd /d "%ROOT%RecruitmentService1" && mvn.cmd spring-boot:run"
start "ProfileService1" cmd /k "cd /d "%ROOT%ProfileService1" && mvn.cmd spring-boot:run"

timeout /t 10 >nul

start "ApiGateway1" cmd /k "cd /d "%ROOT%ApiGateway1" && mvn.cmd spring-boot:run"
start "TalentSync Frontend" cmd /k "cd /d "%ROOT%frontend" && npm.cmd install && npm.cmd run dev"

echo.
echo Startup commands launched.
pause
