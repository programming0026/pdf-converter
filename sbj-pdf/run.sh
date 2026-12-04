#!/bin/sh

set -e
java -version
NOW=$(date +"%Y-%m-%d %H:%M:%S %Z")
NETTY_TMP=-Dio.netty.native.workdir=/tmp
SECURITY_OPT=-Djava.security.egd=file:/dev/./urandom

echo
echo "TZ            <$TZ>"
echo "NOW           <$NOW>"
echo "NETTY_TMP     <$NETTY_TMP>"
echo "SECURITY_OPT  <$SECURITY_OPT>"
echo "MAX_RAM_PCT   <${MAX_RAM_PERCENTAGE:-50}>"
echo "JAVA_OPTS     <$JAVA_OPTS>"
echo

MEMORY_OPT="-XX:MaxRAMPercentage=${MAX_RAM_PERCENTAGE:-50}"

exec java $SECURITY_OPT $NETTY_TMP $MEMORY_OPT $JAVA_OPTS -jar /workspace/app.jar
