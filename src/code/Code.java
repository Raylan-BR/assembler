package code;

import java.util.Map;

/** Traduz os componentes das instruções Hack (A e C) para suas representações binárias. */
public class Code {

    private static final Map<String, String> DEST_MAP = Map.of(
        "M",   "001",
        "D",   "010",
        "MD",  "011",
        "A",   "100",
        "AM",  "101",
        "AD",  "110",
        "AMD", "111"
    );

    private static final Map<String, String> JUMP_MAP = Map.of(
        "JGT", "001",
        "JEQ", "010",
        "JGE", "011",
        "JLT", "100",
        "JNE", "101",
        "JLE", "110",
        "JMP", "111"
    );

    // 7 bits: bit 'a' (primeiro bit) + 6 bits de controle da ULA (c1..c6)
    private static final Map<String, String> COMP_MAP = Map.ofEntries(
        // a = 0 (operações envolvendo A)
        Map.entry("0",   "0101010"),
        Map.entry("1",   "0111111"),
        Map.entry("-1",  "0111010"),
        Map.entry("D",   "0001100"),
        Map.entry("A",   "0110000"),
        Map.entry("!D",  "0001101"),
        Map.entry("!A",  "0110001"),
        Map.entry("-D",  "0001111"),
        Map.entry("-A",  "0110011"),
        Map.entry("D+1", "0011111"),
        Map.entry("A+1", "0110111"),
        Map.entry("D-1", "0001110"),
        Map.entry("A-1", "0110010"),
        Map.entry("D+A", "0000010"),
        Map.entry("D-A", "0010011"),
        Map.entry("A-D", "0000111"),
        Map.entry("D&A", "0000000"),
        Map.entry("D|A", "0010101"),

        // a = 1 (operações envolvendo M)
        Map.entry("M",   "1110000"),
        Map.entry("!M",  "1110001"),
        Map.entry("-M",  "1110011"),
        Map.entry("M+1", "1110111"),
        Map.entry("M-1", "1110010"),
        Map.entry("D+M", "1000010"),
        Map.entry("D-M", "1010011"),
        Map.entry("M-D", "1000111"),
        Map.entry("D&M", "1000000"),
        Map.entry("D|M", "1010101")
    );

    /** Retorna os 3 bits de destino. Campos ausentes (null ou vazios) retornam "000". */
    public static String dest(String mnemonic) {
        if (mnemonic == null || mnemonic.isEmpty()) {
            return "000";
        }
        String bits = DEST_MAP.get(mnemonic);
        if (bits == null) {
            throw new IllegalArgumentException("Mnemônico dest inválido: " + mnemonic);
        }
        return bits;
    }

    /** Retorna os 7 bits de computação (incluindo o bit 'a'). */
    public static String comp(String mnemonic) {
        if (mnemonic == null || mnemonic.isEmpty()) {
            throw new IllegalArgumentException("Mnemônico comp não pode ser vazio.");
        }
        String bits = COMP_MAP.get(mnemonic);
        if (bits == null) {
            throw new IllegalArgumentException("Mnemônico comp inválido: " + mnemonic);
        }
        return bits;
    }

    /** Retorna os 3 bits de salto. Campos ausentes (null ou vazios) retornam "000". */
    public static String jump(String mnemonic) {
        if (mnemonic == null || mnemonic.isEmpty()) {
            return "000";
        }
        String bits = JUMP_MAP.get(mnemonic);
        if (bits == null) {
            throw new IllegalArgumentException("Mnemônico jump inválido: " + mnemonic);
        }
        return bits;
    }

    /** Converte um decimal de 0 a 32767 em uma string binária de 15 bits com zeros à esquerda. */
    public static String toBinary15(int value) {
        if (value < 0 || value > 32767) {
            throw new IllegalArgumentException("Valor fora do intervalo de 15 bits (0..32767): " + value);
        }
        String bin = Integer.toBinaryString(value);
        return "0".repeat(15 - bin.length()) + bin;
    }

    public static void main(String[] args) {
        // Testes de omissão e mapeamentos dest/jump
        check(dest(null), "000");
        check(dest(""), "000");
        check(dest("AMD"), "111");
        check(jump(null), "000");
        check(jump(""), "000");
        check(jump("JMP"), "111");

        // Testes de comp (bit a=0 e bit a=1)
        check(comp("0"), "0101010");
        check(comp("D+A"), "0000010");
        check(comp("D+M"), "1000010");
        check(comp("!M"), "1110001");

        // Testes de limite da conversão de 15 bits
        check(toBinary15(0), "000000000000000");
        check(toBinary15(1), "000000000000001");
        check(toBinary15(32767), "111111111111111");

        System.out.println("ok");
    }

    private static void check(String got, String expected) {
        if (!got.equals(expected)) {
            throw new AssertionError("Obtido: " + got + ", esperado: " + expected);
        }
    }
}