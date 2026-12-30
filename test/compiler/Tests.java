package compiler;

import java.io.IOException;
import java.nio.file.*;

public final class Tests {
    private static int count;

    private static Machine.Result run(String input) {
        return Machine.run(Compiler.compile(input), 20_000_000);
    }

    private static void expect(String input, String expected) {
        String actual = run(input).value();
        if (!actual.equals(expected))
            throw new AssertionError(input + ": expected " + expected + ", got " + actual);
        count++;
    }

    private static void reject(String input, String message) {
        try {
            Compiler.compile(input);
            throw new AssertionError("accepted " + input);
        } catch (Syntax.Diagnostic e) {
            if (!e.getMessage().contains(message)) throw e;
            count++;
        }
    }

    private static void runtimeError(String input, String message, int line, int column) {
        try {
            Machine.run(Compiler.compile(input), 1000);
            throw new AssertionError("ran " + input);
        } catch (Syntax.Diagnostic e) {
            if (!e.getMessage().contains(message) || e.at.line() != line ||
                    (column > 0 && e.at.column() != column))
                throw new AssertionError(e.at + " " + e.getMessage());
            count++;
        }
    }

    private static void demo(String name, String value, int depth) throws IOException {
        var r = run(Files.readString(Path.of("examples", name + ".txt")));
        if (!r.value().equals(value) || r.maxFrames() != depth) throw new AssertionError(r);
        count++;
    }

    public static void main(String[] args) throws IOException {
        expect("1 + 2 * 3 - 4", "3");
        expect("24 / 4 / 2", "3");
        expect("-(5 + 2) % 3", "-1");
        expect("!false && 1 <= 2 && 4 > 1 && 2 != 1", "true");
        expect("true || false && false", "true");
        expect("false && (1 / 0 == 0)", "false");
        expect("true || (1 / 0 == 0)", "true");
        expect("if 5 >= 6 then 1 / 0 else 123", "123");
        expect("let x = 5; (let x = x * x; x) + x", "30");
        expect("let x = 2; fn f() -> Int = x; let x = 9; f()", "2");
        expect("fn dec(x: Int) -> Int = x - 1; dec(dec(5))", "3");
        expect("fn sub(x: Int,y: Int) -> Int = x-y; 9+sub(5,3)", "11");
        expect("fn f() -> Bool = true; f", "<fn f>");
        expect("fn a(x: Int) -> () -> () -> Int = fn b() -> () -> Int = " +
                "fn c() -> Int = x+x; c; b; a(21)()()", "42");
        expect("fn outer(n: Int) -> Int = fn inner() -> Int = outer(n-1); " +
                "if n == 0 then 7 else inner(); outer(12)", "7");
        expect("fn even(n: Int) -> Bool = n == 0 || (n > 1 && even(n-2)); even(101)", "false");
        expect("fn id(x: Int) -> Int = x; (if true then id else id)(7)", "7");
        expect("fn f(x: Int) -> Int = x+1; 2*f(10)+f(2)", "25");
        expect("let a = 4; // this is ignored\n a < 5", "true");
        reject("let n = n; n", "undefined");
        reject("let x = 1; (let y = x; y) + y", "undefined");
        reject("true + false", "expected Int");
        reject("true && 1", "expected");
        reject("if 1 then 2 else 3", "expected Bool");
        reject("if true then 2 else false", "expected Int");
        reject("fn f() -> Int = false; f()", "expected Int");
        reject("fn f(x: Int) -> Int = x; f()", "expected 1 arguments");
        reject("fn f(x: Int) -> Int = x; f(false)", "expected Int");
        reject("fn f(x: Int, x: Bool) -> Int = 1; 0", "duplicate");
        reject("fn f() -> Int = 1; f == f", "compare functions");
        reject("fn f(g: (Bool) -> Int) -> Int = g(true); " +
                "fn h(n: Int) -> Int = n; f(h)", "expected (Bool) -> Int");
        reject("2(3)", "cannot call");
        reject("let x = 2 x", "expected ';'");
        reject("1 + @", "unexpected character");
        reject("1 2", "expected '<eof>'");
        reject("9223372036854775808", "out of range");
        runtimeError("let x = 0;\n8 / x", "division by zero", 2, 3);
        // Budget exhaustion can occur at any instruction in the recursive call.
        runtimeError("fn loop() -> Int = loop(); loop()", "instruction limit", 1, 0);
        demo("compose", "42", 2);
        demo("factorial", "3628800", 10);
        demo("sum", "500000500000", 1);
        System.out.println(count + " tests passed");
    }
}
