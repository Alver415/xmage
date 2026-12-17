#!/bin/sh
# Mage.Gateway: XMage's client protocol over HTTP, for clients that can't use the Java client.
#   ./startGateway.sh                       starts the XMage server beside this folder (../mage-server) and the gateway
#   ./startGateway.sh --server host:port    the gateway alone, in front of a server that is already running
# Further options: --bind address, --port port (default 17180), --origin url; see readme.txt.
# Java 9 and later need java.io opened to XMage's serialization; Java 8 ignores JDK_JAVA_OPTIONS.
export JDK_JAVA_OPTIONS=--add-opens=java.base/java.io=ALL-UNNAMED
cd "`dirname "$0"`"
case " $* " in
  *" --server "*)
    exec java -Xmx256m -Dfile.encoding=UTF-8 -Dsun.jnu.encoding=UTF-8 -cp "lib/*" mage.gateway.standalone.Main "$@" ;;
  *)
    cd ../mage-server
    exec java -Xmx1024m -Dfile.encoding=UTF-8 -Dsun.jnu.encoding=UTF-8 -cp "lib/*:../mage-gateway/lib/*" mage.gateway.standalone.Main --local "$@" ;;
esac
