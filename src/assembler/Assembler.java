package assembler;

import code.Code;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import parser.Parser;
import parser.Parser.A;
import parser.Parser.C;
import parser.Parser.Instruction;
import symboltable.SymbolTable;

/** Orquestrador do montador Hack: lê um arquivo .asm e gera o correspondente .hack. */
public class Assembler {

    /** Converte uma lista de instruções já resolvidas em linhas binárias de 16 bits. */
    public static List<String> assemble(List<Instruction> rawInstructions) {
        List<Instruction> resolved = new SymbolTable().resolve(rawInstructions);
        return resolved.stream()
                .map(Assembler::toMachineCode)
                .toList();
    }

    /** Traduz uma instrução individual (A numérica ou C) para 16 bits. */
    private static String toMachineCode(Instruction inst) {
        return switch (inst) {
            case A a -> "0" + Code.toBinary15(a.decimal());
            case C c -> "111" + Code.comp(c.comp()) + Code.dest(c.dest()) + Code.jump(c.jump());
            default  -> throw new IllegalStateException("Rótulo não resolvido encontrado: " + inst);
        };
    }

    /** Gera o caminho de saída trocando a extensão .asm por .hack. */
    private static Path resolveOutputPath(Path inputPath) {
        String fileName = inputPath.getFileName().toString();
        String baseName = fileName.endsWith(".asm")
                ? fileName.substring(0, fileName.length() - 4)
                : fileName;
        Path parent = inputPath.getParent();
        return (parent != null)
                ? parent.resolve(baseName + ".hack")
                : Path.of(baseName + ".hack");
    }

    public static void main(String[] args) throws IOException {
        if (args.length == 0) {
            runSelfTest();
            System.out.println("ok (uso: java assembler.Assembler <arquivo.asm>)");
            return;
        }

        Path inputPath = Path.of(args[0]);
        Path outputPath = resolveOutputPath(inputPath);

        List<Instruction> rawInstructions = Parser.parseFile(inputPath);
        List<String> binaryLines = assemble(rawInstructions);

        Files.write(outputPath, binaryLines);
        System.out.println("Arquivo gerado com sucesso: " + outputPath);
    }

    /** Autoteste integrado de ponta a ponta (Parser -> SymbolTable -> Code). */
    private static void runSelfTest() {
        List<String> sampleAsm = List.of(
            "// Soma 2 + 3 e guarda em R0",
            "@2",
            "D=A",
            "@3",
            "D=D+A",
            "@R0",
            "M=D",
            "(END)",
            "@END",
            "0;JMP"
        );

        List<Instruction> parsed = sampleAsm.stream()
                .map(Parser::clean)
                .filter(s -> !s.isEmpty())
                .map(Parser::parseInstruction)
                .toList();

        List<String> expected = List.of(
            "0000000000000010", // @2
            "1110110000010000", // D=A
            "0000000000000011", // @3
            "1110000010010000", // D=D+A
            "0000000000000000", // @R0 (0)
            "1110001100001000", // M=D
            "0000000000000110", // @END (linha 6)
            "1110101010000111"  // 0;JMP
        );

        List<String> got = assemble(parsed);
        if (!got.equals(expected)) {
            throw new AssertionError("Falha na montagem: " + got + " != " + expected);
        }
    }
}