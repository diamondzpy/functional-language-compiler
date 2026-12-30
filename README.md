# Functional Language Compiler

This is a small, statically typed functional language. Its Java compiler emits
instructions for a custom stack VM. The implementation includes first-class
functions, lexical closures, direct recursion, and tail calls.

```text
fn shift(n: Int) -> (Int) -> Int =
    fn add(x: Int) -> Int = x + n;
    add;

let plusTen = shift(10);
plusTen(32)
```

This returns `42`. When `shift` returns, the closure for `add` keeps the
value of `n` without keeping the entire call frame.

## Run

Use a JDK (17 or newer) and Make on macOS or Linux. Only the Java standard library is required.

```sh
make test
make demo
java -jar build/compiler.jar examples/compose.txt
java -jar build/compiler.jar --check examples/compose.txt
java -jar build/compiler.jar --dump examples/compose.txt
java -jar build/compiler.jar --stats examples/sum.txt
```

The default command prints the program result. `--check` prints its static
type and `--dump` disassembles the compiled program, both without executing it.
`--stats` also writes the instruction count and peak live VM frame count to
standard error. Diagnostics include the source location and a caret.

## A measurable difference between calls

| Example | Result | Peak live VM frames |
| --- | ---: | ---: |
| [Composition](examples/compose.txt) | 42 | 2 |
| [Factorial of 10](examples/factorial.txt) | 3628800 | 10 |
| [Sum from 1 to 1,000,000](examples/sum.txt) | 500000500000 | 1 |

Each factorial call must wait to multiply the result. In the sum example
the accumulator already includes the current number. The VM replaces the
active frame on a tail call, so the return stack stays bounded. The VM still
allocates objects on each call. The table measures call depth, not heap usage.
The [test suite](test/compiler/Tests.java) checks the results and frame counts.

## How it works

1. [Lexer](src/compiler/Lexer.java) records token positions. [Parser](src/compiler/Parser.java)
   uses recursive descent and precedence climbing to build a [syntax tree](src/compiler/Syntax.java).
2. [Compiler](src/compiler/Compiler.java) resolves names to slots, checks types and
   emits [bytecode](src/compiler/Bytecode.java) in one traversal. It patches forward
   branches once their destinations are known. Short-circuit operators lower
   to conditional branches.
3. [Machine](src/compiler/Machine.java) executes instructions in a loop with a
   shared operand stack and a separate deque of suspended frames.
   The compiler keeps the program in memory. There is no serialized bytecode file.

In the disassembly of `compose.txt`, find the inner `add` function:

```text
capture 0 <- local 1
LOCAL      1
CAPTURE    0
ADD
RETURN
```

The capture descriptor refers to slot 1 in **shift** (its parameter `n`).
The instruction `LOCAL 1` reads slot 1 in **add** (its parameter `x`).
Slot 0 always holds the currently executing closure, which supports recursion.
A nested function can also inherit a capture from its parent. All bindings are
immutable, so capturing a value requires no shared mutable cell.

## Language reference

A file contains one expression. A declaration ends in a semicolon and scopes
over the remaining expression. The final result has no trailing semicolon.

```text
expr   ::= "let" name "=" expr ";" expr
         | "fn" name "(" params? ")" "->" type "=" expr ";" expr
         | "if" expr "then" expr "else" expr
         | binary expression
params ::= name ":" type ("," name ":" type)*
type   ::= "Int" | "Bool" | "(" (type ("," type)*)? ")" "->" type
```

- Values include integers, `true`, `false`, and functions. Use `//` for comments.
- Highest to lowest precedence: calls, unary `-` and `!`, then `* / %`,
  `+ -`, `< <= > >=`, `== !=`, `&&`, `||`. Binary operators associate left.
  Use parentheses to embed declarations or conditionals inside arithmetic.
- Integers follow Java signed 64-bit arithmetic, including wraparound.
  Literal magnitudes must fit a positive signed long or be zero.
  Division truncates toward zero. Division and remainder by zero raise errors.
- Function parameter and result types are explicit. Let bindings infer their
  type. Both branches must have the same type. Function equality is unsupported.
- Functions can call themselves and earlier bindings. There are no forward
  declarations, mutual recursion, mutable variables, or I/O primitives.
- The CLI limits execution to 50 million instructions. Deeply nested syntax
  and large non-tail recursion can exhaust resources. Run trusted input only.

## Background

An independent implementation inspired by compiler coursework at Waterloo,
built with AI assistance. The grammar, VM, examples and tests were written
for this repository. It contains no course starter code or assignment solutions.
