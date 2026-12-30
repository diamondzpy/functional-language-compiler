package compiler;

import java.util.*;
import static compiler.Syntax.*;
import static compiler.Syntax.Primitive.*;
import static compiler.Bytecode.*;
import static compiler.Bytecode.Op.*;

final class Compiler {
    private record Binding(Type type, Source source) {}

    private final Compiler parent;
    private final List<Chunk> chunks;
    private final Map<String, Binding> locals = new HashMap<>();
    private final List<Source> captures = new ArrayList<>();
    private final List<Instruction> code = new ArrayList<>();
    private int slots = 1;  // Slot zero holds the current closure for recursion.

    private Compiler(Compiler parent) {
        this.parent = parent;
        chunks = parent == null ? new ArrayList<>() : parent.chunks;
    }

    static Program compile(String source) {
        Expr tree = new Parser(source).parse();
        var root = new Compiler(null);
        root.chunks.add(null);
        Type result = root.emit(tree, true);
        root.finish(0, "main", 0, tree.at());
        return new Program(List.copyOf(root.chunks), result);
    }

    private void finish(int index, String name, int arity, Token at) {
        add(RETURN, 0, at);
        chunks.set(index, new Chunk(name, arity, slots, List.copyOf(captures), List.copyOf(code)));
    }

    // A child sees only its immediate parent's slots and captures. Forward
    // free variables through intermediate functions even if they never read them.
    private Binding lookup(Token name) {
        Binding here = locals.get(name.text());
        if (here != null) return here;
        if (parent == null) throw name.error("undefined name '" + name.text() + "'");
        Binding outer = parent.lookup(name);
        int index = captures.indexOf(outer.source());
        if (index < 0) {
            index = captures.size();
            captures.add(outer.source());
        }
        return new Binding(outer.type(), new Source(false, index));
    }

    private void bind(Token name, Type type, int slot) {
        locals.put(name.text(), new Binding(type, new Source(true, slot)));
    }

    private Type scoped(Token name, Type value, Expr rest, boolean tail) {
        Binding old = locals.get(name.text());
        add(STORE, slots, name);
        bind(name, value, slots++);
        Type result = emit(rest, tail);
        if (old == null) locals.remove(name.text());
        else locals.put(name.text(), old);
        return result;
    }

    private int add(Op op, long arg, Token at) {
        code.add(new Instruction(op, arg, at));
        return code.size() - 1;
    }

    private void patch(int offset) {
        Instruction old = code.get(offset);
        code.set(offset, new Instruction(old.op(), code.size(), old.at()));
    }

    private static void require(Type expected, Type actual, Token at) {
        if (!expected.equals(actual)) throw at.error("expected " + expected + ", got " + actual);
    }

    private Type emit(Expr expr, boolean tail) {
        Token at = expr.at();
        if (expr instanceof Literal lit) {
            add(CONST, lit.value(), at);
            return lit.type();
        }
        if (expr instanceof Name) {
            Binding b = lookup(at);
            add(b.source().local() ? LOCAL : CAPTURE, b.source().index(), at);
            return b.type();
        }
        if (expr instanceof Let let)
            return scoped(at, emit(let.value(), false), let.rest(), tail);
        if (expr instanceof Def def) {
            var signature = new Function(def.params().stream().map(Param::type).toList(), def.result());
            int index = chunks.size();
            chunks.add(null);
            var child = new Compiler(this);
            child.bind(at, signature, 0);
            for (Param arg : def.params()) {
                if (child.locals.containsKey(arg.name().text()))
                    throw arg.name().error("duplicate binding '" + arg.name().text() + "'");
                child.bind(arg.name(), arg.type(), child.slots++);
            }
            require(def.result(), child.emit(def.body(), true), def.body().at());
            child.finish(index, at.text(), def.params().size(), at);
            add(CLOSURE, index, at);
            return scoped(at, signature, def.rest(), tail);
        }
        if (expr instanceof Call call) {
            Type target = emit(call.target(), false);
            if (!(target instanceof Function fn)) throw at.error("cannot call " + target);
            if (fn.params().size() != call.args().size())
                throw at.error("expected " + fn.params().size() + " arguments, got " + call.args().size());
            for (int i = 0; i < call.args().size(); i++) {
                Expr arg = call.args().get(i);
                require(fn.params().get(i), emit(arg, false), arg.at());
            }
            add(tail ? TAIL_CALL : CALL, call.args().size(), at);
            return fn.result();
        }
        if (expr instanceof If branch) {
            require(Bool, emit(branch.condition(), false), branch.condition().at());
            int otherwise = add(JUMP_FALSE, 0, at);
            Type yes = emit(branch.yes(), tail);
            int end = add(JUMP, 0, at);
            patch(otherwise);
            require(yes, emit(branch.no(), tail), branch.no().at());
            patch(end);
            return yes;
        }
        if (expr instanceof Unary unary) {
            boolean neg = at.text().equals("-");
            Type expected = neg ? Int : Bool;
            require(expected, emit(unary.operand(), false), at);
            add(neg ? NEG : NOT, 0, at);
            return expected;
        }
        Binary b = (Binary) expr;
        String op = at.text();
        if (op.equals("&&") || op.equals("||")) {
            boolean and = op.equals("&&");
            var constant = new Literal(at, and ? 0 : 1, Bool);
            var branch = new If(at, b.left(), and ? b.right() : constant, and ? constant : b.right());
            return emit(branch, tail);
        }
        Type left = emit(b.left(), false);
        Type right = emit(b.right(), false);
        require(left, right, at);
        Op operation = switch (op) {
            case "+" -> ADD; case "-" -> SUB; case "*" -> MUL;
            case "/" -> DIV; case "%" -> MOD;
            case ">" -> GT; case "<" -> LT; case ">=" -> GE; case "<=" -> LE;
            case "==" -> EQ; case "!=" -> NE;
            default -> throw new AssertionError(op);
        };
        if (operation == EQ || operation == NE) {
            if (left instanceof Function) throw at.error("cannot compare functions");
        } else require(Int, left, at);
        add(operation, 0, at);
        return switch (operation) {
            case ADD, SUB, MUL, DIV, MOD -> Int;
            default -> Bool;
        };
    }
}
