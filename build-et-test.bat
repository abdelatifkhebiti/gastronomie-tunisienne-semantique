@echo off
cd /d "%~dp0"
echo ==== %date% %time% > build.log
where java >> build.log 2>&1
java -version >> build.log 2>&1
where mvn >> build.log 2>&1
set MVN=mvn
where mvn >nul 2>&1 || (
  for /d %%D in ("C:\Program Files\JetBrains\*") do if exist "%%D\plugins\maven\lib\maven3\bin\mvn.cmd" set "MVN=%%D\plugins\maven\lib\maven3\bin\mvn.cmd"
  for /d %%D in ("%USERPROFILE%\.m2\wrapper\dists\*") do for /d %%E in ("%%D\*") do for /d %%F in ("%%E\*") do if exist "%%F\bin\mvn.cmd" set "MVN=%%F\bin\mvn.cmd"
  for /d %%D in ("C:\Program Files\apache-maven*" "C:\apache-maven*" "%USERPROFILE%\apache-maven*") do if exist "%%D\bin\mvn.cmd" set "MVN=%%D\bin\mvn.cmd"
)
echo MVN=%MVN% >> build.log
call "%MVN%" -B test >> build.log 2>&1
echo EXIT=%ERRORLEVEL% >> build.log
