package compiler;

import java.util.ArrayList;
import java.util.List;
import compiler.Syntax.Token;

final class Lexer {
    static List<Token> scan(String source) {
        List<Token> tokens = new ArrayList<>();
        int line = 1, start = 0;
        for (int i = 0; i < source.length();) {
            int begin = i;
            char c = source.charAt(i++);
            if (c == '\n') {
                line++;
                start = i;
                continue;
            }
            if (Character.isWhitespace(c)) continue;
            if (c == '/' && i < source.length() && source.charAt(i) == '/') {
                while (i < source.length() && source.charAt(i) != '\n') i++;
                continue;
            }
            if (Character.isLetter(c) || c == '_') {
                while (i < source.length() && (Character.isLetterOrDigit(source.charAt(i))
                        || source.charAt(i) == '_')) i++;
            } else if (Character.isDigit(c)) {
                while (i < source.length() && Character.isDigit(source.charAt(i))) i++;
            } else if (i < source.length() && List.of("->", "==", "!=", "<=", ">=", "&&", "||")
                    .contains(source.substring(begin, i + 1))) {
                i++;
            } else if ("()+-*/%<>!;,:=".indexOf(c) < 0) {
                throw new Token(String.valueOf(c), line, begin - start + 1)
                        .error("unexpected character '" + c + "'");
            }
            tokens.add(new Token(source.substring(begin, i), line, begin - start + 1));
        }
        tokens.add(new Token("<eof>", line, source.length() - start + 1));
        return tokens;
    }
}
