SOURCES := $(wildcard src/compiler/*.java)
TESTS := $(wildcard test/compiler/*.java)
.PHONY: all test demo
all: build/compiler.jar

build/compiler.jar: $(SOURCES) Makefile
	mkdir -p build/classes
	javac --release 17 -Xlint:all -Werror -d build/classes $(SOURCES)
	jar --create --file $@ --main-class compiler.Main -C build/classes .

test: all
	javac --release 17 -Xlint:all -Werror -cp build/compiler.jar -d build/test $(TESTS)
	java -cp build/compiler.jar:build/test compiler.Tests

demo: all
	java -jar build/compiler.jar examples/compose.txt
	java -jar build/compiler.jar --stats examples/sum.txt
