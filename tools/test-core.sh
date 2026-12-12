#!/bin/sh
# Run the plain-Java unit tests (input parsing/mapping) without Android: tools/test-core.sh
set -e
cd "$(dirname "$0")/.."
CP=/opt/gradle-8.14.3/lib/junit-4.13.2.jar:/opt/gradle-8.14.3/lib/hamcrest-core-1.3.jar
rm -rf build/coretest && mkdir -p build/coretest
javac -d build/coretest -cp $CP app/src/main/java/dev/padviewer/render/*.java app/src/main/java/dev/padviewer/input/*.java app/src/test/java/dev/padviewer/InputCoreTest.java
java -cp build/coretest:$CP org.junit.runner.JUnitCore dev.padviewer.InputCoreTest
