#!/bin/sh
# macOS/Linux equivalent of build.bat + run.bat
[ -d out ] || javac --release 17 -d out $(find src -name "*.java")
java -cp out minendur.MiniEndur "$@"
