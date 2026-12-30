package compiler;

import java.util.*;
import java.util.function.Supplier;
import static compiler.Syntax.*;

final class Parser {
    private static final Set<String> KEYWORDS = Set.of(
            "fn", "let", "if", "then", "else", "true", "false", "Int", "Bool");
    private final List<Token> tokens;
    private int pos;

    Parser(String source) { tokens = Lexer.scan(source); }
    private Token peek() { return tokens.get(pos); }
    private Token take() { return tokens.get(pos++); }

    private boolean match(String s) {
        if (!peek().text().equals(s)) return false;
        take();
        return true;
    }

    private void expect(String s) {
        if (!match(s)) throw peek().error("expected '" + s + "', found '" + peek().text() + "'");
    }

    private Token identifier() {
        String s = peek().text();
        if (KEYWORDS.contains(s) || !(s.startsWith("_") || Character.isLetter(s.charAt(0))))
            throw peek().error("expected an identifier");
        return take();
    }

    private <T> List<T> list(Supplier<T> item) {
        List<T> result = new ArrayList<>();
        if (!match(")")) {
            do { result.add(item.get()); } while (match(","));
            expect(")");
        }
        return List.copyOf(result);
    }

    private Type type() {
        if (match("Int")) return Primitive.Int;
        if (match("Bool")) return Primitive.Bool;
        if (match("(")) {
            var args = list(this::type);
            expect("->");
            return new Function(args, type());
        }
        throw peek().error("expected a type");
    }

    Expr parse() {
        Expr root = expression();
        expect("<eof>");
        return root;
    }

    private Expr expression() {
        Token start = peek();
        if (match("let")) {
            Token name = identifier();
            expect("=");
            Expr value = expression();
            expect(";");
            return new Let(name, value, expression());
        }
        if (match("fn")) {
            Token name = identifier();
            expect("(");
            List<Param> params = list(() -> {
                Token arg = identifier();
                expect(":");
                return new Param(arg, type());
            });
            expect("->");
            Type result = type();
            expect("=");
            Expr body = expression();
            expect(";");
            return new Def(name, params, result, body, expression());
        }
        if (match("if")) {
            Expr cond = expression();
            expect("then");
            Expr yes = expression();
            expect("else");
            return new If(start, cond, yes, expression());
        }
        return binary(1);
    }

    private static int precedence(String op) {
        return switch (op) {
            case "||" -> 1;
            case "&&" -> 2;
            case "==", "!=" -> 3;
            case "<", ">", "<=", ">=" -> 4;
            case "+", "-" -> 5;
            case "*", "/", "%" -> 6;
            default -> 0;
        };
    }

    private Expr binary(int minimum) {
        Expr left = unary();
        while (precedence(peek().text()) >= minimum) {
            Token op = take();
            left = new Binary(op, left, binary(precedence(op.text()) + 1));
        }
        return left;
    }

    private Expr unary() {
        Token t = peek();
        if (match("!") || match("-")) return new Unary(t, unary());
        Expr expr;
        if (match("(")) {
            expr = expression();
            expect(")");
        } else if (match("true") || match("false")) {
            expr = new Literal(t, t.text().equals("true") ? 1 : 0, Primitive.Bool);
        } else if (Character.isDigit(t.text().charAt(0))) {
            take();
            try {
                expr = new Literal(t, Long.parseLong(t.text()), Primitive.Int);
            } catch (NumberFormatException e) {
                throw t.error("integer literal out of range");
            }
        } else {
            expr = new Name(identifier());
        }
        while (peek().text().equals("(")) expr = new Call(take(), expr, list(this::expression));
        return expr;
    }
}
