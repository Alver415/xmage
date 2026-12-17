@ECHO OFF
REM Mage.Gateway: XMage's client protocol over HTTP, for clients that can't use the Java client.
REM   startGateway.bat                       starts the XMage server beside this folder (..\mage-server) and the gateway
REM   startGateway.bat --server host:port    the gateway alone, in front of a server that is already running
REM Further options: --bind address, --port port (default 17180), --origin url; see readme.txt.
REM Java 9 and later need java.io opened to XMage's serialization; Java 8 ignores JDK_JAVA_OPTIONS.
set JDK_JAVA_OPTIONS=--add-opens=java.base/java.io=ALL-UNNAMED
set REMOTE=
FOR %%A IN (%*) DO IF "%%~A"=="--server" set REMOTE=1
cd /d "%~dp0"
IF DEFINED REMOTE (
    java -Xmx256m -Dfile.encoding=UTF-8 -Dsun.jnu.encoding=UTF-8 -cp "lib/*" mage.gateway.standalone.Main %*
) ELSE (
    cd ..\mage-server
    java -Xmx1024m -Dfile.encoding=UTF-8 -Dsun.jnu.encoding=UTF-8 -cp "lib/*;../mage-gateway/lib/*" mage.gateway.standalone.Main --local %*
)
