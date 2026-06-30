@echo off
REM Set JAVA_HOME to IntelliJ's bundled JDK
set JAVA_HOME=C:\Program Files\JetBrains\IntelliJ IDEA 2024.3.5\jbr
set PATH=%JAVA_HOME%\bin;%PATH%

REM Display Java version to confirm
java -version

REM Keep window open
cmd /k
