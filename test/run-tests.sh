#!/bin/sh
# Tests of the scale protocol and the weigh-in rules, no phone or scale needed. Set OPENWITHINGS to a clone of
# github.com/totruok/openwithings to also compare our messages with the ones its code makes.
set -e
cd "$(dirname "$0")/.."
rm -rf build/test && mkdir -p build/test
APP=android/src/com/scalesync/app
javac -encoding UTF-8 -d build/test $APP/protocol/*.java $APP/weighins/*.java $APP/storage/Vault.java test/*.java
EXPECTED=
if [ -n "$OPENWITHINGS" ]; then EXPECTED=$(PYTHONPATH="$OPENWITHINGS/tools:test/stub" python3 test/expected.py); fi
java -cp build/test com.scalesync.app.protocol.ConversationTest $EXPECTED
java -cp build/test com.scalesync.app.weighins.RulesTest
java -cp build/test com.scalesync.app.storage.VaultTest
