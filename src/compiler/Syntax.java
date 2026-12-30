package compiler;

import java.util.List;
import java.util.stream.Collectors;

final class Syntax {
    record Token(String text, int line, int column) implements java.io.Serializable {
        Diagnostic error(String message) {
            return new Diagnostic(this, message);
        }
    }

    static final class Diagnostic extends RuntimeException {
        private static final long serialVersionUID = 1;
        final Token at;

        Diagnostic(Token at, String message) {
            super(message);
            this.at = at;
        }
    }

    sealed interface Type permits Primitive, Function {}
    enum Primitive implements Type { Int, Bool }
    record Function(List<Type> params, Type result) implements Type {
        @Override public String toString() {
            return params.stream().map(Object::toString)
                    .collect(Collectors.joining(", ", "(", ") -> ")) + result;
        }
    }

    record Param(Token name, Type type) {}
    sealed interface Expr permits Literal, Name, Unary, Binary, Let, Def, If, Call {
        Token at();
    }
    record Literal(Token at, long value, Primitive type) implements Expr {}
    record Name(Token at) implements Expr {}
    record Unary(Token at, Expr operand) implements Expr {}
    record Binary(Token at, Expr left, Expr right) implements Expr {}
    record Let(Token at, Expr value, Expr rest) implements Expr {}
    record Def(Token at, List<Param> params, Type result, Expr body, Expr rest) implements Expr {}
    record If(Token at, Expr condition, Expr yes, Expr no) implements Expr {}
    record Call(Token at, Expr target, List<Expr> args) implements Expr {}
}
