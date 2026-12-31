# Functional Language Compiler

A Java compiler and stack-based virtual machine for a small, statically typed
functional language. The language supports integers, booleans, immutable
bindings, conditionals, recursion, and first-class functions.

The compiler resolves names, checks types, and emits bytecode. The virtual
machine executes the bytecode and handles tail calls without growing the call stack.

## Example

```text
fn shift(n: Int) -> (Int) -> Int =
    fn add(x: Int) -> Int = x + n;
    add;

let plusTen = shift(10);
plusTen(32)
```

The returned function captures `n`, so `plusTen(32)` evaluates to `42` even
after `shift` returns.

## Build and run

Requires JDK 17 or later and Make.

```sh
make
java -jar build/compiler.jar examples/compose.txt
make test
```

Use `--check` to print the result type, `--dump` to inspect the bytecode,
or `--stats` to report the instruction count and peak call depth.
