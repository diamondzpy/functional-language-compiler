package compiler;

import java.io.IOException;
import java.nio.file.*;
import java.util.Set;

public final class Main {
    private Main() {}

    public static void main(String[] args) {
        String mode = args.length == 2 ? args[0] : "--run";
        if (args.length < 1 || args.length > 2 ||
                !Set.of("--run", "--check", "--dump", "--stats").contains(mode)) {
            System.err.println("usage: java -jar build/compiler.jar [--check|--dump|--stats|--run] input.txt");
            System.exit(2);
        }
        String path = args[args.length - 1];
        try {
            String source = Files.readString(Path.of(path)).replace("\r\n", "\n").replace('\r', '\n');
            try {
                var program = Compiler.compile(source);
                switch (mode) {
                    case "--check" -> System.out.println(program.result());
                    case "--dump" -> System.out.print(program.dump());
                    default -> {
                        var result = Machine.run(program, 50_000_000);
                        System.out.println(result.value());
                        if (mode.equals("--stats"))
                            System.err.printf("steps=%d max_frames=%d%n", result.steps(), result.maxFrames());
                    }
                }
            } catch (Syntax.Diagnostic error) {
                var at = error.at;
                System.err.printf("%s:%d:%d: %s%n", path, at.line(), at.column(), error.getMessage());
                String line = source.split("\n", -1)[at.line() - 1];
                System.err.println(line);
                System.err.println(line.substring(0, at.column() - 1).replaceAll("[^\t]", " ") + "^");
                System.exit(1);
            }
        } catch (IOException | InvalidPathException e) {
            System.err.println("cannot read input: " + e.getMessage());
            System.exit(1);
        } catch (StackOverflowError e) {
            System.err.println("source nesting exceeds compiler stack capacity");
            System.exit(1);
        }
    }
}
