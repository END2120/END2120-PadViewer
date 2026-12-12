#!/bin/sh
# Render design previews off-device: tools/preview/run.sh out.png [scale] [skin]
set -e
cd "$(dirname "$0")/../.."
rm -rf build/preview && mkdir -p build/preview
javac -d build/preview app/src/main/java/dev/padviewer/render/*.java tools/preview/*.java
java -Djava.awt.headless=true -cp build/preview Preview "$@"
