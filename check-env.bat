@echo off
chcp 65001 >nul
setlocal
cd /d "%~dp0"
set "MAVEN_OPTS=-Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8"

echo [1/2] Compiling project...
call mvn -q -DskipTests compile
if errorlevel 1 (
    echo.
    echo Compile failed. Check JAVA_HOME and run: mvn -version
    pause
    exit /b 1
)

echo [2/2] Running environment check...
call mvn -q exec:java -Dexec.mainClass=cn.edu.course.im.EnvironmentCheck
if errorlevel 1 (
    echo.
    echo Environment check failed. Copy the output above when asking for help.
    pause
    exit /b 1
)

echo.
pause
endlocal
