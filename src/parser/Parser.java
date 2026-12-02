package parser;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/** Leitor de arquivos .asm (Hack): limpa cada linha e separa as instruções em componentes. */
public class Parser {

    public sealed interface Instruction permits A, C, L {}

    /** Instrução A (@xxx). value é o número decimal ou um símbolo (@LOOP, @i), resolvido depois pela tabela de símbolos. */
    public record A(String value) implements Instruction {
        public boolean isNumber() { return value.chars().allMatch(Character::isDigit); }
        public int decimal() { return Integer.parseInt(value); }
    }

    /** Instrução C (dest=comp;jump). dest e jump são null quando ausentes. */
    public record C(String dest, String comp, String jump) implements Instruction {}

    /** Rótulo (LOOP): não vira código, só marca o endereço da próxima instrução. */
    public record L(String symbol) implements Instruction {}

    /** Remove comentário (inclusive no fim da linha) e todos os espaços em branco. */
    public static String clean(String line) {
        int comment = line.indexOf("//");
        if (comment >= 0) line = line.substring(0, comment);
        return line.replaceAll("\\s", "");
    }

    /** Classifica uma instrução já limpa como A, C ou L e separa seus campos. */
    public static Instruction parseInstruction(String inst) {
        if (inst.startsWith("(") && inst.endsWith(")")) return new L(inst.substring(1, inst.length() - 1));
        if (inst.startsWith("@")) return new A(inst.substring(1));
        int eq = inst.indexOf('=');
        int semi = inst.indexOf(';');
        String dest = eq >= 0 ? inst.substring(0, eq) : null;
        String comp = inst.substring(eq + 1, semi >= 0 ? semi : inst.length());
        String jump = semi >= 0 ? inst.substring(semi + 1) : null;
        return new C(dest, comp, jump);
    }

    /** Percorre o arquivo linha a linha e devolve as instruções válidas, ignorando linhas vazias. */
    public static List<Instruction> parseFile(Path path) throws IOException {
        try (Stream<String> lines = Files.lines(path)) {
            return lines.map(Parser::clean).filter(s -> !s.isEmpty()).map(Parser::parseInstruction).toList();
        }
    }

    public static void main(String[] args) throws IOException {
        if (args.length > 0) {
            parseFile(Path.of(args[0])).forEach(System.out::println);
            return;
        }
        // autoteste com os casos do critério de conclusão
        check("@100", new A("100"));
        check("D=M", new C("D", "M", null));
        check("0;JMP", new C(null, "0", "JMP"));
        check("D=D+1;JGT // teste", new C("D", "D+1", "JGT"));
        check("  AM = M - 1  ", new C("AM", "M-1", null));
        check("(LOOP) // início", new L("LOOP"));
        check("@LOOP", new A("LOOP"));
        if (new A("100").decimal() != 100 || new A("LOOP").isNumber()) throw new AssertionError("A.decimal/isNumber");
        if (!clean("// só comentário").isEmpty() || !clean("   ").isEmpty()) throw new AssertionError("clean");
        System.out.println("ok");
    }

    private static void check(String line, Instruction expected) {
        Instruction got = parseInstruction(clean(line));
        if (!got.equals(expected)) throw new AssertionError(line + " -> " + got + ", esperado " + expected);
    }
}
