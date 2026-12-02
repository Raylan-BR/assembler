package symboltable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import parser.Parser;
import parser.Parser.A;
import parser.Parser.C;
import parser.Parser.Instruction;
import parser.Parser.L;

/** Tabela de símbolos do Hack: troca rótulos e variáveis pelos seus endereços. */
public class SymbolTable {

    private static final Map<String, Integer> PREDEFINED = new HashMap<>(Map.of(
            "SP", 0, "LCL", 1, "ARG", 2, "THIS", 3, "THAT", 4,
            "SCREEN", 16384, "KBD", 24576));
    static {
        for (int i = 0; i <= 15; i++) PREDEFINED.put("R" + i, i);
    }

    private final Map<String, Integer> table = new HashMap<>(PREDEFINED);

    public boolean contains(String symbol) { return table.containsKey(symbol); }
    public int get(String symbol) { return table.get(symbol); }
    public void add(String symbol, int address) { table.put(symbol, address); }

    /**
     * Duas passadas: 1ª anota cada (RÓTULO) com o endereço da próxima instrução;
     * 2ª troca cada @símbolo pelo endereço, dando às variáveis novas os endereços a partir de 16.
     * Devolve o programa sem os rótulos e com todas as instruções A numéricas.
     */
    public List<Instruction> resolve(List<Instruction> program) {
        int address = 0;
        for (Instruction inst : program) {
            if (inst instanceof L l) {
                if (contains(l.symbol())) throw new IllegalArgumentException("Rótulo repetido: " + l.symbol());
                add(l.symbol(), address);
            } else {
                address++;
            }
        }

        int nextVariable = 16;
        List<Instruction> resolved = new ArrayList<>();
        for (Instruction inst : program) {
            if (inst instanceof L) continue;
            if (inst instanceof A a && !a.isNumber()) {
                if (!contains(a.value())) add(a.value(), nextVariable++);
                inst = new A(String.valueOf(get(a.value())));
            }
            resolved.add(inst);
        }
        return resolved;
    }

    public static void main(String[] args) {
        // autoteste: rótulos, variáveis, símbolos predefinidos e números
        String[] asm = {
            "@i", "M=1",            // 0, 1   -> i é variável: 16
            "(LOOP)",               // LOOP = 2
            "@i", "D=M",            // 2, 3
            "@END", "D;JGT",        // 4, 5   -> END é rótulo declarado depois: 8
            "@LOOP", "0;JMP",       // 6, 7
            "(END)",                // END = 8
            "@SCREEN", "@j", "@R5", "@7",
        };
        List<Instruction> program = new ArrayList<>();
        for (String line : asm) program.add(Parser.parseInstruction(Parser.clean(line)));

        List<Instruction> expected = List.of(
                new A("16"), new C("M", "1", null),
                new A("16"), new C("D", "M", null),
                new A("8"), new C(null, "D", "JGT"),
                new A("2"), new C(null, "0", "JMP"),
                new A("16384"), new A("17"), new A("5"), new A("7"));
        List<Instruction> got = new SymbolTable().resolve(program);
        if (!got.equals(expected)) throw new AssertionError("resolve -> " + got);

        try {
            new SymbolTable().resolve(List.of(new L("X"), new L("X")));
            throw new AssertionError("rótulo repetido deveria falhar");
        } catch (IllegalArgumentException ok) { }
        System.out.println("ok");
    }
}
