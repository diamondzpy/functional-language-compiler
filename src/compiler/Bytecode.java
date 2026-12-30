package compiler;

import java.util.*;
import static compiler.Syntax.*;

final class Bytecode {
    enum Op {
        CONST, LOCAL, CAPTURE, STORE, CLOSURE, CALL, TAIL_CALL, RETURN,
        JUMP, JUMP_FALSE, NEG, NOT, ADD, SUB, MUL, DIV, MOD, LT, LE, GT, GE, EQ, NE
    }

    record Instruction(Op op, long arg, Token at) {}
    record Source(boolean local, int index) {}
    record Chunk(String name, int arity, int slots, List<Source> captures, List<Instruction> code) {}
    record Program(List<Chunk> chunks, Type result) {
        String dump() {
            var out = new StringBuilder();
            for (int i = 0; i < chunks.size(); i++) {
                Chunk fn = chunks.get(i);
                out.append("#%d %s/%d (%d slots)%n".formatted(i, fn.name(), fn.arity(), fn.slots()));
                for (int j = 0; j < fn.captures().size(); j++) {
                    Source src = fn.captures().get(j);
                    out.append("  capture %d <- %s %d%n".formatted(
                            j, src.local() ? "local" : "capture", src.index()));
                }
                int pc = 0;
                for (Instruction ins : fn.code()) {
                    String arg = switch (ins.op()) {
                        case CONST, LOCAL, CAPTURE, STORE, CALL, TAIL_CALL, JUMP, JUMP_FALSE ->
                            Long.toString(ins.arg());
                        case CLOSURE -> "#" + ins.arg() + " " + chunks.get((int) ins.arg()).name();
                        default -> "";
                    };
                    out.append("  %03d  %-10s %-14s  ; line %d%n".formatted(
                            pc++, ins.op(), arg, ins.at().line()));
                }
            }
            return out.toString();
        }
    }
}
