package compiler;

import java.util.*;
import static compiler.Bytecode.*;
import static compiler.Syntax.*;

final class Machine {
    record Result(String value, int maxFrames, long steps) {}
    private record Closure(Chunk fn, Object[] captured) {}

    private static final class Frame {
        final Closure closure;
        final Object[] locals;
        int pc;
        Frame(Closure closure) {
            this.closure = closure;
            locals = new Object[closure.fn().slots()];
            locals[0] = closure;
        }
    }

    static Result run(Program program, long limit) {
        Deque<Frame> callers = new ArrayDeque<>();
        Deque<Object> stack = new ArrayDeque<>();
        Frame frame = new Frame(new Closure(program.chunks().get(0), new Object[0]));
        int peak = 1;
        long steps = 0;
        while (true) {
            Instruction ins = frame.closure.fn().code().get(frame.pc++);
            if (++steps > limit) throw ins.at().error("instruction limit exceeded");
            int arg = (int) ins.arg();
            switch (ins.op()) {
                case CONST -> stack.push(ins.arg());
                case LOCAL -> stack.push(frame.locals[arg]);
                case CAPTURE -> stack.push(frame.closure.captured()[arg]);
                case STORE -> frame.locals[arg] = stack.pop();
                case CLOSURE -> {
                    Chunk fn = program.chunks().get(arg);
                    Object[] values = new Object[fn.captures().size()];
                    for (int i = 0; i < values.length; i++) {
                        Source src = fn.captures().get(i);
                        values[i] = src.local() ? frame.locals[src.index()]
                                : frame.closure.captured()[src.index()];
                    }
                    stack.push(new Closure(fn, values));
                }
                case CALL, TAIL_CALL -> {
                    Object[] args = new Object[arg];
                    for (int i = arg - 1; i >= 0; i--) args[i] = stack.pop();
                    Closure target = (Closure) stack.pop();
                    // A tail call inherits the caller's return address.
                    if (ins.op() == Op.CALL) callers.push(frame);
                    frame = new Frame(target);
                    System.arraycopy(args, 0, frame.locals, 1, arg);
                    peak = Math.max(peak, callers.size() + 1);
                }
                case RETURN -> {
                    if (!callers.isEmpty()) {
                        frame = callers.pop();
                    } else {
                        if (stack.size() != 1) throw new AssertionError("unbalanced stack");
                        Object value = stack.pop();
                        String text = value instanceof Closure c ? "<fn " + c.fn().name() + ">"
                                : program.result() == Primitive.Bool
                                ? Boolean.toString((long) value != 0) : value.toString();
                        return new Result(text, peak, steps);
                    }
                }
                case JUMP -> frame.pc = arg;
                case JUMP_FALSE -> { if ((long) stack.pop() == 0) frame.pc = arg; }
                case NEG -> stack.push(-(long) stack.pop());
                case NOT -> stack.push((long) stack.pop() == 0 ? 1L : 0L);
                default -> {
                    long right = (long) stack.pop(), left = (long) stack.pop();
                    if ((ins.op() == Op.DIV || ins.op() == Op.MOD) && right == 0)
                        throw ins.at().error("division by zero");
                    long result = switch (ins.op()) {
                        case ADD -> left + right;
                        case SUB -> left - right;
                        case MUL -> left * right;
                        case DIV -> left / right;
                        case MOD -> left % right;
                        case EQ -> left == right ? 1 : 0;
                        case NE -> left != right ? 1 : 0;
                        case LT -> left < right ? 1 : 0;
                        case LE -> left <= right ? 1 : 0;
                        case GT -> left > right ? 1 : 0;
                        case GE -> left >= right ? 1 : 0;
                        default -> throw new AssertionError(ins.op());
                    };
                    stack.push(result);
                }
            }
        }
    }
}
