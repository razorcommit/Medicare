#!/bin/sh
# Pengujian otomatis MEDICORE: compile lalu jalankan UjiOtomatis dengan database uji terpisah.
set -e
cd "$(dirname "$0")"
mkdir -p target/classes target/test-classes
find src/main/java -name '*.java' > target/sources.txt
javac -encoding UTF-8 --release 17 -cp 'lib/*' -d target/classes @target/sources.txt
cp -r src/main/resources/. target/classes/
javac -encoding UTF-8 --release 17 -cp 'target/classes:lib/*' -d target/test-classes src/test/java/com/medicare/UjiOtomatis.java
TMPDB=$(mktemp -d)
java -Dmedicore.db="$TMPDB/uji.db" -Dmedicore.data="$TMPDB/uji.dat" -cp 'target/classes:target/test-classes:lib/*' com.medicare.UjiOtomatis
